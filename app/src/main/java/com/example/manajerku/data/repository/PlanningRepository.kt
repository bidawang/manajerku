package com.example.manajerku.data.repository

import android.content.Context
import com.example.manajerku.data.model.PlanItem
import com.example.manajerku.data.model.PlanPriority
import com.example.manajerku.data.model.PlanStatus
import com.example.manajerku.data.model.PlanStep
import com.example.manajerku.utils.Resource
import com.example.manajerku.widget.WidgetUtils
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.UUID

interface PlanningRepository {
    fun getPlans(): Flow<Resource<List<PlanItem>>>
    fun getPlanById(planId: String): Flow<Resource<PlanItem>>
    suspend fun addPlan(plan: PlanItem): Resource<String>
    suspend fun updatePlan(plan: PlanItem): Resource<Unit>
    suspend fun addSavingToPlan(planId: String, amount: Double): Resource<Unit>
    suspend fun addSavingToStep(planId: String, stepId: String, amount: Double): Resource<Unit>
    suspend fun deletePlan(planId: String): Resource<Unit>
    suspend fun toggleStepCompletion(planId: String, stepId: String): Resource<Unit>
    suspend fun addStepToPlan(planId: String, parentStepId: String?, step: PlanStep): Resource<Unit>
    suspend fun deleteStepFromPlan(planId: String, stepId: String): Resource<Unit>
}

class PlanningRepositoryImpl(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val context: Context? = null
) : PlanningRepository {

    private val currentUserId: String?
        get() = auth.currentUser?.uid

    companion object {
        fun stepToMap(step: PlanStep): Map<String, Any?> = mapOf(
            "id" to step.id,
            "title" to step.title,
            "isCompleted" to step.isCompleted,
            "targetDate" to step.targetDate,
            "estimatedCost" to step.estimatedCost,
            "currentSaved" to step.currentSaved,
            "notes" to step.notes,
            "substeps" to step.substeps.map { stepToMap(it) }
        )

        @Suppress("UNCHECKED_CAST")
        fun parseStep(map: Map<String, Any>): PlanStep {
            val substepsRaw = map["substeps"] as? List<Map<String, Any>>
            val substeps = substepsRaw?.map { parseStep(it) }.orEmpty()
            return PlanStep(
                id = map["id"] as? String ?: UUID.randomUUID().toString(),
                title = map["title"] as? String ?: "",
                isCompleted = map["isCompleted"] as? Boolean ?: false,
                targetDate = (map["targetDate"] as? Number)?.toLong(),
                estimatedCost = (map["estimatedCost"] as? Number)?.toDouble() ?: 0.0,
                currentSaved = (map["currentSaved"] as? Number)?.toDouble() ?: 0.0,
                notes = map["notes"] as? String ?: "",
                substeps = substeps
            )
        }

        fun toggleInSteps(steps: List<PlanStep>, targetId: String): List<PlanStep> {
            return steps.map { step ->
                if (step.id == targetId) {
                    step.copy(isCompleted = !step.isCompleted)
                } else {
                    step.copy(substeps = toggleInSteps(step.substeps, targetId))
                }
            }
        }

        fun addInSteps(steps: List<PlanStep>, parentId: String?, newStep: PlanStep): List<PlanStep> {
            if (parentId == null) {
                return steps + newStep
            }
            return steps.map { step ->
                if (step.id == parentId) {
                    step.copy(substeps = step.substeps + newStep)
                } else {
                    step.copy(substeps = addInSteps(step.substeps, parentId, newStep))
                }
            }
        }

        fun deleteFromSteps(steps: List<PlanStep>, targetId: String): List<PlanStep> {
            return steps.filter { it.id != targetId }.map { step ->
                step.copy(substeps = deleteFromSteps(step.substeps, targetId))
            }
        }

        fun addSavingInSteps(steps: List<PlanStep>, targetId: String, amount: Double): Pair<List<PlanStep>, Boolean> {
            var found = false
            val updated = steps.map { step ->
                if (step.id == targetId) {
                    found = true
                    val newSaved = step.currentSaved + amount
                    val isDone = if (step.estimatedCost > 0 && newSaved >= step.estimatedCost) true else step.isCompleted
                    step.copy(currentSaved = newSaved, isCompleted = isDone)
                } else {
                    val (childUpdated, childFound) = addSavingInSteps(step.substeps, targetId, amount)
                    if (childFound) found = true
                    step.copy(substeps = childUpdated)
                }
            }
            return Pair(updated, found)
        }
    }

    override fun getPlans(): Flow<Resource<List<PlanItem>>> = callbackFlow {
        val uid = currentUserId
        if (uid == null) {
            trySend(Resource.Error("Pengguna belum login"))
            close()
            return@callbackFlow
        }

        trySend(Resource.Loading)

        val listener = firestore.collection("users")
            .document(uid)
            .collection("plans")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(Resource.Error("Gagal memuat rencana: ${error.message}"))
                    return@addSnapshotListener
                }

                val list = snapshot?.documents?.mapNotNull { doc ->
                    try {
                        @Suppress("UNCHECKED_CAST")
                        val stepsRaw = doc.get("steps") as? List<Map<String, Any>>
                        val stepsList = stepsRaw?.map { parseStep(it) }.orEmpty()

                        PlanItem(
                            id = doc.id,
                            title = doc.getString("title").orEmpty(),
                            description = doc.getString("description").orEmpty(),
                            targetDate = doc.getLong("targetDate"),
                            estimatedCost = doc.getDouble("estimatedCost") ?: 0.0,
                            currentSaved = doc.getDouble("currentSaved") ?: 0.0,
                            priority = PlanPriority.valueOf(doc.getString("priority") ?: PlanPriority.MEDIUM.name),
                            status = PlanStatus.valueOf(doc.getString("status") ?: PlanStatus.IN_PROGRESS.name),
                            steps = stepsList,
                            createdAt = doc.getLong("createdAt") ?: System.currentTimeMillis()
                        )
                    } catch (_: Exception) {
                        null
                    }
                }.orEmpty()

                context?.let {
                    WidgetUtils.savePlanningSummary(it, list)
                }

                trySend(Resource.Success(list))
            }

        awaitClose { listener.remove() }
    }

    override fun getPlanById(planId: String): Flow<Resource<PlanItem>> = callbackFlow {
        val uid = currentUserId
        if (uid == null) {
            trySend(Resource.Error("Pengguna belum login"))
            close()
            return@callbackFlow
        }

        trySend(Resource.Loading)

        val listener = firestore.collection("users")
            .document(uid)
            .collection("plans")
            .document(planId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(Resource.Error("Gagal memuat rencana: ${error.message}"))
                    return@addSnapshotListener
                }

                if (snapshot == null || !snapshot.exists()) {
                    trySend(Resource.Error("Rencana tidak ditemukan"))
                    return@addSnapshotListener
                }

                try {
                    @Suppress("UNCHECKED_CAST")
                    val stepsRaw = snapshot.get("steps") as? List<Map<String, Any>>
                    val stepsList = stepsRaw?.map { parseStep(it) }.orEmpty()

                    val plan = PlanItem(
                        id = snapshot.id,
                        title = snapshot.getString("title").orEmpty(),
                        description = snapshot.getString("description").orEmpty(),
                        targetDate = snapshot.getLong("targetDate"),
                        estimatedCost = snapshot.getDouble("estimatedCost") ?: 0.0,
                        currentSaved = snapshot.getDouble("currentSaved") ?: 0.0,
                        priority = PlanPriority.valueOf(snapshot.getString("priority") ?: PlanPriority.MEDIUM.name),
                        status = PlanStatus.valueOf(snapshot.getString("status") ?: PlanStatus.IN_PROGRESS.name),
                        steps = stepsList,
                        createdAt = snapshot.getLong("createdAt") ?: System.currentTimeMillis()
                    )
                    trySend(Resource.Success(plan))
                } catch (e: Exception) {
                    trySend(Resource.Error("Gagal memproses data rencana: ${e.message}"))
                }
            }

        awaitClose { listener.remove() }
    }

    override suspend fun addPlan(plan: PlanItem): Resource<String> {
        val uid = currentUserId ?: return Resource.Error("Pengguna belum login")
        if (plan.title.isBlank()) return Resource.Error("Judul rencana wajib diisi")

        return try {
            val docRef = firestore.collection("users")
                .document(uid)
                .collection("plans")
                .document()

            val stepsData = plan.steps.map { stepToMap(it) }

            val data = mutableMapOf<String, Any?>(
                "title" to plan.title.trim(),
                "description" to plan.description.trim(),
                "estimatedCost" to plan.estimatedCost,
                "currentSaved" to plan.currentSaved,
                "priority" to plan.priority.name,
                "status" to plan.status.name,
                "steps" to stepsData,
                "createdAt" to System.currentTimeMillis()
            )
            if (plan.targetDate != null) {
                data["targetDate"] = plan.targetDate
            } else {
                data["targetDate"] = null
            }

            docRef.set(data).await()
            Resource.Success(docRef.id)
        } catch (e: Exception) {
            Resource.Error("Gagal menambahkan rencana: ${e.message}", e)
        }
    }

    override suspend fun updatePlan(plan: PlanItem): Resource<Unit> {
        val uid = currentUserId ?: return Resource.Error("Pengguna belum login")
        if (plan.id.isBlank()) return Resource.Error("ID rencana tidak valid")

        return try {
            val stepsData = plan.steps.map { stepToMap(it) }

            val data = mutableMapOf<String, Any?>(
                "title" to plan.title.trim(),
                "description" to plan.description.trim(),
                "estimatedCost" to plan.estimatedCost,
                "currentSaved" to plan.currentSaved,
                "priority" to plan.priority.name,
                "status" to plan.status.name,
                "steps" to stepsData
            )
            if (plan.targetDate != null) {
                data["targetDate"] = plan.targetDate
            } else {
                data["targetDate"] = null
            }

            firestore.collection("users")
                .document(uid)
                .collection("plans")
                .document(plan.id)
                .update(data)
                .await()

            Resource.Success(Unit)
        } catch (e: Exception) {
            Resource.Error("Gagal memperbarui rencana: ${e.message}", e)
        }
    }

    override suspend fun addSavingToPlan(planId: String, amount: Double): Resource<Unit> {
        val uid = currentUserId ?: return Resource.Error("Pengguna belum login")
        if (amount <= 0) return Resource.Error("Nominal tabungan harus lebih dari 0")

        return try {
            firestore.collection("users")
                .document(uid)
                .collection("plans")
                .document(planId)
                .update("currentSaved", FieldValue.increment(amount))
                .await()

            Resource.Success(Unit)
        } catch (e: Exception) {
            Resource.Error("Gagal menambah tabungan rencana: ${e.message}", e)
        }
    }

    override suspend fun addSavingToStep(planId: String, stepId: String, amount: Double): Resource<Unit> {
        val uid = currentUserId ?: return Resource.Error("Pengguna belum login")
        if (amount <= 0) return Resource.Error("Nominal tabungan harus lebih dari 0")

        return try {
            val docRef = firestore.collection("users")
                .document(uid)
                .collection("plans")
                .document(planId)

            val snap = docRef.get().await()
            @Suppress("UNCHECKED_CAST")
            val stepsRaw = snap.get("steps") as? List<Map<String, Any>>
            val currentSteps = stepsRaw?.map { parseStep(it) }.orEmpty()

            val (updatedSteps, found) = addSavingInSteps(currentSteps, stepId, amount)
            if (!found) return Resource.Error("Tahap tidak ditemukan")

            val updatedMap = updatedSteps.map { stepToMap(it) }

            // Menambah tabungan pada sub-tahap sekaligus ikut terakumulasi pada rencana induk
            docRef.update(
                mapOf(
                    "steps" to updatedMap,
                    "currentSaved" to FieldValue.increment(amount)
                )
            ).await()

            Resource.Success(Unit)
        } catch (e: Exception) {
            Resource.Error("Gagal menambah tabungan sub-tahap: ${e.message}", e)
        }
    }

    override suspend fun deletePlan(planId: String): Resource<Unit> {
        val uid = currentUserId ?: return Resource.Error("Pengguna belum login")
        return try {
            firestore.collection("users")
                .document(uid)
                .collection("plans")
                .document(planId)
                .delete()
                .await()

            Resource.Success(Unit)
        } catch (e: Exception) {
            Resource.Error("Gagal menghapus rencana: ${e.message}", e)
        }
    }

    override suspend fun toggleStepCompletion(planId: String, stepId: String): Resource<Unit> {
        val uid = currentUserId ?: return Resource.Error("Pengguna belum login")
        return try {
            val docRef = firestore.collection("users")
                .document(uid)
                .collection("plans")
                .document(planId)

            val snap = docRef.get().await()
            @Suppress("UNCHECKED_CAST")
            val stepsRaw = snap.get("steps") as? List<Map<String, Any>>
            val currentSteps = stepsRaw?.map { parseStep(it) }.orEmpty()

            val updatedSteps = toggleInSteps(currentSteps, stepId)
            val updatedMap = updatedSteps.map { stepToMap(it) }

            docRef.update("steps", updatedMap).await()
            Resource.Success(Unit)
        } catch (e: Exception) {
            Resource.Error("Gagal mengubah status tahap: ${e.message}", e)
        }
    }

    override suspend fun addStepToPlan(planId: String, parentStepId: String?, step: PlanStep): Resource<Unit> {
        val uid = currentUserId ?: return Resource.Error("Pengguna belum login")
        return try {
            val docRef = firestore.collection("users")
                .document(uid)
                .collection("plans")
                .document(planId)

            val snap = docRef.get().await()
            @Suppress("UNCHECKED_CAST")
            val stepsRaw = snap.get("steps") as? List<Map<String, Any>>
            val currentSteps = stepsRaw?.map { parseStep(it) }.orEmpty()

            val updatedSteps = addInSteps(currentSteps, parentStepId, step)
            val updatedMap = updatedSteps.map { stepToMap(it) }

            docRef.update("steps", updatedMap).await()
            Resource.Success(Unit)
        } catch (e: Exception) {
            Resource.Error("Gagal menambahkan tahap: ${e.message}", e)
        }
    }

    override suspend fun deleteStepFromPlan(planId: String, stepId: String): Resource<Unit> {
        val uid = currentUserId ?: return Resource.Error("Pengguna belum login")
        return try {
            val docRef = firestore.collection("users")
                .document(uid)
                .collection("plans")
                .document(planId)

            val snap = docRef.get().await()
            @Suppress("UNCHECKED_CAST")
            val stepsRaw = snap.get("steps") as? List<Map<String, Any>>
            val currentSteps = stepsRaw?.map { parseStep(it) }.orEmpty()

            val updatedSteps = deleteFromSteps(currentSteps, stepId)
            val updatedMap = updatedSteps.map { stepToMap(it) }

            docRef.update("steps", updatedMap).await()
            Resource.Success(Unit)
        } catch (e: Exception) {
            Resource.Error("Gagal menghapus tahap: ${e.message}", e)
        }
    }
}
