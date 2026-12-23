package com.example.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.core.content.FileProvider
import com.example.BuildConfig
import com.example.model.AppVersionInfo
import com.example.notifications.NotificationCenter
import com.google.android.gms.tasks.Task
import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import com.google.firebase.remoteconfig.remoteConfigSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

sealed class ApkUpdateState {
    object Idle : ApkUpdateState()
    data class Downloading(val progressPercent: Int) : ApkUpdateState()
    data class NeedsInstallPermission(val apkFile: File) : ApkUpdateState()
    data class ReadyToInstall(val apkFile: File) : ApkUpdateState()
    data class Error(val fallbackUrl: String, val isIntegrityError: Boolean = false) : ApkUpdateState()
}

enum class ManualUpdateCheckStatus {
    IDLE,
    CHECKING,
    UP_TO_DATE,
    UPDATE_FOUND,
    ERROR
}

object RemoteConfigUpdateKeys {
    const val LATEST_VERSION_CODE = "ofiya_latest_version_code"
    const val LATEST_VERSION_NAME = "ofiya_latest_version_name"
    const val APK_DOWNLOAD_URL = "ofiya_apk_download_url"
    const val IS_MANDATORY = "ofiya_is_mandatory"
    const val RELEASE_NOTES_ES = "ofiya_release_notes_es"
    const val RELEASE_NOTES_CA = "ofiya_release_notes_ca"
    const val RELEASE_NOTES_EN = "ofiya_release_notes_en"
    const val RELEASE_NOTES_FR = "ofiya_release_notes_fr"
    const val APK_SHA256 = "ofiya_apk_sha256"

    // Reference V5.1.0 Remote Config alias keys
    const val ALIAS_LATEST_VERSION_CODE = "latest_version_code"
    const val ALIAS_LATEST_VERSION_NAME = "latest_version_name"
    const val ALIAS_APK_URL = "apk_url"
    const val ALIAS_FORCE_UPDATE = "force_update"
    const val ALIAS_RELEASE_NOTES = "release_notes"
    const val ALIAS_RELEASE_NOTES_FR = "release_notes_fr"
    const val ALIAS_APK_SHA256 = "apk_sha256"
}

class UpdateManager(
    private val context: Context,
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()
) {
    private val _downloadState = MutableStateFlow<ApkUpdateState>(ApkUpdateState.Idle)
    val downloadState: StateFlow<ApkUpdateState> = _downloadState.asStateFlow()

    suspend fun fetchRemoteConfigCandidate(
        currentVersionCode: Int,
        forceRefresh: Boolean
    ): AppVersionInfo? = withContext(Dispatchers.IO) {
        try {
            val app = NotificationCenter.ensureFirebaseApp(context) ?: return@withContext null
            val opts = app.options
            if (!NotificationCenter.hasValidFirebaseOptions(opts)) {
                return@withContext null
            }

            val rc = FirebaseRemoteConfig.getInstance(app)
            val minInterval = if (forceRefresh || BuildConfig.DEBUG) 0L else 3600L
            val settings = remoteConfigSettings {
                minimumFetchIntervalInSeconds = minInterval
            }
            rc.setConfigSettingsAsync(settings).awaitComplete()
            rc.setDefaultsAsync(
                mapOf(
                    RemoteConfigUpdateKeys.LATEST_VERSION_CODE to BuildConfig.VERSION_CODE.toLong(),
                    RemoteConfigUpdateKeys.LATEST_VERSION_NAME to BuildConfig.VERSION_NAME,
                    RemoteConfigUpdateKeys.APK_DOWNLOAD_URL to "",
                    RemoteConfigUpdateKeys.IS_MANDATORY to false,
                    RemoteConfigUpdateKeys.RELEASE_NOTES_ES to "",
                    RemoteConfigUpdateKeys.RELEASE_NOTES_CA to "",
                    RemoteConfigUpdateKeys.RELEASE_NOTES_EN to "",
                    RemoteConfigUpdateKeys.RELEASE_NOTES_FR to "",
                    RemoteConfigUpdateKeys.APK_SHA256 to "",
                    RemoteConfigUpdateKeys.ALIAS_LATEST_VERSION_CODE to BuildConfig.VERSION_CODE.toLong(),
                    RemoteConfigUpdateKeys.ALIAS_LATEST_VERSION_NAME to BuildConfig.VERSION_NAME,
                    RemoteConfigUpdateKeys.ALIAS_APK_URL to "",
                    RemoteConfigUpdateKeys.ALIAS_FORCE_UPDATE to false,
                    RemoteConfigUpdateKeys.ALIAS_RELEASE_NOTES to "",
                    RemoteConfigUpdateKeys.ALIAS_RELEASE_NOTES_FR to "",
                    RemoteConfigUpdateKeys.ALIAS_APK_SHA256 to ""
                )
            ).awaitComplete()

            val fetchOk = rc.fetchAndActivate().awaitSuccess()
            if (!fetchOk) {
                Log.w("UpdateManager", "Remote Config fetch/activate did not update values; using cached/fallback.")
            }

            val primaryCode = rc.getLong(RemoteConfigUpdateKeys.LATEST_VERSION_CODE).toInt()
            val aliasCode = rc.getLong(RemoteConfigUpdateKeys.ALIAS_LATEST_VERSION_CODE).toInt()
            val remoteCode = maxOf(primaryCode, aliasCode)

            val remoteName = rc.getString(RemoteConfigUpdateKeys.LATEST_VERSION_NAME).trim()
                .ifBlank { rc.getString(RemoteConfigUpdateKeys.ALIAS_LATEST_VERSION_NAME).trim() }
            val downloadUrl = rc.getString(RemoteConfigUpdateKeys.APK_DOWNLOAD_URL).trim()
                .ifBlank { rc.getString(RemoteConfigUpdateKeys.ALIAS_APK_URL).trim() }
            val isMandatory = rc.getBoolean(RemoteConfigUpdateKeys.IS_MANDATORY) ||
                rc.getBoolean(RemoteConfigUpdateKeys.ALIAS_FORCE_UPDATE)
            val aliasNotes = rc.getString(RemoteConfigUpdateKeys.ALIAS_RELEASE_NOTES).trim()
            val notesEs = rc.getString(RemoteConfigUpdateKeys.RELEASE_NOTES_ES).trim().ifBlank { aliasNotes }
            val notesCa = rc.getString(RemoteConfigUpdateKeys.RELEASE_NOTES_CA).trim().ifBlank { aliasNotes }
            val notesEn = rc.getString(RemoteConfigUpdateKeys.RELEASE_NOTES_EN).trim().ifBlank { aliasNotes }
            val notesFr = rc.getString(RemoteConfigUpdateKeys.RELEASE_NOTES_FR).trim()
                .ifBlank { rc.getString(RemoteConfigUpdateKeys.ALIAS_RELEASE_NOTES_FR).trim() }
                .ifBlank { aliasNotes }
            val apkSha256 = rc.getString(RemoteConfigUpdateKeys.APK_SHA256).trim()
                .ifBlank { rc.getString(RemoteConfigUpdateKeys.ALIAS_APK_SHA256).trim() }

            buildUpdateCandidate(
                currentVersionCode = currentVersionCode,
                remoteVersionCode = remoteCode,
                remoteVersionName = remoteName,
                downloadUrl = downloadUrl,
                releaseNotesEs = notesEs,
                releaseNotesCa = notesCa,
                releaseNotesEn = notesEn,
                isMandatory = isMandatory,
                releaseNotesFr = notesFr,
                apkSha256 = apkSha256
            )
        } catch (e: Exception) {
            Log.w("UpdateManager", "Remote Config fetch skipped/failed: ${e.message}")
            null
        }
    }

    private suspend fun <T> Task<T>.awaitComplete() {
        suspendCancellableCoroutine<Unit> { cont ->
            addOnCompleteListener {
                if (cont.isActive) cont.resume(Unit)
            }
        }
    }

    private suspend fun Task<Boolean>.awaitSuccess(): Boolean = suspendCancellableCoroutine { cont ->
        addOnCompleteListener { task ->
            if (!cont.isActive) return@addOnCompleteListener
            if (task.isSuccessful) {
                cont.resume(task.result == true)
            } else {
                Log.w("UpdateManager", "Remote Config task failed: ${task.exception?.message}")
                cont.resume(false)
            }
        }
    }

    suspend fun downloadAndInstallApk(
        downloadUrl: String,
        expectedSha256: String = ""
    ) = withContext(Dispatchers.IO) {
        val cleanUrl = downloadUrl.trim()
        if (cleanUrl.isBlank() || (!cleanUrl.startsWith("https://") && !cleanUrl.startsWith("http://"))) {
            _downloadState.value = ApkUpdateState.Error(cleanUrl)
            return@withContext
        }

        _downloadState.value = ApkUpdateState.Downloading(0)
        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        val tempFile = File(updatesDir, "ofiya-update.apk.part")
        val finalFile = File(updatesDir, "ofiya-update.apk")
        try {
            if (tempFile.exists()) tempFile.delete()

            val request = Request.Builder().url(cleanUrl).get().build()
            httpClient.newCall(request).execute().use { response ->
                val contentType = response.header("Content-Type").orEmpty()
                if (!response.isSuccessful || contentType.contains("text/html", ignoreCase = true)) {
                    _downloadState.value = ApkUpdateState.Error(cleanUrl)
                    return@withContext
                }
                val body = response.body ?: run {
                    _downloadState.value = ApkUpdateState.Error(cleanUrl)
                    return@withContext
                }

                val totalBytes = body.contentLength()
                var downloaded = 0L
                val buffer = ByteArray(16 * 1024)

                body.byteStream().use { input ->
                    FileOutputStream(tempFile).use { output ->
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            if (totalBytes > 0L) {
                                val pct = ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 99)
                                _downloadState.value = ApkUpdateState.Downloading(pct)
                            }
                        }
                        output.flush()
                    }
                }

                if (totalBytes > 0L && downloaded != totalBytes) {
                    tempFile.delete()
                    _downloadState.value = ApkUpdateState.Error(cleanUrl)
                    return@withContext
                }
            }

            if (!tempFile.exists() || !verifyApkIntegrity(tempFile, expectedSha256)) {
                Log.e("UpdateManager", "Downloaded file failed APK ZIP/PK or SHA-256 integrity verification.")
                tempFile.delete()
                _downloadState.value = ApkUpdateState.Error(cleanUrl, isIntegrityError = true)
                return@withContext
            }

            if (finalFile.exists()) finalFile.delete()
            if (!tempFile.renameTo(finalFile)) {
                tempFile.copyTo(finalFile, overwrite = true)
                tempFile.delete()
            }

            _downloadState.value = ApkUpdateState.Downloading(100)
            withContext(Dispatchers.Main) {
                launchInstallerForFile(finalFile, cleanUrl)
            }
        } catch (e: Exception) {
            runCatching { if (tempFile.exists()) tempFile.delete() }
            Log.e("UpdateManager", "APK download failed: ${e.message}", e)
            _downloadState.value = ApkUpdateState.Error(cleanUrl)
        }
    }

    fun launchInstallerForFile(apkFile: File, fallbackUrl: String) {
        if (!apkFile.exists()) {
            _downloadState.value = ApkUpdateState.Error(fallbackUrl)
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            _downloadState.value = ApkUpdateState.NeedsInstallPermission(apkFile)
            return
        }

        _downloadState.value = ApkUpdateState.ReadyToInstall(apkFile)
        try {
            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(installIntent)
        } catch (e: Exception) {
            Log.e("UpdateManager", "Unable to launch package installer: ${e.message}", e)
            _downloadState.value = ApkUpdateState.Error(fallbackUrl)
        }
    }

    fun openInstallUnknownAppsSettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching {
                val intent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}")
                ).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            }
        }
    }

    fun resetDownloadState() {
        _downloadState.value = ApkUpdateState.Idle
    }

    companion object {
        fun buildUpdateCandidate(
            currentVersionCode: Int,
            remoteVersionCode: Int,
            remoteVersionName: String,
            downloadUrl: String,
            releaseNotesEs: String,
            releaseNotesCa: String,
            releaseNotesEn: String,
            isMandatory: Boolean,
            releaseNotesFr: String = "",
            apkSha256: String = ""
        ): AppVersionInfo? {
            if (remoteVersionCode <= currentVersionCode) return null
            if (downloadUrl.isBlank()) return null
            return AppVersionInfo(
                versionCode = remoteVersionCode,
                versionName = remoteVersionName.ifBlank { "$remoteVersionCode.0" },
                downloadUrl = downloadUrl.trim(),
                releaseNotesEs = releaseNotesEs,
                releaseNotesCa = releaseNotesCa,
                releaseNotesEn = releaseNotesEn,
                isMandatory = isMandatory,
                releaseNotesFr = releaseNotesFr,
                apkSha256 = normalizeSha256(apkSha256)
            )
        }

        fun normalizeSha256(raw: String): String =
            raw.trim().replace(":", "").replace(" ", "").lowercase()

        fun computeFileSha256Hex(file: File): String? {
            if (!file.exists()) return null
            return runCatching {
                val digest = MessageDigest.getInstance("SHA-256")
                val buffer = ByteArray(16 * 1024)
                file.inputStream().use { input ->
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        digest.update(buffer, 0, read)
                    }
                }
                digest.digest().joinToString("") { "%02x".format(it) }
            }.getOrNull()
        }

        fun verifyApkMagicBytes(file: File): Boolean {
            if (!file.exists() || file.length() < 1024L) return false
            return runCatching {
                file.inputStream().use { input ->
                    val header = ByteArray(4)
                    val read = input.read(header)
                    read == 4 &&
                        header[0] == 0x50.toByte() && // 'P'
                        header[1] == 0x4B.toByte() && // 'K'
                        header[2] == 0x03.toByte() &&
                        header[3] == 0x04.toByte()
                }
            }.getOrDefault(false)
        }

        fun verifyApkIntegrity(file: File, expectedSha256: String = ""): Boolean {
            if (!verifyApkMagicBytes(file)) return false
            val cleanExpected = normalizeSha256(expectedSha256)
            if (cleanExpected.isBlank()) return true
            val actual = computeFileSha256Hex(file) ?: return false
            return actual.equals(cleanExpected, ignoreCase = true)
        }

        fun pickBestUpdateCandidate(
            currentVersionCode: Int,
            remoteConfigCandidate: AppVersionInfo?,
            supabaseCandidate: AppVersionInfo?
        ): AppVersionInfo? = pickBestUpdateCandidate(
            currentVersionCode = currentVersionCode,
            remoteConfigCandidate = remoteConfigCandidate,
            supabaseCandidate = supabaseCandidate,
            appUpdatesCandidate = null
        )

        fun pickBestUpdateCandidate(
            currentVersionCode: Int,
            remoteConfigCandidate: AppVersionInfo?,
            supabaseCandidate: AppVersionInfo?,
            appUpdatesCandidate: AppVersionInfo?
        ): AppVersionInfo? {
            val validCandidates = listOfNotNull(
                remoteConfigCandidate,
                supabaseCandidate,
                appUpdatesCandidate
            ).filter { it.versionCode > currentVersionCode && it.downloadUrl.isNotBlank() }
            if (validCandidates.isEmpty()) return null
            return validCandidates.maxWithOrNull(
                compareBy<AppVersionInfo>(
                    { it.versionCode },
                    { it.isMandatory },
                    { it.apkSha256.isNotBlank() },
                    { it.releaseNotesEs.isNotBlank() || it.releaseNotesEn.isNotBlank() || it.releaseNotesFr.isNotBlank() }
                )
            )
        }
    }
}

typealias ApkUpdateManager = UpdateManager
