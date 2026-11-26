package com.example.manajerku.data.repository

import android.content.Context
import com.example.manajerku.utils.Resource
import com.google.android.gms.auth.GoogleAuthUtil
import com.google.android.gms.auth.api.signin.GoogleSignInAccount
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

interface BackupRepository {
    suspend fun exportDataToJson(): Resource<String>
    suspend fun importDataFromJson(jsonString: String): Resource<String>
    suspend fun saveBackupToFile(context: Context, jsonString: String): Resource<File>
    suspend fun uploadToGoogleDrive(context: Context, account: GoogleSignInAccount, jsonContent: String): Resource<String>
    suspend fun downloadLatestFromGoogleDrive(context: Context, account: GoogleSignInAccount): Resource<String>
    fun getLastBackupTime(context: Context): Long
    fun setLastBackupTime(context: Context, timestamp: Long)
    fun isAutoBackupEnabled(context: Context): Boolean
    fun setAutoBackupEnabled(context: Context, enabled: Boolean)
}

class BackupRepositoryImpl(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) : BackupRepository {

    private val currentUserId: String?
        get() = auth.currentUser?.uid

    private val PREF_NAME = "manajerku_backup_pref"
    private val KEY_LAST_BACKUP = "last_backup_time"
    private val KEY_AUTO_BACKUP = "auto_backup_enabled"
    private val DRIVE_SCOPE = "oauth2:https://www.googleapis.com/auth/drive.file"

    override fun getLastBackupTime(context: Context): Long {
        val pref = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        return pref.getLong(KEY_LAST_BACKUP, 0L)
    }

    override fun setLastBackupTime(context: Context, timestamp: Long) {
        val pref = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        pref.edit().putLong(KEY_LAST_BACKUP, timestamp).apply()
    }

    override fun isAutoBackupEnabled(context: Context): Boolean {
        val pref = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        return pref.getBoolean(KEY_AUTO_BACKUP, false)
    }

    override fun setAutoBackupEnabled(context: Context, enabled: Boolean) {
        val pref = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        pref.edit().putBoolean(KEY_AUTO_BACKUP, enabled).apply()
    }

    override suspend fun exportDataToJson(): Resource<String> = withContext(Dispatchers.IO) {
        val uid = currentUserId ?: return@withContext Resource.Error("Pengguna belum login")

        try {
            val userDoc = firestore.collection("users").document(uid)

            val transactionsSnap = userDoc.collection("transactions").get().await()
            val plansSnap = userDoc.collection("plans").get().await()
            val tasksSnap = userDoc.collection("tasks").get().await()
            val remindersSnap = userDoc.collection("reminders").get().await()
            val categoriesSnap = userDoc.collection("categories").get().await()
            val profileSnap = userDoc.collection("settings").document("profile").get().await()

            val rootJson = JSONObject().apply {
                put("version", 1)
                put("app", "Manajerku")
                put("backupDate", System.currentTimeMillis())
                put("uid", uid)

                // Profile
                val profileObj = JSONObject()
                profileSnap.data?.forEach { (k, v) -> profileObj.put(k, v) }
                put("profile", profileObj)

                // Transactions
                val transArray = JSONArray()
                transactionsSnap.documents.forEach { doc ->
                    val obj = JSONObject()
                    obj.put("id", doc.id)
                    doc.data?.forEach { (k, v) -> obj.put(k, v) }
                    transArray.put(obj)
                }
                put("transactions", transArray)

                // Plans
                val plansArray = JSONArray()
                plansSnap.documents.forEach { doc ->
                    val obj = JSONObject()
                    obj.put("id", doc.id)
                    doc.data?.forEach { (k, v) -> obj.put(k, v) }
                    plansArray.put(obj)
                }
                put("plans", plansArray)

                // Tasks
                val tasksArray = JSONArray()
                tasksSnap.documents.forEach { doc ->
                    val obj = JSONObject()
                    obj.put("id", doc.id)
                    doc.data?.forEach { (k, v) -> obj.put(k, v) }
                    tasksArray.put(obj)
                }
                put("tasks", tasksArray)

                // Reminders
                val remindersArray = JSONArray()
                remindersSnap.documents.forEach { doc ->
                    val obj = JSONObject()
                    obj.put("id", doc.id)
                    doc.data?.forEach { (k, v) -> obj.put(k, v) }
                    remindersArray.put(obj)
                }
                put("reminders", remindersArray)

                // Categories
                val categoriesArray = JSONArray()
                categoriesSnap.documents.forEach { doc ->
                    val obj = JSONObject()
                    obj.put("id", doc.id)
                    doc.data?.forEach { (k, v) -> obj.put(k, v) }
                    categoriesArray.put(obj)
                }
                put("categories", categoriesArray)
            }

            Resource.Success(rootJson.toString(2))
        } catch (e: Exception) {
            Resource.Error("Gagal mengekspor data: ${e.message}", e)
        }
    }

    override suspend fun importDataFromJson(jsonString: String): Resource<String> = withContext(Dispatchers.IO) {
        val uid = currentUserId ?: return@withContext Resource.Error("Pengguna belum login")

        try {
            val rootJson = JSONObject(jsonString)

            // Validation
            if (!rootJson.has("app") || rootJson.getString("app") != "Manajerku") {
                return@withContext Resource.Error("File tidak valid. Bukan file cadangan Manajerku.")
            }

            val version = rootJson.optInt("version", 1)
            if (version > 1) {
                return@withContext Resource.Error("Versi file cadangan tidak didukung. Harap perbarui aplikasi.")
            }

            val userDoc = firestore.collection("users").document(uid)
            val batch = firestore.batch()

            var countTransactions = 0
            var countPlans = 0
            var countTasks = 0
            var countReminders = 0
            var countCategories = 0

            // Restore Transactions
            val transArray = rootJson.optJSONArray("transactions")
            if (transArray != null) {
                for (i in 0 until transArray.length()) {
                    val obj = transArray.getJSONObject(i)
                    val id = obj.optString("id", "").ifBlank { userDoc.collection("transactions").document().id }
                    val map = mutableMapOf<String, Any>()
                    obj.keys().forEach { k ->
                        if (k != "id") map[k] = obj.get(k)
                    }
                    val docRef = userDoc.collection("transactions").document(id)
                    batch.set(docRef, map, SetOptions.merge())
                    countTransactions++
                }
            }

            // Restore Plans
            val plansArray = rootJson.optJSONArray("plans")
            if (plansArray != null) {
                for (i in 0 until plansArray.length()) {
                    val obj = plansArray.getJSONObject(i)
                    val id = obj.optString("id", "").ifBlank { userDoc.collection("plans").document().id }
                    val map = mutableMapOf<String, Any>()
                    obj.keys().forEach { k ->
                        if (k != "id") map[k] = obj.get(k)
                    }
                    val docRef = userDoc.collection("plans").document(id)
                    batch.set(docRef, map, SetOptions.merge())
                    countPlans++
                }
            }

            // Restore Tasks
            val tasksArray = rootJson.optJSONArray("tasks")
            if (tasksArray != null) {
                for (i in 0 until tasksArray.length()) {
                    val obj = tasksArray.getJSONObject(i)
                    val id = obj.optString("id", "").ifBlank { userDoc.collection("tasks").document().id }
                    val map = mutableMapOf<String, Any>()
                    obj.keys().forEach { k ->
                        if (k != "id") map[k] = obj.get(k)
                    }
                    val docRef = userDoc.collection("tasks").document(id)
                    batch.set(docRef, map, SetOptions.merge())
                    countTasks++
                }
            }

            // Restore Reminders
            val remindersArray = rootJson.optJSONArray("reminders")
            if (remindersArray != null) {
                for (i in 0 until remindersArray.length()) {
                    val obj = remindersArray.getJSONObject(i)
                    val id = obj.optString("id", "").ifBlank { userDoc.collection("reminders").document().id }
                    val map = mutableMapOf<String, Any>()
                    obj.keys().forEach { k ->
                        if (k != "id") map[k] = obj.get(k)
                    }
                    val docRef = userDoc.collection("reminders").document(id)
                    batch.set(docRef, map, SetOptions.merge())
                    countReminders++
                }
            }

            // Restore Categories
            val categoriesArray = rootJson.optJSONArray("categories")
            if (categoriesArray != null) {
                for (i in 0 until categoriesArray.length()) {
                    val obj = categoriesArray.getJSONObject(i)
                    val id = obj.optString("id", "").ifBlank { userDoc.collection("categories").document().id }
                    val map = mutableMapOf<String, Any>()
                    obj.keys().forEach { k ->
                        if (k != "id") map[k] = obj.get(k)
                    }
                    val docRef = userDoc.collection("categories").document(id)
                    batch.set(docRef, map, SetOptions.merge())
                    countCategories++
                }
            }

            // Commit batch without deleting old data beforehand
            batch.commit().await()

            Resource.Success(
                "Data berhasil dipulihkan! ($countTransactions transaksi, $countPlans rencana, $countTasks tugas, $countReminders pengingat, $countCategories kategori)."
            )
        } catch (e: Exception) {
            Resource.Error("Gagal memulihkan data: ${e.message}", e)
        }
    }

    override suspend fun saveBackupToFile(context: Context, jsonString: String): Resource<File> = withContext(Dispatchers.IO) {
        try {
            val fileName = "manajerku_backup_${System.currentTimeMillis()}.json"
            val file = File(context.getExternalFilesDir(null), fileName)
            file.writeText(jsonString)
            Resource.Success(file)
        } catch (e: Exception) {
            Resource.Error("Gagal menyimpan file cadangan: ${e.message}", e)
        }
    }

    override suspend fun uploadToGoogleDrive(
        context: Context,
        account: GoogleSignInAccount,
        jsonContent: String
    ): Resource<String> = withContext(Dispatchers.IO) {
        try {
            val token = GoogleAuthUtil.getToken(context, account.account!!, DRIVE_SCOPE)

            // Step 1: Find or create "Manajerku" folder
            val folderId = getOrCreateDriveFolder(token, "Manajerku")

            // Step 2: Upload file with multipart upload
            val fileName = "manajerku_backup_${System.currentTimeMillis()}.json"
            val boundary = "-------ManajerkuBoundary" + System.currentTimeMillis()

            val url = URL("https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart")
            val conn = url.openConnection() as HttpURLConnection
            conn.requestMethod = "POST"
            conn.setRequestProperty("Authorization", "Bearer $token")
            conn.setRequestProperty("Content-Type", "multipart/related; boundary=$boundary")
            conn.doOutput = true

            val metadataJson = JSONObject().apply {
                put("name", fileName)
                put("mimeType", "application/json")
                put("parents", JSONArray().put(folderId))
            }

            conn.outputStream.use { os ->
                val writer = OutputStreamWriter(os, "UTF-8")
                // Metadata part
                writer.write("--$boundary\r\n")
                writer.write("Content-Type: application/json; charset=UTF-8\r\n\r\n")
                writer.write(metadataJson.toString())
                writer.write("\r\n")

                // Media part
                writer.write("--$boundary\r\n")
                writer.write("Content-Type: application/json\r\n\r\n")
                writer.write(jsonContent)
                writer.write("\r\n")

                writer.write("--$boundary--\r\n")
                writer.flush()
            }

            val responseCode = conn.responseCode
            if (responseCode in 200..299) {
                setLastBackupTime(context, System.currentTimeMillis())
                Resource.Success("Cadangan berhasil disimpan ke Google Drive di folder Manajerku!")
            } else {
                val errorStream = conn.errorStream?.bufferedReader()?.use { it.readText() } ?: ""
                Resource.Error("Google Drive HTTP $responseCode: $errorStream")
            }
        } catch (e: Exception) {
            Resource.Error("Gagal mengunggah ke Google Drive: ${e.message}", e)
        }
    }

    override suspend fun downloadLatestFromGoogleDrive(
        context: Context,
        account: GoogleSignInAccount
    ): Resource<String> = withContext(Dispatchers.IO) {
        try {
            val token = GoogleAuthUtil.getToken(context, account.account!!, DRIVE_SCOPE)

            val folderId = getOrCreateDriveFolder(token, "Manajerku")

            // Search files in folder ordered by createdTime desc
            val query = URLEncoder.encode("'$folderId' in parents and mimeType = 'application/json' and trashed = false", "UTF-8")
            val listUrl = URL("https://www.googleapis.com/drive/v3/files?q=$query&orderBy=createdTime%20desc&pageSize=1&fields=files(id,name,createdTime)")

            val conn = listUrl.openConnection() as HttpURLConnection
            conn.requestMethod = "GET"
            conn.setRequestProperty("Authorization", "Bearer $token")

            if (conn.responseCode !in 200..299) {
                return@withContext Resource.Error("Gagal mencari file di Google Drive (HTTP ${conn.responseCode})")
            }

            val responseText = conn.inputStream.bufferedReader().use { it.readText() }
            val listObj = JSONObject(responseText)
            val files = listObj.optJSONArray("files")

            if (files == null || files.length() == 0) {
                return@withContext Resource.Error("Tidak ada file cadangan yang ditemukan di folder Manajerku Google Drive Anda.")
            }

            val fileId = files.getJSONObject(0).getString("id")

            // Download file content
            val downloadUrl = URL("https://www.googleapis.com/drive/v3/files/$fileId?alt=media")
            val downConn = downloadUrl.openConnection() as HttpURLConnection
            downConn.requestMethod = "GET"
            downConn.setRequestProperty("Authorization", "Bearer $token")

            if (downConn.responseCode !in 200..299) {
                return@withContext Resource.Error("Gagal mengunduh file cadangan dari Google Drive (HTTP ${downConn.responseCode})")
            }

            val content = downConn.inputStream.bufferedReader().use { it.readText() }
            Resource.Success(content)
        } catch (e: Exception) {
            Resource.Error("Gagal mengambil cadangan dari Google Drive: ${e.message}", e)
        }
    }

    private fun getOrCreateDriveFolder(token: String, folderName: String): String {
        val query = URLEncoder.encode("name = '$folderName' and mimeType = 'application/vnd.google-apps.folder' and trashed = false", "UTF-8")
        val searchUrl = URL("https://www.googleapis.com/drive/v3/files?q=$query&spaces=drive&fields=files(id,name)")

        val conn = searchUrl.openConnection() as HttpURLConnection
        conn.requestMethod = "GET"
        conn.setRequestProperty("Authorization", "Bearer $token")

        if (conn.responseCode in 200..299) {
            val response = conn.inputStream.bufferedReader().use { it.readText() }
            val files = JSONObject(response).optJSONArray("files")
            if (files != null && files.length() > 0) {
                return files.getJSONObject(0).getString("id")
            }
        }

        // Create folder
        val createUrl = URL("https://www.googleapis.com/drive/v3/files")
        val createConn = createUrl.openConnection() as HttpURLConnection
        createConn.requestMethod = "POST"
        createConn.setRequestProperty("Authorization", "Bearer $token")
        createConn.setRequestProperty("Content-Type", "application/json; charset=UTF-8")
        createConn.doOutput = true

        val folderJson = JSONObject().apply {
            put("name", folderName)
            put("mimeType", "application/vnd.google-apps.folder")
        }

        createConn.outputStream.use { os ->
            os.write(folderJson.toString().toByteArray())
            os.flush()
        }

        val createResponse = createConn.inputStream.bufferedReader().use { it.readText() }
        return JSONObject(createResponse).getString("id")
    }
}
