package com.example.manajerku.data.repository

import android.content.Context
import com.example.manajerku.data.model.SubTask
import com.example.manajerku.data.model.TaskItem
import com.example.manajerku.data.model.TaskPriority
import com.example.manajerku.data.model.TaskStatus
import com.example.manajerku.utils.Resource
import com.example.manajerku.widget.WidgetUtils
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

interface TaskRepository {
    fun getTasks(): Flow<Resource<List<TaskItem>>>
    suspend fun addTask(task: TaskItem): Resource<String>
    suspend fun updateTask(task: TaskItem): Resource<Unit>
    suspend fun updateTaskStatus(taskId: String, status: TaskStatus): Resource<Unit>
    suspend fun toggleSubTask(taskId: String, subTaskId: String): Resource<Unit>
    suspend fun deleteTask(taskId: String): Resource<Unit>
}

class TaskRepositoryImpl(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val context: Context? = null
) : TaskRepository {

    private val currentUserId: String?
        get() = auth.currentUser?.uid

    override fun getTasks(): Flow<Resource<List<TaskItem>>> = callbackFlow {
        val uid = currentUserId
        if (uid == null) {
            trySend(Resource.Error("Pengguna belum login"))
            close()
            return@callbackFlow
        }

        trySend(Resource.Loading)

        val listener = firestore.collection("users")
            .document(uid)
            .collection("tasks")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(Resource.Error("Gagal memuat tugas: ${error.message}"))
                    return@addSnapshotListener
                }

                val list = snapshot?.documents?.mapNotNull { doc ->
                    try {
                        @Suppress("UNCHECKED_CAST")
                        val subtasksList = (doc.get("subtasks") as? List<Map<String, Any>>)?.map { map ->
                            SubTask(
                                id = map["id"] as? String ?: "",
                                title = map["title"] as? String ?: "",
                                isCompleted = map["isCompleted"] as? Boolean ?: false
                            )
                        }.orEmpty()

                        TaskItem(
                            id = doc.id,
                            title = doc.getString("title").orEmpty(),
                            description = doc.getString("description").orEmpty(),
                            deadline = doc.getLong("deadline"),
                            priority = TaskPriority.valueOf(doc.getString("priority") ?: TaskPriority.MEDIUM.name),
                            status = TaskStatus.valueOf(doc.getString("status") ?: TaskStatus.TODO.name),
                            subtasks = subtasksList,
                            createdAt = doc.getLong("createdAt") ?: System.currentTimeMillis()
                        )
                    } catch (_: Exception) {
                        null
                    }
                }.orEmpty()

                // Sort: incomplete first, then soonest deadline, then null deadline
                val sorted = list.sortedWith(
                    compareBy<TaskItem> { it.status == TaskStatus.COMPLETED }
                        .thenBy { it.deadline ?: Long.MAX_VALUE }
                )

                context?.let {
                    WidgetUtils.saveTaskSummary(it, sorted)
                }

                trySend(Resource.Success(sorted))
            }

        awaitClose { listener.remove() }
    }

    override suspend fun addTask(task: TaskItem): Resource<String> {
        val uid = currentUserId ?: return Resource.Error("Pengguna belum login")
        if (task.title.isBlank()) return Resource.Error("Judul tugas tidak boleh kosong")

        return try {
            val docRef = firestore.collection("users")
                .document(uid)
                .collection("tasks")
                .document()

            val subtasksData = task.subtasks.map {
                mapOf(
                    "id" to it.id,
                    "title" to it.title,
                    "isCompleted" to it.isCompleted
                )
            }

            val data = mutableMapOf<String, Any?>(
                "title" to task.title.trim(),
                "description" to task.description.trim(),
                "priority" to task.priority.name,
                "status" to task.status.name,
                "subtasks" to subtasksData,
                "createdAt" to System.currentTimeMillis()
            )
            if (task.deadline != null) {
                data["deadline"] = task.deadline
            } else {
                data["deadline"] = null
            }

            docRef.set(data).await()
            Resource.Success(docRef.id)
        } catch (e: Exception) {
            Resource.Error("Gagal menambahkan tugas: ${e.message}", e)
        }
    }

    override suspend fun updateTask(task: TaskItem): Resource<Unit> {
        val uid = currentUserId ?: return Resource.Error("Pengguna belum login")
        if (task.id.isBlank()) return Resource.Error("ID tugas tidak valid")

        return try {
            val subtasksData = task.subtasks.map {
                mapOf(
                    "id" to it.id,
                    "title" to it.title,
                    "isCompleted" to it.isCompleted
                )
            }

            val data = mutableMapOf<String, Any?>(
                "title" to task.title.trim(),
                "description" to task.description.trim(),
                "priority" to task.priority.name,
                "status" to task.status.name,
                "subtasks" to subtasksData
            )
            if (task.deadline != null) {
                data["deadline"] = task.deadline
            } else {
                data["deadline"] = null
            }

            firestore.collection("users")
                .document(uid)
                .collection("tasks")
                .document(task.id)
                .update(data)
                .await()

            Resource.Success(Unit)
        } catch (e: Exception) {
            Resource.Error("Gagal memperbarui tugas: ${e.message}", e)
        }
    }

    override suspend fun updateTaskStatus(taskId: String, status: TaskStatus): Resource<Unit> {
        val uid = currentUserId ?: return Resource.Error("Pengguna belum login")
        return try {
            firestore.collection("users")
                .document(uid)
                .collection("tasks")
                .document(taskId)
                .update("status", status.name)
                .await()
            Resource.Success(Unit)
        } catch (e: Exception) {
            Resource.Error("Gagal mengubah status tugas: ${e.message}", e)
        }
    }

    override suspend fun toggleSubTask(taskId: String, subTaskId: String): Resource<Unit> {
        val uid = currentUserId ?: return Resource.Error("Pengguna belum login")
        return try {
            val docRef = firestore.collection("users")
                .document(uid)
                .collection("tasks")
                .document(taskId)

            val snap = docRef.get().await()
            @Suppress("UNCHECKED_CAST")
            val currentSubtasks = (snap.get("subtasks") as? List<Map<String, Any>>)?.map { map ->
                val id = map["id"] as? String ?: ""
                val isCompleted = if (id == subTaskId) {
                    !(map["isCompleted"] as? Boolean ?: false)
                } else {
                    map["isCompleted"] as? Boolean ?: false
                }
                mapOf(
                    "id" to id,
                    "title" to (map["title"] as? String ?: ""),
                    "isCompleted" to isCompleted
                )
            }.orEmpty()

            docRef.update("subtasks", currentSubtasks).await()
            Resource.Success(Unit)
        } catch (e: Exception) {
            Resource.Error("Gagal memperbarui subtugas: ${e.message}", e)
        }
    }

    override suspend fun deleteTask(taskId: String): Resource<Unit> {
        val uid = currentUserId ?: return Resource.Error("Pengguna belum login")
        return try {
            firestore.collection("users")
                .document(uid)
                .collection("tasks")
                .document(taskId)
                .delete()
                .await()
            Resource.Success(Unit)
        } catch (e: Exception) {
            Resource.Error("Gagal menghapus tugas: ${e.message}", e)
        }
    }
}
