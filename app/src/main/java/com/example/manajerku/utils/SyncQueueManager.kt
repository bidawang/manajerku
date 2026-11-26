package com.example.manajerku.utils

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.util.Log
import com.example.manajerku.data.model.TransactionItem
import com.example.manajerku.data.model.TransactionType
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.PersistentCacheSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class SyncActionType {
    ADD_TRANSACTION,
    UPDATE_TRANSACTION,
    DELETE_TRANSACTION
}

data class PendingSyncItem(
    val syncId: String = UUID.randomUUID().toString(),
    val actionType: SyncActionType,
    val transactionId: String = "",
    val title: String = "",
    val amount: Double = 0.0,
    val type: TransactionType = TransactionType.EXPENSE,
    val category: String = "Lainnya",
    val date: Long = System.currentTimeMillis(),
    val note: String = "",
    val paymentMethod: String = "Tunai",
    val timestamp: Long = System.currentTimeMillis()
)

class SyncQueueManager(private val context: Context) {

    private val sharedPreferences = context.getSharedPreferences("manajerku_sync_queue", Context.MODE_PRIVATE)
    private val firestore = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    private val _pendingCount = MutableStateFlow(0)
    val pendingCount: StateFlow<Int> = _pendingCount.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private var isNetworkAvailable = false

    init {
        configureFirestoreOfflinePersistence()
        updatePendingCount()
        registerNetworkCallback()
    }

    private fun configureFirestoreOfflinePersistence() {
        try {
            val settings = FirebaseFirestoreSettings.Builder()
                .setLocalCacheSettings(PersistentCacheSettings.newBuilder().build())
                .build()
            firestore.firestoreSettings = settings
        } catch (e: Exception) {
            Log.w("SyncQueueManager", "Firestore offline settings configuration skipped: ${e.message}")
        }
    }

    fun isOnline(): Boolean {
        return isNetworkAvailable
    }

    private fun registerNetworkCallback() {
        val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        if (connectivityManager == null) return

        val initialNetwork = connectivityManager.activeNetwork
        val caps = connectivityManager.getNetworkCapabilities(initialNetwork)
        isNetworkAvailable = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true

        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()

        connectivityManager.registerNetworkCallback(request, object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                isNetworkAvailable = true
                Log.d("SyncQueueManager", "Terhubung ke jaringan. Memulai proses antrean sinkronisasi...")
                triggerSync()
            }

            override fun onLost(network: Network) {
                isNetworkAvailable = false
                Log.d("SyncQueueManager", "Koneksi jaringan terputus. Mode offline aktif.")
            }
        })
    }

    fun enqueueTransaction(item: TransactionItem, actionType: SyncActionType) {
        val pendingItem = PendingSyncItem(
            actionType = actionType,
            transactionId = item.id.ifBlank { UUID.randomUUID().toString() },
            title = item.title,
            amount = item.amount,
            type = item.type,
            category = item.category,
            date = item.date,
            note = item.note,
            paymentMethod = item.paymentMethod
        )

        val queue = getQueue().toMutableList()
        queue.add(pendingItem)
        saveQueue(queue)
        updatePendingCount()

        if (isNetworkAvailable) {
            triggerSync()
        }
    }

    fun enqueueDeleteTransaction(transactionId: String) {
        val pendingItem = PendingSyncItem(
            actionType = SyncActionType.DELETE_TRANSACTION,
            transactionId = transactionId
        )

        val queue = getQueue().toMutableList()
        queue.add(pendingItem)
        saveQueue(queue)
        updatePendingCount()

        if (isNetworkAvailable) {
            triggerSync()
        }
    }

    fun triggerSync() {
        if (_isSyncing.value) return
        scope.launch {
            flushQueue()
        }
    }

    private suspend fun flushQueue() {
        val uid = auth.currentUser?.uid ?: return
        val queue = getQueue().toMutableList()
        if (queue.isEmpty()) return

        _isSyncing.value = true
        val remainingQueue = mutableListOf<PendingSyncItem>()

        for (item in queue) {
            val success = processItem(uid, item)
            if (!success) {
                // If an item fails due to connection loss during sync, keep it and remaining in queue
                remainingQueue.add(item)
            }
        }

        saveQueue(remainingQueue)
        updatePendingCount()
        _isSyncing.value = false
    }

    private suspend fun processItem(uid: String, item: PendingSyncItem): Boolean {
        return try {
            val userTransColl = firestore.collection("users")
                .document(uid)
                .collection("transactions")

            when (item.actionType) {
                SyncActionType.ADD_TRANSACTION, SyncActionType.UPDATE_TRANSACTION -> {
                    val data = mapOf(
                        "title" to item.title.trim(),
                        "amount" to item.amount,
                        "type" to item.type.name,
                        "category" to item.category,
                        "date" to item.date,
                        "note" to item.note.trim(),
                        "paymentMethod" to item.paymentMethod,
                        "createdAt" to item.timestamp,
                        "updatedAt" to System.currentTimeMillis()
                    )
                    userTransColl.document(item.transactionId)
                        .set(data, com.google.firebase.firestore.SetOptions.merge())
                        .await()
                }
                SyncActionType.DELETE_TRANSACTION -> {
                    userTransColl.document(item.transactionId)
                        .delete()
                        .await()
                }
            }
            true
        } catch (e: Exception) {
            Log.e("SyncQueueManager", "Gagal menyinkronkan item ${item.syncId}: ${e.message}")
            false
        }
    }

    fun getQueue(): List<PendingSyncItem> {
        val jsonString = sharedPreferences.getString("pending_items", "[]") ?: "[]"
        val list = mutableListOf<PendingSyncItem>()
        try {
            val array = JSONArray(jsonString)
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                list.add(
                    PendingSyncItem(
                        syncId = obj.optString("syncId"),
                        actionType = SyncActionType.valueOf(obj.optString("actionType", SyncActionType.ADD_TRANSACTION.name)),
                        transactionId = obj.optString("transactionId"),
                        title = obj.optString("title"),
                        amount = obj.optDouble("amount", 0.0),
                        type = TransactionType.valueOf(obj.optString("type", TransactionType.EXPENSE.name)),
                        category = obj.optString("category", "Lainnya"),
                        date = obj.optLong("date", System.currentTimeMillis()),
                        note = obj.optString("note"),
                        paymentMethod = obj.optString("paymentMethod", "Tunai"),
                        timestamp = obj.optLong("timestamp", System.currentTimeMillis())
                    )
                )
            }
        } catch (e: Exception) {
            Log.e("SyncQueueManager", "Gagal membaca antrean dari SharedPreferences: ${e.message}")
        }
        return list
    }

    private fun saveQueue(queue: List<PendingSyncItem>) {
        val array = JSONArray()
        queue.forEach { item ->
            val obj = JSONObject().apply {
                put("syncId", item.syncId)
                put("actionType", item.actionType.name)
                put("transactionId", item.transactionId)
                put("title", item.title)
                put("amount", item.amount)
                put("type", item.type.name)
                put("category", item.category)
                put("date", item.date)
                put("note", item.note)
                put("paymentMethod", item.paymentMethod)
                put("timestamp", item.timestamp)
            }
            array.put(obj)
        }
        sharedPreferences.edit().putString("pending_items", array.toString()).apply()
    }

    private fun updatePendingCount() {
        _pendingCount.value = getQueue().size
    }
}
