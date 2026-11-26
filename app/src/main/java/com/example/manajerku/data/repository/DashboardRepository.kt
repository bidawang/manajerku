package com.example.manajerku.data.repository

import com.example.manajerku.data.model.DashboardSummary
import com.example.manajerku.data.model.PlanItem
import com.example.manajerku.data.model.PlanPriority
import com.example.manajerku.data.model.PlanStatus
import com.example.manajerku.data.model.ReminderCategory
import com.example.manajerku.data.model.ReminderItem
import com.example.manajerku.data.model.TaskItem
import com.example.manajerku.data.model.TaskPriority
import com.example.manajerku.data.model.TaskStatus
import com.example.manajerku.data.model.TransactionItem
import com.example.manajerku.data.model.TransactionType
import com.example.manajerku.utils.Resource
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import java.util.Calendar

interface DashboardRepository {
    fun getDashboardSummary(): Flow<Resource<DashboardSummary>>
}

class DashboardRepositoryImpl(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) : DashboardRepository {

    override fun getDashboardSummary(): Flow<Resource<DashboardSummary>> = callbackFlow {
        val uid = auth.currentUser?.uid
        if (uid == null) {
            trySend(Resource.Error("Pengguna belum login"))
            close()
            return@callbackFlow
        }

        trySend(Resource.Loading)

        val userDoc = firestore.collection("users").document(uid)

        // Realtime listener for transactions
        val transactionsRegistration = userDoc.collection("transactions")
            .orderBy("date", Query.Direction.DESCENDING)
            .limit(20)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(Resource.Error("Gagal memuat transaksi: ${error.message}"))
                    return@addSnapshotListener
                }

                val transactions = snapshot?.documents?.mapNotNull { doc ->
                    try {
                        TransactionItem(
                            id = doc.id,
                            title = doc.getString("title").orEmpty(),
                            amount = doc.getDouble("amount") ?: 0.0,
                            type = TransactionType.valueOf(doc.getString("type") ?: TransactionType.EXPENSE.name),
                            category = doc.getString("category") ?: "Lainnya",
                            date = doc.getLong("date") ?: System.currentTimeMillis(),
                            note = doc.getString("note").orEmpty(),
                            paymentMethod = doc.getString("paymentMethod") ?: "Tunai"
                        )
                    } catch (_: Exception) {
                        null
                    }
                }.orEmpty()

                // Calculate balances and monthly stats
                val calendar = Calendar.getInstance()
                val currentMonth = calendar.get(Calendar.MONTH)
                val currentYear = calendar.get(Calendar.YEAR)

                var totalIncomeThisMonth = 0.0
                var totalExpenseThisMonth = 0.0
                var balance = 0.0

                transactions.forEach { item ->
                    calendar.timeInMillis = item.date
                    val itemMonth = calendar.get(Calendar.MONTH)
                    val itemYear = calendar.get(Calendar.YEAR)

                    if (item.type == TransactionType.INCOME) {
                        balance += item.amount
                        if (itemMonth == currentMonth && itemYear == currentYear) {
                            totalIncomeThisMonth += item.amount
                        }
                    } else {
                        balance -= item.amount
                        if (itemMonth == currentMonth && itemYear == currentYear) {
                            totalExpenseThisMonth += item.amount
                        }
                    }
                }

                // Fetch other sub-summaries
                userDoc.collection("tasks")
                    .whereEqualTo("status", TaskStatus.TODO.name)
                    .limit(5)
                    .get()
                    .addOnSuccessListener { taskSnap ->
                        val tasks = taskSnap.documents.mapNotNull { doc ->
                            try {
                                TaskItem(
                                    id = doc.id,
                                    title = doc.getString("title").orEmpty(),
                                    description = doc.getString("description").orEmpty(),
                                    deadline = doc.getLong("deadline"),
                                    priority = TaskPriority.valueOf(doc.getString("priority") ?: TaskPriority.MEDIUM.name),
                                    status = TaskStatus.valueOf(doc.getString("status") ?: TaskStatus.TODO.name)
                                )
                            } catch (_: Exception) {
                                null
                            }
                        }

                        userDoc.collection("reminders")
                            .whereEqualTo("isCompleted", false)
                            .limit(5)
                            .get()
                            .addOnSuccessListener { reminderSnap ->
                                val reminders = reminderSnap.documents.mapNotNull { doc ->
                                    try {
                                        ReminderItem(
                                            id = doc.id,
                                            title = doc.getString("title").orEmpty(),
                                            description = doc.getString("description").orEmpty(),
                                            dateTime = doc.getLong("dateTime") ?: System.currentTimeMillis(),
                                            category = ReminderCategory.valueOf(doc.getString("category") ?: ReminderCategory.ACTIVITY.name),
                                            isCompleted = doc.getBoolean("isCompleted") ?: false
                                        )
                                    } catch (_: Exception) {
                                        null
                                    }
                                }

                                userDoc.collection("plans")
                                    .whereEqualTo("status", PlanStatus.IN_PROGRESS.name)
                                    .limit(5)
                                    .get()
                                    .addOnSuccessListener { planSnap ->
                                        val plans = planSnap.documents.mapNotNull { doc ->
                                            try {
                                                PlanItem(
                                                    id = doc.id,
                                                    title = doc.getString("title").orEmpty(),
                                                    description = doc.getString("description").orEmpty(),
                                                    targetDate = doc.getLong("targetDate"),
                                                    estimatedCost = doc.getDouble("estimatedCost") ?: 0.0,
                                                    currentSaved = doc.getDouble("currentSaved") ?: 0.0,
                                                    priority = PlanPriority.valueOf(doc.getString("priority") ?: PlanPriority.MEDIUM.name),
                                                    status = PlanStatus.valueOf(doc.getString("status") ?: PlanStatus.IN_PROGRESS.name)
                                                )
                                            } catch (_: Exception) {
                                                null
                                            }
                                        }

                                        val summary = DashboardSummary(
                                            totalBalance = balance,
                                            totalIncomeThisMonth = totalIncomeThisMonth,
                                            totalExpenseThisMonth = totalExpenseThisMonth,
                                            recentTransactions = transactions.take(5),
                                            pendingTasks = tasks,
                                            upcomingReminders = reminders,
                                            ongoingPlans = plans,
                                            totalActivitiesToday = transactions.size + tasks.size + reminders.size
                                        )
                                        trySend(Resource.Success(summary))
                                    }
                            }
                    }
            }

        awaitClose {
            transactionsRegistration.remove()
        }
    }
}
