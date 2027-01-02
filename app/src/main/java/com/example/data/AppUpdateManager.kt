package com.example.data

import android.app.DownloadManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.Settings
import android.widget.Toast
import androidx.core.content.FileProvider
import com.example.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import kotlin.coroutines.coroutineContext

data class AppUpdateInfo(
    val versionName: String,
    val versionCode: Int,
    val releaseNotes: String,
    val releaseDate: String,
    val apkUrl: String,
    val apkSizeMb: Double,
    val isMandatory: Boolean = false,
    val isUpdateAvailable: Boolean = false
)

sealed interface UpdateStatus {
    object Idle : UpdateStatus
    object Checking : UpdateStatus
    data class UpdateAvailable(val updateInfo: AppUpdateInfo) : UpdateStatus
    data class UpToDate(val currentVersion: String, val updateInfo: AppUpdateInfo) : UpdateStatus
    data class Downloading(
        val progressPercent: Int,
        val downloadedBytes: Long,
        val totalBytes: Long,
        val speedMbps: Float,
        val apkFileName: String
    ) : UpdateStatus
    data class DownloadCompleted(
        val apkFile: File,
        val apkUri: Uri,
        val versionName: String,
        val sizeMb: Double,
        val downloadLocationText: String = "Download/OkKhata_Updates"
    ) : UpdateStatus
    data class Error(val message: String) : UpdateStatus
}

data class AppApkBackupInfo(
    val backupFile: File,
    val backupUri: Uri,
    val fileName: String,
    val sizeMb: Double,
    val timestamp: Long,
    val locationPath: String
)

class AppUpdateManager(private val context: Context) {

    private val prefs = context.getSharedPreferences("app_online_update_prefs", Context.MODE_PRIVATE)

    val currentVersionName: String = try {
        BuildConfig.VERSION_NAME
    } catch (_: Exception) {
        "1.1"
    }

    val currentVersionCode: Int = try {
        BuildConfig.VERSION_CODE
    } catch (_: Exception) {
        2
    }

    // User's real GitHub repository for online updates (Releases + main/version.json)
    private val defaultApkUrl = "https://github.com/raushangaming256-boop/RKSTAKING-/releases/latest/download/OkKhata_Latest.apk"
    private val defaultServerJsonUrl = "https://raw.githubusercontent.com/raushangaming256-boop/RKSTAKING-/main/version.json"

    // Configuration keys stored in SharedPreferences
    private val KEY_SERVER_JSON_URL = "update_server_json_url"
    private val KEY_TARGET_VERSION_NAME = "update_target_version_name"
    private val KEY_TARGET_VERSION_CODE = "update_target_version_code"
    private val KEY_TARGET_APK_URL = "update_target_apk_url"
    private val KEY_TARGET_CHANGELOG = "update_target_changelog"
    private val KEY_TARGET_SIZE_MB = "update_target_size_mb"

    private val _updateStatus = MutableStateFlow<UpdateStatus>(UpdateStatus.Idle)
    val updateStatus: StateFlow<UpdateStatus> = _updateStatus.asStateFlow()

    private val _currentUpdateInfo = MutableStateFlow<AppUpdateInfo?>(null)
    val currentUpdateInfo: StateFlow<AppUpdateInfo?> = _currentUpdateInfo.asStateFlow()

    private val _appApkBackupInfo = MutableStateFlow<AppApkBackupInfo?>(null)
    val appApkBackupInfo: StateFlow<AppApkBackupInfo?> = _appApkBackupInfo.asStateFlow()

    private val _isBackingUpApk = MutableStateFlow(false)
    val isBackingUpApk: StateFlow<Boolean> = _isBackingUpApk.asStateFlow()

    private var downloadJob: Job? = null

    private val okHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .build()
    }

    init {
        // Migrate any old placeholder URLs automatically to the connected GitHub repository
        val savedJsonUrl = prefs.getString(KEY_SERVER_JSON_URL, null)
        val savedApkUrl = prefs.getString(KEY_TARGET_APK_URL, null)
        val editor = prefs.edit()
        var prefsChanged = false
        if (savedJsonUrl.isNullOrBlank() || savedJsonUrl.contains("okkhata/updates")) {
            editor.putString(KEY_SERVER_JSON_URL, defaultServerJsonUrl)
            prefsChanged = true
        }
        if (savedApkUrl.isNullOrBlank() || savedApkUrl.contains("google/ai-studio")) {
            editor.putString(KEY_TARGET_APK_URL, defaultApkUrl)
            prefsChanged = true
        }
        val savedVersion = prefs.getString(KEY_TARGET_VERSION_NAME, null)
        if (savedVersion == null || savedVersion == "1.2.0" || (savedVersion == "4.0" && prefs.getInt(KEY_TARGET_VERSION_CODE, 0) == 40)) {
            editor
                .putString(KEY_TARGET_VERSION_NAME, currentVersionName)
                .putInt(KEY_TARGET_VERSION_CODE, currentVersionCode)
                .putString(
                    KEY_TARGET_CHANGELOG,
                    "OkKhata update information is loaded from the release server."
                )
            prefsChanged = true
        }
        if (prefsChanged) editor.apply()
        // Initial setup with latest available release target
        evaluateCurrentConfig()
    }

    fun getServerJsonUrl(): String = prefs.getString(KEY_SERVER_JSON_URL, defaultServerJsonUrl) ?: defaultServerJsonUrl
    fun getTargetVersionName(): String = prefs.getString(KEY_TARGET_VERSION_NAME, currentVersionName) ?: currentVersionName
    fun getTargetVersionCode(): Int = prefs.getInt(KEY_TARGET_VERSION_CODE, currentVersionCode)
    fun getTargetApkUrl(): String = prefs.getString(KEY_TARGET_APK_URL, defaultApkUrl) ?: defaultApkUrl
    fun getTargetChangelog(): String = prefs.getString(
        KEY_TARGET_CHANGELOG,
        "OkKhata update information is loaded from the release server."
    ) ?: ""
    fun getTargetSizeMb(): Double = prefs.getFloat(KEY_TARGET_SIZE_MB, 0f).toDouble()

    /**
     * Save / Update custom configuration from UI
     * Whenever user changes target version or APK URL, it immediately refreshes update status!
     */
    fun saveCustomUpdateConfig(
        serverJsonUrl: String,
        targetVersionName: String,
        targetVersionCode: Int,
        targetApkUrl: String,
        changelog: String,
        sizeMb: Double
    ) {
        prefs.edit()
            .putString(KEY_SERVER_JSON_URL, serverJsonUrl.trim())
            .putString(KEY_TARGET_VERSION_NAME, targetVersionName.trim())
            .putInt(KEY_TARGET_VERSION_CODE, targetVersionCode)
            .putString(KEY_TARGET_APK_URL, targetApkUrl.trim())
            .putString(KEY_TARGET_CHANGELOG, changelog.trim())
            .putFloat(KEY_TARGET_SIZE_MB, sizeMb.toFloat())
            .apply()

        evaluateCurrentConfig()
    }

    /**
     * Re-evaluate update availability based on current config
     */
    fun evaluateCurrentConfig() {
        val targetVName = getTargetVersionName()
        val targetVCode = getTargetVersionCode()
        val apkUrl = getTargetApkUrl()
        val changelog = getTargetChangelog()
        val sizeMb = getTargetSizeMb()

        val isNewer = targetVCode > currentVersionCode || isVersionNewer(targetVName, currentVersionName)

        val info = AppUpdateInfo(
            versionName = targetVName,
            versionCode = targetVCode,
            releaseNotes = changelog,
            releaseDate = "Latest",
            apkUrl = apkUrl,
            apkSizeMb = sizeMb,
            isMandatory = false,
            isUpdateAvailable = isNewer
        )
        _currentUpdateInfo.value = info

        if (isNewer) {
            _updateStatus.value = UpdateStatus.UpdateAvailable(info)
        } else {
            _updateStatus.value = UpdateStatus.UpToDate(currentVersionName, info)
        }
    }

    private fun isVersionNewer(target: String, current: String): Boolean {
        return try {
            val tParts = target.removePrefix("v").split(".").map { it.toIntOrNull() ?: 0 }
            val cParts = current.removePrefix("v").split(".").map { it.toIntOrNull() ?: 0 }
            val maxLen = maxOf(tParts.size, cParts.size)
            for (i in 0 until maxLen) {
                val t = tParts.getOrElse(i) { 0 }
                val c = cParts.getOrElse(i) { 0 }
                if (t > c) return true
                if (t < c) return false
            }
            false
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Check remote server JSON endpoint for latest update
     */
    suspend fun checkForUpdatesRemote(): Result<AppUpdateInfo> = withContext(Dispatchers.IO) {
        _updateStatus.value = UpdateStatus.Checking
        val serverUrl = getServerJsonUrl()
        try {
            val request = Request.Builder().url(serverUrl).build()
            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException("Update server returned HTTP ${response.code}.")
                }
                val body = response.body?.string()?.takeIf { it.isNotBlank() }
                    ?: throw IOException("Update server returned an empty response.")
                val json = JSONObject(body)
                val vName = json.optString("versionName").takeIf { it.isNotBlank() }
                    ?: throw IOException("Update manifest has no versionName.")
                val vCode = json.optInt("versionCode", -1)
                if (vCode < 1) throw IOException("Update manifest has an invalid versionCode.")
                val apk = json.optString("apkUrl").takeIf { it.startsWith("https://", ignoreCase = true) }
                    ?: throw IOException("Update manifest has no valid HTTPS APK URL.")
                val notes = json.optString("changelog", "")
                val size = json.optDouble("sizeMb", 0.0).coerceAtLeast(0.0)
                val mandatory = json.optBoolean("isMandatory", false)
                val newer = vCode > currentVersionCode || isVersionNewer(vName, currentVersionName)
                val info = AppUpdateInfo(
                    versionName = vName,
                    versionCode = vCode,
                    releaseNotes = notes,
                    releaseDate = json.optString("releaseDate", "Latest"),
                    apkUrl = apk,
                    apkSizeMb = size,
                    isMandatory = mandatory,
                    isUpdateAvailable = newer
                )

                prefs.edit()
                    .putString(KEY_SERVER_JSON_URL, serverUrl)
                    .putString(KEY_TARGET_VERSION_NAME, vName)
                    .putInt(KEY_TARGET_VERSION_CODE, vCode)
                    .putString(KEY_TARGET_APK_URL, apk)
                    .putString(KEY_TARGET_CHANGELOG, notes)
                    .putFloat(KEY_TARGET_SIZE_MB, size.toFloat())
                    .apply()

                _currentUpdateInfo.value = info
                _updateStatus.value = if (newer) {
                    UpdateStatus.UpdateAvailable(info)
                } else {
                    UpdateStatus.UpToDate(currentVersionName, info)
                }
                return@withContext Result.success(info)
            }
        } catch (e: CancellationException) {
            _updateStatus.value = UpdateStatus.Idle
            throw e
        } catch (e: Exception) {
            val message = e.message ?: "Could not check the update server."
            _updateStatus.value = UpdateStatus.Error(message)
            return@withContext Result.failure(e)
        }
    }

    /**
     * High-speed APK streaming download with live progress and install launch.
     * Saves directly into device's primary Download folder so the user can find and install it anytime.
     */
    suspend fun startFastApkDownload(
        apkUrl: String = getTargetApkUrl(),
        versionName: String = getTargetVersionName()
    ) = withContext(Dispatchers.IO) {
        val safeVersion = versionName.replace("[^a-zA-Z0-9._-]".toRegex(), "_")
        val apkFileName = "OkKhata_v${safeVersion}.apk"
        val updateDirectory = File(
            context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.cacheDir,
            "OkKhata_Updates"
        )
        if (!updateDirectory.exists() && !updateDirectory.mkdirs()) {
            _updateStatus.value = UpdateStatus.Error("Could not create the APK download folder.")
            return@withContext
        }
        val destinationFile = File(updateDirectory, apkFileName)
        val partialFile = File(updateDirectory, "$apkFileName.part")
        _updateStatus.value = UpdateStatus.Downloading(0, 0L, 0L, 0f, apkFileName)

        try {
            if (!apkUrl.startsWith("https://", ignoreCase = true)) {
                throw IOException("The update URL must use HTTPS.")
            }
            val request = Request.Builder()
                .url(apkUrl)
                .header("Accept-Encoding", "identity")
                .build()

            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException("APK server returned HTTP ${response.code}.")
                }
                if (!response.request.url.isHttps) {
                    throw IOException("The APK server redirected to an insecure URL.")
                }
                val body = response.body ?: throw IOException("APK server returned an empty file.")
                val contentLength = body.contentLength()
                if (contentLength in 1L..(500L * 1024L)) {
                    throw IOException("The server response is too small to be an APK.")
                }
                val totalBytes = contentLength.takeIf { it > 0 }
                    ?: (getTargetSizeMb() * 1024 * 1024).toLong().coerceAtLeast(1L)
                var totalRead = 0L
                var bytesSinceUpdate = 0L
                var lastUpdateTime = System.currentTimeMillis()
                val buffer = ByteArray(64 * 1024)

                body.byteStream().use { input ->
                    FileOutputStream(partialFile).use { output ->
                        while (true) {
                            coroutineContext.ensureActive()
                            val bytesRead = input.read(buffer)
                            if (bytesRead == -1) break
                            output.write(buffer, 0, bytesRead)
                            totalRead += bytesRead
                            bytesSinceUpdate += bytesRead

                            val now = System.currentTimeMillis()
                            val elapsed = now - lastUpdateTime
                            if (elapsed >= 200L || (contentLength > 0 && totalRead >= contentLength)) {
                                val progress = ((totalRead * 100) / totalBytes).toInt().coerceIn(0, 100)
                                _updateStatus.value = UpdateStatus.Downloading(
                                    progress,
                                    totalRead,
                                    totalBytes,
                                    if (elapsed > 0) bytesSinceUpdate * 1000f / (elapsed * 1024f * 1024f) else 0f,
                                    apkFileName
                                )
                                lastUpdateTime = now
                                bytesSinceUpdate = 0L
                            }
                        }
                        output.flush()
                    }
                }
                if (totalRead <= 500L * 1024L || (contentLength > 0 && totalRead != contentLength)) {
                    throw IOException("APK download was incomplete.")
                }
            }

            verifyDownloadedApk(partialFile)
            if (!partialFile.renameTo(destinationFile)) {
                partialFile.copyTo(destinationFile, overwrite = true)
                partialFile.delete()
            }
            syncFileToDownloads(destinationFile, apkFileName, "OkKhata_Updates")

            val apkUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                destinationFile
            )
            _updateStatus.value = UpdateStatus.DownloadCompleted(
                apkFile = destinationFile,
                apkUri = apkUri,
                versionName = versionName,
                sizeMb = destinationFile.length() / (1024.0 * 1024.0),
                downloadLocationText = "Download/OkKhata_Updates/$apkFileName"
            )
        } catch (e: CancellationException) {
            partialFile.delete()
            _updateStatus.value = UpdateStatus.Idle
            throw e
        } catch (e: Exception) {
            partialFile.delete()
            _updateStatus.value = UpdateStatus.Error(e.message ?: "APK download failed.")
        }
    }

    private fun verifyDownloadedApk(apkFile: File) {
        val signatureFlag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            @Suppress("DEPRECATION")
            PackageManager.GET_SIGNATURES
        }
        val archiveInfo = context.packageManager.getPackageArchiveInfo(apkFile.absolutePath, signatureFlag)
            ?: throw IOException("Downloaded file is not a valid APK.")
        if (archiveInfo.packageName != context.packageName) {
            throw IOException("This APK is for a different app package.")
        }
        val archiveVersionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            archiveInfo.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            archiveInfo.versionCode.toLong()
        }
        if (archiveVersionCode <= currentVersionCode.toLong()) {
            throw IOException("Downloaded APK is not newer than the installed app.")
        }

        val installedInfo = context.packageManager.getPackageInfo(context.packageName, signatureFlag)
        val installedSigners = signingCertificateDigests(installedInfo)
        val archiveSigners = signingCertificateDigests(archiveInfo)
        if (installedSigners.isEmpty() || archiveSigners.isEmpty() || installedSigners.intersect(archiveSigners).isEmpty()) {
            throw IOException("APK signing key does not match this installation.")
        }
    }

    private fun signingCertificateDigests(packageInfo: android.content.pm.PackageInfo): Set<String> {
        val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            packageInfo.signingInfo?.apkContentsSigners.orEmpty()
        } else {
            @Suppress("DEPRECATION")
            packageInfo.signatures.orEmpty()
        }
        return signatures.map { signature ->
            MessageDigest.getInstance("SHA-256")
                .digest(signature.toByteArray())
                .joinToString("") { byte -> "%02x".format(byte) }
        }.toSet()
    }

    /**
     * Creates a pure App APK backup (NO personal data, NO customer records, strictly the genuine APK).
     * Saves into Download/OkKhata_Backup/ folder so user can install or share it anytime.
     */
    suspend fun createPureAppApkBackup(
        customVersionName: String? = null
    ): Result<AppApkBackupInfo> = withContext(Dispatchers.IO) {
        _isBackingUpApk.value = true
        try {
            val vName = customVersionName ?: currentVersionName
            val safeVersion = vName.replace("[^a-zA-Z0-9._-]".toRegex(), "_")
            val backupFileName = "OkKhata_App_v${safeVersion}_backup.apk"

            val publicDownloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            val backupFolder = File(publicDownloadsDir, "OkKhata_Backup")
            if (!backupFolder.exists()) {
                backupFolder.mkdirs()
            }

            val fallbackFolder = File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.cacheDir, "OkKhata_Backup")
            if (!fallbackFolder.exists()) {
                fallbackFolder.mkdirs()
            }

            val targetFile = if (backupFolder.canWrite() || backupFolder.exists()) {
                File(backupFolder, backupFileName)
            } else {
                File(fallbackFolder, backupFileName)
            }

            val sourceApk = File(context.applicationInfo.sourceDir)
            if (!sourceApk.exists()) {
                throw IllegalStateException("ऐप APK डिवाइस पर नहीं मिली")
            }

            // Copy full genuine APK
            FileInputStream(sourceApk).use { input ->
                FileOutputStream(targetFile).use { output ->
                    input.copyTo(output)
                    output.flush()
                }
            }

            // Sync with MediaStore Downloads so Files app detects it instantly
            syncFileToDownloads(targetFile, backupFileName, "OkKhata_Backup")

            val apkUri = try {
                FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    targetFile
                )
            } catch (_: Exception) {
                Uri.fromFile(targetFile)
            }

            val sizeMb = targetFile.length() / (1024.0 * 1024.0)
            val info = AppApkBackupInfo(
                backupFile = targetFile,
                backupUri = apkUri,
                fileName = backupFileName,
                sizeMb = sizeMb,
                timestamp = System.currentTimeMillis(),
                locationPath = "Download/OkKhata_Backup/${backupFileName}"
            )
            _appApkBackupInfo.value = info
            Result.success(info)
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            _isBackingUpApk.value = false
        }
    }

    /**
     * Registers downloaded APK with Android MediaStore / Downloads collection
     * so it shows up in "Downloads" app / Files app with its full file size.
     */
    private fun syncFileToDownloads(sourceFile: File, fileName: String, subFolder: String = "OkKhata_Updates") {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = context.contentResolver
                // Remove previous entry with exact same name to prevent duplicate 0KB ghost entries
                try {
                    val selection = "${MediaStore.Downloads.DISPLAY_NAME} = ?"
                    val selectionArgs = arrayOf(fileName)
                    resolver.delete(MediaStore.Downloads.EXTERNAL_CONTENT_URI, selection, selectionArgs)
                } catch (_: Exception) {}

                val contentValues = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                    put(MediaStore.Downloads.MIME_TYPE, "application/vnd.android.package-archive")
                    put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/$subFolder")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, contentValues)
                if (uri != null) {
                    resolver.openOutputStream(uri)?.use { os ->
                        FileInputStream(sourceFile).use { `is` ->
                            `is`.copyTo(os)
                        }
                        os.flush()
                    }
                    contentValues.clear()
                    contentValues.put(MediaStore.Downloads.IS_PENDING, 0)
                    resolver.update(uri, contentValues, null, null)
                }
            } else {
                android.media.MediaScannerConnection.scanFile(
                    context,
                    arrayOf(sourceFile.absolutePath),
                    arrayOf("application/vnd.android.package-archive"),
                    null
                )
            }
        } catch (_: Exception) {
            // Non-fatal if media scanner sync is skipped; file is already directly in Download folder
        }
    }

    /**
     * Launches Android Package Installer to install the downloaded APK.
     * Verifies valid file size and handles REQUEST_INSTALL_PACKAGES permission cleanly.
     */
    fun installApk(context: Context, apkFile: File) {
        try {
            if (!apkFile.exists() || apkFile.length() < 1024) {
                Toast.makeText(context, "APK फ़ाइल नहीं मिली या अधूरी (0KB) है, कृपया पुनः डाउनलोड करें", Toast.LENGTH_LONG).show()
                return
            }

            // Check unknown sources installation permission on Android 8.0+
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                if (!context.packageManager.canRequestPackageInstalls()) {
                    val settingsIntent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                        data = Uri.parse("package:${context.packageName}")
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(settingsIntent)
                    Toast.makeText(
                        context,
                        "कृपया इस ऐप के लिए 'Allow from this source' चालू करें और वापस आएं",
                        Toast.LENGTH_LONG
                    ).show()
                    return
                }
            }

            val apkUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )

            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(apkUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

            // Explicitly grant URI permission to all package installer handlers
            val resolveList = context.packageManager.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
            for (resolveInfo in resolveList) {
                val pkgName = resolveInfo.activityInfo.packageName
                context.grantUriPermission(pkgName, apkUri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

            context.startActivity(intent)
        } catch (e: Exception) {
            Toast.makeText(context, "इंस्टॉलेशन शुरू नहीं हो सकी: ${e.localizedMessage ?: "त्रुटि"}", Toast.LENGTH_LONG).show()
            // Fallback: Open Download folder so user can tap the APK in Files app
            openDownloadsFolder(context)
        }
    }

    /**
     * Share APK via Android standard share sheet (WhatsApp, Nearby Share, Drive, etc.)
     */
    fun shareApk(context: Context, apkFile: File) {
        try {
            if (!apkFile.exists() || apkFile.length() < 1024) {
                Toast.makeText(context, "APK फ़ाइल उपलब्ध नहीं है", Toast.LENGTH_SHORT).show()
                return
            }
            val apkUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/vnd.android.package-archive"
                putExtra(Intent.EXTRA_STREAM, apkUri)
                putExtra(Intent.EXTRA_SUBJECT, "OkKhata App APK")
                putExtra(Intent.EXTRA_TEXT, "OkKhata ऐप APK (बिना डेटा केवल APK बैकअप)")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(intent, "OkKhata APK शेयर करें"))
        } catch (e: Exception) {
            Toast.makeText(context, "शेयर नहीं हो सका: ${e.localizedMessage ?: "त्रुटि"}", Toast.LENGTH_SHORT).show()
        }
    }

    /**
     * Opens device's native Download folder so user can see and install the APK
     */
    fun openDownloadsFolder(context: Context) {
        try {
            val intent = Intent(DownloadManager.ACTION_VIEW_DOWNLOADS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {
            try {
                // Fallback to generic Files or Storage intent
                val fileIntent = Intent(Intent.ACTION_GET_CONTENT).apply {
                    type = "*/*"
                    addCategory(Intent.CATEGORY_OPENABLE)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(fileIntent)
            } catch (_: Exception) {}
        }
    }

    /**
     * Download via Android System's DownloadManager with status bar notification
     */
    fun downloadViaSystemManager(context: Context, apkUrl: String, versionName: String) {
        try {
            val request = DownloadManager.Request(Uri.parse(apkUrl))
                .setTitle("OkKhata Update v$versionName")
                .setDescription("Downloading latest OkKhata update APK to Download folder...")
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, "OkKhata_Updates/OkKhata_v${versionName}.apk")
                .setAllowedOverMetered(true)
                .setAllowedOverRoaming(true)

            val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
            dm?.enqueue(request)
        } catch (e: Exception) {
            openApkInBrowser(context, apkUrl)
        }
    }

    fun openApkInBrowser(context: Context, url: String) {
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {}
    }

    fun resetStatus() {
        evaluateCurrentConfig()
    }

    /**
     * Delete all old update files, temporary APKs, download cache and reset to clean state.
     */
    fun clearAllOldUpdateCacheAndReset(onResult: (Boolean, String) -> Unit) {
        try {
            var deletedCount = 0
            // 1. Delete cached APKs in cacheDir
            context.cacheDir.listFiles { f ->
                f.name.endsWith(".apk") || f.name.startsWith("OkKhata_Update")
            }?.forEach {
                if (it.delete()) deletedCount++
            }

            // 2. Delete APKs in external files/downloads
            val updateDir = File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "OkKhata_Updates")
            if (updateDir.exists()) {
                updateDir.listFiles()?.forEach {
                    if (it.delete()) deletedCount++
                }
            }

            // 3. Re-evaluate active configuration
            evaluateCurrentConfig()
            val activeVersion = getTargetVersionName()
            onResult(true, "अपडेट तैयार! $deletedCount पुराना कैशे/APK हटाया गया। नया अपडेट v$activeVersion सक्रिय है।")
        } catch (e: Exception) {
            onResult(false, "एरर: ${e.message}")
        }
    }
}
