package com.example.manajerku.data.repository

import android.content.Context
import com.example.manajerku.data.model.ReminderCategory
import com.example.manajerku.data.model.ReminderItem
import com.example.manajerku.utils.NotificationHelper
import com.example.manajerku.utils.Resource
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

interface ReminderRepository {
    fun getReminders(): Flow<Resource<List<ReminderItem>>>
    suspend fun addReminder(context: Context, reminder: ReminderItem): Resource<String>
    suspend fun updateReminder(context: Context, reminder: ReminderItem): Resource<Unit>
    suspend fun toggleReminderCompletion(context: Context, reminderId: String, isCompleted: Boolean): Resource<Unit>
    suspend fun deleteReminder(context: Context, reminderId: String): Resource<Unit>
}

class ReminderRepositoryImpl(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) : ReminderRepository {

    private val currentUserId: String?
        get() = auth.currentUser?.uid

    override fun getReminders(): Flow<Resource<List<ReminderItem>>> = callbackFlow {
        val uid = currentUserId
        if (uid == null) {
            trySend(Resource.Error("Pengguna belum login"))
            close()
            return@callbackFlow
        }

        trySend(Resource.Loading)

        val listener = firestore.collection("users")
            .document(uid)
            .collection("reminders")
            .orderBy("dateTime", Query.Direction.ASCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(Resource.Error("Gagal memuat pengingat: ${error.message}"))
                    return@addSnapshotListener
                }

                val list = snapshot?.documents?.mapNotNull { doc ->
                    try {
                        ReminderItem(
                            id = doc.id,
                            title = doc.getString("title").orEmpty(),
                            description = doc.getString("description").orEmpty(),
                            dateTime = doc.getLong("dateTime") ?: System.currentTimeMillis(),
                            isRecurring = doc.getBoolean("isRecurring") ?: false,
                            category = ReminderCategory.valueOf(doc.getString("category") ?: ReminderCategory.ACTIVITY.name),
                            isCompleted = doc.getBoolean("isCompleted") ?: false
                        )
                    } catch (_: Exception) {
                        null
                    }
                }.orEmpty()

                trySend(Resource.Success(list))
            }

        awaitClose { listener.remove() }
    }

    override suspend fun addReminder(context: Context, reminder: ReminderItem): Resource<String> {
        val uid = currentUserId ?: return Resource.Error("Pengguna belum login")
        if (reminder.title.isBlank()) return Resource.Error("Judul pengingat tidak boleh kosong")

        return try {
            val docRef = firestore.collection("users")
                .document(uid)
                .collection("reminders")
                .document()

            val data = mapOf(
                "title" to reminder.title.trim(),
                "description" to reminder.description.trim(),
                "dateTime" to reminder.dateTime,
                "isRecurring" to reminder.isRecurring,
                "category" to reminder.category.name,
                "isCompleted" to reminder.isCompleted,
                "createdAt" to System.currentTimeMillis()
            )

            docRef.set(data).await()

            // Schedule local alarm
            if (!reminder.isCompleted) {
                NotificationHelper.scheduleReminderAlarm(
                    context = context,
                    reminderId = docRef.id,
                    title = reminder.title,
                    message = reminder.description.ifBlank { "Waktunya pengingat: ${reminder.title}" },
                    triggerTimeMillis = reminder.dateTime
                )
            }

            Resource.Success(docRef.id)
        } catch (e: Exception) {
            Resource.Error("Gagal menambahkan pengingat: ${e.message}", e)
        }
    }

    override suspend fun updateReminder(context: Context, reminder: ReminderItem): Resource<Unit> {
        val uid = currentUserId ?: return Resource.Error("Pengguna belum login")
        if (reminder.id.isBlank()) return Resource.Error("ID pengingat tidak valid")

        return try {
            val data = mapOf(
                "title" to reminder.title.trim(),
                "description" to reminder.description.trim(),
                "dateTime" to reminder.dateTime,
                "isRecurring" to reminder.isRecurring,
                "category" to reminder.category.name,
                "isCompleted" to reminder.isCompleted
            )

            firestore.collection("users")
                .document(uid)
                .collection("reminders")
                .document(reminder.id)
                .update(data)
                .await()

            if (reminder.isCompleted) {
                NotificationHelper.cancelReminderAlarm(context, reminder.id)
            } else {
                NotificationHelper.scheduleReminderAlarm(
                    context = context,
                    reminderId = reminder.id,
                    title = reminder.title,
                    message = reminder.description.ifBlank { "Waktunya pengingat: ${reminder.title}" },
                    triggerTimeMillis = reminder.dateTime
                )
            }

            Resource.Success(Unit)
        } catch (e: Exception) {
            Resource.Error("Gagal memperbarui pengingat: ${e.message}", e)
        }
    }

    override suspend fun toggleReminderCompletion(
        context: Context,
        reminderId: String,
        isCompleted: Boolean
    ): Resource<Unit> {
        val uid = currentUserId ?: return Resource.Error("Pengguna belum login")
        return try {
            firestore.collection("users")
                .document(uid)
                .collection("reminders")
                .document(reminderId)
                .update("isCompleted", isCompleted)
                .await()

            if (isCompleted) {
                NotificationHelper.cancelReminderAlarm(context, reminderId)
            }

            Resource.Success(Unit)
        } catch (e: Exception) {
            Resource.Error("Gagal mengubah status pengingat: ${e.message}", e)
        }
    }

    override suspend fun deleteReminder(context: Context, reminderId: String): Resource<Unit> {
        val uid = currentUserId ?: return Resource.Error("Pengguna belum login")
        return try {
            firestore.collection("users")
                .document(uid)
                .collection("reminders")
                .document(reminderId)
                .delete()
                .await()

            NotificationHelper.cancelReminderAlarm(context, reminderId)
            Resource.Success(Unit)
        } catch (e: Exception) {
            Resource.Error("Gagal menghapus pengingat: ${e.message}", e)
        }
    }
}
