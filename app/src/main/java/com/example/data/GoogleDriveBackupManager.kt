package com.example.data

import android.accounts.Account
import android.content.Context
import android.util.Log
import com.google.android.gms.auth.GoogleAuthUtil
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInAccount
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class GoogleDriveBackupFile(
    val id: String,
    val name: String,
    val modifiedTime: String
)

class GoogleDriveBackupManager(
    private val context: Context,
    private val repository: KhataRepository
) {
    private val preferences by lazy {
        context.getSharedPreferences("google_cloud_sync_prefs", Context.MODE_PRIVATE)
    }
    private val payloadAdapter by lazy {
        Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
            .adapter(LedgerBackupPayload::class.java)
    }

    fun getSignedInEmail(): String? = preferences.getString(KEY_ACCOUNT_EMAIL, null)

    fun setSignedInEmail(email: String) {
        preferences.edit().putString(KEY_ACCOUNT_EMAIL, email).apply()
    }

    fun clearSignedInEmail() {
        preferences.edit().remove(KEY_ACCOUNT_EMAIL).apply()
    }

    suspend fun uploadCurrentLedger(): String = withContext(Dispatchers.IO) {
        val account = requireAccount()
        val payload = LedgerBackupPayload(
            customers = repository.allCustomers.first(),
            transactions = repository.allTransactions.first(),
            backupTime = System.currentTimeMillis()
        )
        val json = payloadAdapter.toJson(payload)
        val date = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date(payload.backupTime))
        val metadata = JSONObject()
            .put("name", "OkKhata_Backup_$date.json")
            .put("mimeType", "application/json")
            .put("parents", JSONArray().put("appDataFolder"))
        val boundary = "okkhata_${UUID.randomUUID()}"
        val multipart = buildString {
            append("--").append(boundary).append("\r\n")
            append("Content-Type: application/json; charset=UTF-8\r\n\r\n")
            append(metadata.toString()).append("\r\n")
            append("--").append(boundary).append("\r\n")
            append("Content-Type: application/json; charset=UTF-8\r\n\r\n")
            append(json).append("\r\n")
            append("--").append(boundary).append("--")
        }
        val url = "$UPLOAD_URL?uploadType=multipart&fields=id"
        val response = driveRequest(account, "POST", url, multipart, "multipart/related; boundary=$boundary")
        JSONObject(response).optString("id").takeIf { it.isNotBlank() }
            ?: throw IOException("Google Drive did not return a backup ID.")
    }

    suspend fun listBackups(): List<GoogleDriveBackupFile> = withContext(Dispatchers.IO) {
        val account = requireAccount()
        val query = "'appDataFolder' in parents and name contains 'OkKhata_Backup_' and trashed = false"
        val url = "$DRIVE_URL/files?q=${encode(query)}&spaces=appDataFolder&pageSize=50&orderBy=modifiedTime%20desc&fields=files(id,name,modifiedTime)"
        val response = JSONObject(driveRequest(account, "GET", url))
        val files = response.optJSONArray("files") ?: JSONArray()
        buildList(files.length()) {
            for (index in 0 until files.length()) {
                val file = files.optJSONObject(index) ?: continue
                val id = file.optString("id")
                val name = file.optString("name")
                if (id.isNotBlank() && name.isNotBlank()) {
                    add(GoogleDriveBackupFile(id, name, file.optString("modifiedTime")))
                }
            }
        }
    }

    suspend fun restoreBackup(fileId: String): File = withContext(Dispatchers.IO) {
        require(fileId.isNotBlank()) { "Choose a valid Google Drive backup." }
        val account = requireAccount()
        val url = "$DRIVE_URL/files/${encode(fileId)}?alt=media"
        val json = driveRequest(account, "GET", url)
        if (json.toByteArray(Charsets.UTF_8).size > MAX_BACKUP_BYTES) {
            throw IOException("Backup is too large to restore.")
        }
        val payload = payloadAdapter.fromJson(json)
            ?: throw IOException("This file is not a valid OkKhata backup.")
        validatePayload(payload)

        val safetyCopy = saveSafetyCopy()
        repository.replaceAllData(payload.customers, payload.transactions)

        val localBackup = File(context.filesDir, "okkhata_auto_backup.json")
        val tempBackup = File(context.filesDir, "okkhata_auto_backup.json.tmp")
        tempBackup.writeText(json, Charsets.UTF_8)
        if (!tempBackup.renameTo(localBackup)) {
            tempBackup.copyTo(localBackup, overwrite = true)
            tempBackup.delete()
        }
        safetyCopy
    }

    private suspend fun saveSafetyCopy(): File {
        val payload = LedgerBackupPayload(
            customers = repository.allCustomers.first(),
            transactions = repository.allTransactions.first(),
            backupTime = System.currentTimeMillis()
        )
        val directory = File(context.filesDir, "backups")
        if (!directory.exists() && !directory.mkdirs()) {
            throw IOException("Could not create a safety-backup folder.")
        }
        val file = File(directory, "OkKhata_Before_Restore_${payload.backupTime}.json")
        val temporary = File(directory, "${file.name}.tmp")
        temporary.writeText(payloadAdapter.toJson(payload), Charsets.UTF_8)
        if (!temporary.renameTo(file)) {
            temporary.copyTo(file, overwrite = true)
            temporary.delete()
        }
        return file
    }

    private fun validatePayload(payload: LedgerBackupPayload) {
        val customerIds = payload.customers.map { it.id }
        if (customerIds.any { it <= 0 } || customerIds.toSet().size != customerIds.size) {
            throw IOException("Backup has invalid or duplicate customer IDs.")
        }
        val customerIdSet = customerIds.toHashSet()
        val transactionIds = payload.transactions.map { it.id }
        if (transactionIds.any { it <= 0 } ||
            transactionIds.toSet().size != transactionIds.size ||
            payload.transactions.any { it.customerId !in customerIdSet || !it.amount.isFinite() || it.amount < 0.0 }
        ) {
            throw IOException("Backup contains invalid ledger entries.")
        }
    }

    private fun requireAccount(): GoogleSignInAccount {
        return GoogleSignIn.getLastSignedInAccount(context)
            ?: throw IOException("Sign in to Google Drive again and retry.")
    }

    private fun driveRequest(
        account: GoogleSignInAccount,
        method: String,
        url: String,
        body: String? = null,
        contentType: String? = null
    ): String {
        val googleAccount: Account = account.account
            ?: throw IOException("The selected Google account is unavailable.")
        var token = GoogleAuthUtil.getToken(context, googleAccount, "oauth2:$DRIVE_SCOPE")
        repeat(2) { attempt ->
            val connection = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = 30_000
                readTimeout = 60_000
                setRequestProperty("Authorization", "Bearer $token")
                if (body != null) {
                    doOutput = true
                    setRequestProperty("Content-Type", contentType ?: "application/json; charset=UTF-8")
                }
            }
            try {
                if (body != null) {
                    connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                }
                val status = connection.responseCode
                if (status == HttpURLConnection.HTTP_UNAUTHORIZED && attempt == 0) {
                    GoogleAuthUtil.clearToken(context, token)
                    token = GoogleAuthUtil.getToken(context, googleAccount, "oauth2:$DRIVE_SCOPE")
                    return@repeat
                }
                val stream = if (status in 200..299) connection.inputStream else connection.errorStream
                val response = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                if (status !in 200..299) {
                    Log.w(TAG, "Google Drive request failed with HTTP $status")
                    throw IOException("Google Drive request failed (HTTP $status).")
                }
                return response
            } finally {
                connection.disconnect()
            }
        }
        throw IOException("Google Drive authorization expired. Sign in again and retry.")
    }

    private fun encode(value: String): String =
        URLEncoder.encode(value, Charsets.UTF_8.name()).replace("+", "%20")

    companion object {
        const val DRIVE_SCOPE = "https://www.googleapis.com/auth/drive.appdata"
        private const val KEY_ACCOUNT_EMAIL = "drive_account_email"
        private const val TAG = "GoogleDriveBackup"
        private const val MAX_BACKUP_BYTES = 50L * 1024L * 1024L
        private const val DRIVE_URL = "https://www.googleapis.com/drive/v3"
        private const val UPLOAD_URL = "https://www.googleapis.com/upload/drive/v3/files"
    }
}
