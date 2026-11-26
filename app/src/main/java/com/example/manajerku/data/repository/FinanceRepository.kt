package com.example.manajerku.data.repository

import com.example.manajerku.data.model.CategoryBreakdown
import com.example.manajerku.data.model.CategoryItem
import com.example.manajerku.data.model.FinancePeriod
import com.example.manajerku.data.model.FinanceSummary
import com.example.manajerku.data.model.PeriodBarPoint
import com.example.manajerku.data.model.TransactionItem
import com.example.manajerku.data.model.TransactionType
import com.example.manajerku.utils.Resource
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

import com.example.manajerku.utils.SyncActionType
import com.example.manajerku.utils.SyncQueueManager
import android.content.Context
import com.example.manajerku.widget.WidgetUtils

interface FinanceRepository {
    fun getTransactions(): Flow<Resource<List<TransactionItem>>>
    fun getCategories(): Flow<Resource<List<CategoryItem>>>
    suspend fun addTransaction(transaction: TransactionItem): Resource<String>
    suspend fun updateTransaction(transaction: TransactionItem): Resource<Unit>
    suspend fun deleteTransaction(transactionId: String): Resource<Unit>
    suspend fun addCategory(category: CategoryItem): Resource<String>
    suspend fun deleteCategory(categoryId: String): Resource<Unit>
    fun getFinanceSummary(period: FinancePeriod): Flow<Resource<FinanceSummary>>
}

class FinanceRepositoryImpl(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val context: Context? = null,
    private val syncQueueManager: SyncQueueManager? = null
) : FinanceRepository {

    private val currentUserId: String?
        get() = auth.currentUser?.uid

    override fun getTransactions(): Flow<Resource<List<TransactionItem>>> = callbackFlow {
        val uid = currentUserId
        if (uid == null) {
            trySend(Resource.Error("Pengguna belum login"))
            close()
            return@callbackFlow
        }

        trySend(Resource.Loading)

        val listener = firestore.collection("users")
            .document(uid)
            .collection("transactions")
            .orderBy("date", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(Resource.Error("Gagal memuat transaksi: ${error.message}"))
                    return@addSnapshotListener
                }

                val list = snapshot?.documents?.mapNotNull { doc ->
                    try {
                        TransactionItem(
                            id = doc.id,
                            title = doc.getString("title").orEmpty(),
                            amount = doc.getDouble("amount") ?: 0.0,
                            type = TransactionType.valueOf(doc.getString("type") ?: TransactionType.EXPENSE.name),
                            category = doc.getString("category") ?: "Lainnya",
                            date = doc.getLong("date") ?: System.currentTimeMillis(),
                            note = doc.getString("note").orEmpty(),
                            paymentMethod = doc.getString("paymentMethod") ?: "Tunai",
                            createdAt = doc.getLong("createdAt") ?: System.currentTimeMillis(),
                            updatedAt = doc.getLong("updatedAt") ?: System.currentTimeMillis()
                        )
                    } catch (_: Exception) {
                        null
                    }
                }.orEmpty()

                var totalIncome = 0.0
                var totalExpense = 0.0
                list.forEach { item ->
                    if (item.type == TransactionType.INCOME) {
                        totalIncome += item.amount
                    } else {
                        totalExpense += item.amount
                    }
                }
                context?.let {
                    WidgetUtils.saveFinanceSummary(it, totalIncome, totalExpense)
                }

                trySend(Resource.Success(list))
            }

        awaitClose { listener.remove() }
    }

    override fun getCategories(): Flow<Resource<List<CategoryItem>>> = callbackFlow {
        val uid = currentUserId
        if (uid == null) {
            trySend(Resource.Success(CategoryItem.defaultCategories))
            close()
            return@callbackFlow
        }

        val listener = firestore.collection("users")
            .document(uid)
            .collection("categories")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    // Fallback to default categories if remote fails
                    trySend(Resource.Success(CategoryItem.defaultCategories))
                    return@addSnapshotListener
                }

                val customCategories = snapshot?.documents?.mapNotNull { doc ->
                    try {
                        CategoryItem(
                            id = doc.id,
                            name = doc.getString("name").orEmpty(),
                            type = TransactionType.valueOf(doc.getString("type") ?: TransactionType.EXPENSE.name),
                            iconName = doc.getString("iconName") ?: "category",
                            colorHex = doc.getLong("colorHex") ?: 0xFF1E6091,
                            isDefault = false
                        )
                    } catch (_: Exception) {
                        null
                    }
                }.orEmpty()

                val merged = CategoryItem.defaultCategories + customCategories
                trySend(Resource.Success(merged))
            }

        awaitClose { listener.remove() }
    }

    override suspend fun addTransaction(transaction: TransactionItem): Resource<String> {
        val uid = currentUserId ?: return Resource.Error("Pengguna belum login")
        if (transaction.amount <= 0) {
            return Resource.Error("Nominal transaksi harus lebih dari 0")
        }
        if (transaction.title.isBlank()) {
            return Resource.Error("Judul transaksi tidak boleh kosong")
        }

        if (syncQueueManager != null && !syncQueueManager.isOnline()) {
            syncQueueManager.enqueueTransaction(transaction, SyncActionType.ADD_TRANSACTION)
            return Resource.Success("offline_${System.currentTimeMillis()}")
        }

        return try {
            val docRef = firestore.collection("users")
                .document(uid)
                .collection("transactions")
                .document()

            val data = mapOf(
                "title" to transaction.title.trim(),
                "amount" to transaction.amount,
                "type" to transaction.type.name,
                "category" to transaction.category,
                "date" to transaction.date,
                "note" to transaction.note.trim(),
                "paymentMethod" to transaction.paymentMethod,
                "createdAt" to System.currentTimeMillis(),
                "updatedAt" to System.currentTimeMillis()
            )

            docRef.set(data).await()
            Resource.Success(docRef.id)
        } catch (e: Exception) {
            if (syncQueueManager != null) {
                syncQueueManager.enqueueTransaction(transaction, SyncActionType.ADD_TRANSACTION)
                Resource.Success("offline_${System.currentTimeMillis()}")
            } else {
                Resource.Error("Gagal menambahkan transaksi: ${e.message}", e)
            }
        }
    }

    override suspend fun updateTransaction(transaction: TransactionItem): Resource<Unit> {
        val uid = currentUserId ?: return Resource.Error("Pengguna belum login")
        if (transaction.id.isBlank()) {
            return Resource.Error("ID Transaksi tidak valid")
        }
        if (transaction.amount <= 0) {
            return Resource.Error("Nominal transaksi harus lebih dari 0")
        }

        if (syncQueueManager != null && !syncQueueManager.isOnline()) {
            syncQueueManager.enqueueTransaction(transaction, SyncActionType.UPDATE_TRANSACTION)
            return Resource.Success(Unit)
        }

        return try {
            val data = mapOf(
                "title" to transaction.title.trim(),
                "amount" to transaction.amount,
                "type" to transaction.type.name,
                "category" to transaction.category,
                "date" to transaction.date,
                "note" to transaction.note.trim(),
                "paymentMethod" to transaction.paymentMethod,
                "updatedAt" to System.currentTimeMillis()
            )

            firestore.collection("users")
                .document(uid)
                .collection("transactions")
                .document(transaction.id)
                .update(data)
                .await()

            Resource.Success(Unit)
        } catch (e: Exception) {
            if (syncQueueManager != null) {
                syncQueueManager.enqueueTransaction(transaction, SyncActionType.UPDATE_TRANSACTION)
                Resource.Success(Unit)
            } else {
                Resource.Error("Gagal memperbarui transaksi: ${e.message}", e)
            }
        }
    }

    override suspend fun deleteTransaction(transactionId: String): Resource<Unit> {
        val uid = currentUserId ?: return Resource.Error("Pengguna belum login")
        if (syncQueueManager != null && !syncQueueManager.isOnline()) {
            syncQueueManager.enqueueDeleteTransaction(transactionId)
            return Resource.Success(Unit)
        }

        return try {
            firestore.collection("users")
                .document(uid)
                .collection("transactions")
                .document(transactionId)
                .delete()
                .await()
            Resource.Success(Unit)
        } catch (e: Exception) {
            if (syncQueueManager != null) {
                syncQueueManager.enqueueDeleteTransaction(transactionId)
                Resource.Success(Unit)
            } else {
                Resource.Error("Gagal menghapus transaksi: ${e.message}", e)
            }
        }
    }

    override suspend fun addCategory(category: CategoryItem): Resource<String> {
        val uid = currentUserId ?: return Resource.Error("Pengguna belum login")
        if (category.name.isBlank()) {
            return Resource.Error("Nama kategori tidak boleh kosong")
        }

        return try {
            val docRef = firestore.collection("users")
                .document(uid)
                .collection("categories")
                .document()

            val data = mapOf(
                "name" to category.name.trim(),
                "type" to category.type.name,
                "iconName" to category.iconName,
                "colorHex" to category.colorHex,
                "createdAt" to System.currentTimeMillis()
            )

            docRef.set(data).await()
            Resource.Success(docRef.id)
        } catch (e: Exception) {
            Resource.Error("Gagal menambahkan kategori: ${e.message}", e)
        }
    }

    override suspend fun deleteCategory(categoryId: String): Resource<Unit> {
        val uid = currentUserId ?: return Resource.Error("Pengguna belum login")
        return try {
            firestore.collection("users")
                .document(uid)
                .collection("categories")
                .document(categoryId)
                .delete()
                .await()
            Resource.Success(Unit)
        } catch (e: Exception) {
            Resource.Error("Gagal menghapus kategori: ${e.message}", e)
        }
    }

    override fun getFinanceSummary(period: FinancePeriod): Flow<Resource<FinanceSummary>> = callbackFlow {
        val uid = currentUserId
        if (uid == null) {
            trySend(Resource.Error("Pengguna belum login"))
            close()
            return@callbackFlow
        }

        val listener = firestore.collection("users")
            .document(uid)
            .collection("transactions")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(Resource.Error("Gagal memuat rekap: ${error.message}"))
                    return@addSnapshotListener
                }

                val allTransactions = snapshot?.documents?.mapNotNull { doc ->
                    try {
                        TransactionItem(
                            id = doc.id,
                            title = doc.getString("title").orEmpty(),
                            amount = doc.getDouble("amount") ?: 0.0,
                            type = TransactionType.valueOf(doc.getString("type") ?: TransactionType.EXPENSE.name),
                            category = doc.getString("category") ?: "Lainnya",
                            date = doc.getLong("date") ?: System.currentTimeMillis()
                        )
                    } catch (_: Exception) {
                        null
                    }
                }.orEmpty()

                // Filter transactions by period
                val calendar = Calendar.getInstance()
                val currentYear = calendar.get(Calendar.YEAR)
                val currentMonth = calendar.get(Calendar.MONTH)
                val currentDay = calendar.get(Calendar.DAY_OF_YEAR)

                val filtered = allTransactions.filter { item ->
                    calendar.timeInMillis = item.date
                    when (period) {
                        FinancePeriod.DAILY -> calendar.get(Calendar.YEAR) == currentYear &&
                                calendar.get(Calendar.DAY_OF_YEAR) == currentDay
                        FinancePeriod.MONTHLY -> calendar.get(Calendar.YEAR) == currentYear &&
                                calendar.get(Calendar.MONTH) == currentMonth
                        FinancePeriod.YEARLY -> calendar.get(Calendar.YEAR) == currentYear
                        FinancePeriod.ALL -> true
                    }
                }

                var totalIncome = 0.0
                var totalExpense = 0.0
                val categoryMap = mutableMapOf<String, Pair<Double, TransactionType>>()

                filtered.forEach { item ->
                    if (item.type == TransactionType.INCOME) {
                        totalIncome += item.amount
                    } else {
                        totalExpense += item.amount
                    }
                    val existing = categoryMap[item.category]?.first ?: 0.0
                    categoryMap[item.category] = Pair(existing + item.amount, item.type)
                }

                // Category Breakdowns
                val totalRelevant = totalIncome + totalExpense
                val breakdowns = categoryMap.map { (cat, pair) ->
                    val totalType = if (pair.second == TransactionType.INCOME) totalIncome else totalExpense
                    val pct = if (totalType > 0) ((pair.first / totalType) * 100).toFloat() else 0f
                    CategoryBreakdown(cat, pair.first, pct, pair.second)
                }.sortedByDescending { it.totalAmount }

                // Chart Points (last 7 days or last 6 months)
                val chartPoints = generateChartPoints(filtered, period)

                val summary = FinanceSummary(
                    totalIncome = totalIncome,
                    totalExpense = totalExpense,
                    transactionCount = filtered.size,
                    categoryBreakdowns = breakdowns,
                    chartPoints = chartPoints
                )

                trySend(Resource.Success(summary))
            }

        awaitClose { listener.remove() }
    }

    private fun generateChartPoints(
        transactions: List<TransactionItem>,
        period: FinancePeriod
    ): List<PeriodBarPoint> {
        val sdf = when (period) {
            FinancePeriod.DAILY -> SimpleDateFormat("HH:00", Locale.getDefault())
            FinancePeriod.MONTHLY -> SimpleDateFormat("d MMM", Locale.getDefault())
            FinancePeriod.YEARLY -> SimpleDateFormat("MMM", Locale.getDefault())
            FinancePeriod.ALL -> SimpleDateFormat("yyyy", Locale.getDefault())
        }

        val grouped = transactions.groupBy { sdf.format(Date(it.date)) }

        return grouped.map { (label, items) ->
            val income = items.filter { it.type == TransactionType.INCOME }.sumOf { it.amount }
            val expense = items.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }
            PeriodBarPoint(label, income, expense)
        }.takeLast(7)
    }
}
