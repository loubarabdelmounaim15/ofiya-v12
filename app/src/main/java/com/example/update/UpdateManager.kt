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
import okhttp3.Call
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
    OFFLINE,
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

    private val snoozePrefs by lazy {
        context.applicationContext.getSharedPreferences(PREFS_UPDATE, Context.MODE_PRIVATE)
    }

    @Volatile
    private var activeCall: Call? = null
    @Volatile
    private var downloadCancelledByUser = false

    fun snoozeOptionalUpdate(versionCode: Int, nowMillis: Long = System.currentTimeMillis()) {
        snoozePrefs.edit()
            .putInt(KEY_SNOOZED_VERSION_CODE, versionCode)
            .putLong(KEY_SNOOZED_UNTIL_MS, nowMillis + SNOOZE_DURATION_MS)
            .apply()
    }

    fun isSnoozed(versionCode: Int, nowMillis: Long = System.currentTimeMillis()): Boolean {
        val snoozedCode = snoozePrefs.getInt(KEY_SNOOZED_VERSION_CODE, 0)
        val snoozedUntil = snoozePrefs.getLong(KEY_SNOOZED_UNTIL_MS, 0L)
        return isVersionSnoozed(snoozedCode, snoozedUntil, versionCode, nowMillis)
    }

    fun clearSnooze() {
        snoozePrefs.edit()
            .remove(KEY_SNOOZED_VERSION_CODE)
            .remove(KEY_SNOOZED_UNTIL_MS)
            .apply()
    }

    fun cancelDownload() {
        downloadCancelledByUser = true
        runCatching { activeCall?.cancel() }
        activeCall = null
        _downloadState.value = ApkUpdateState.Idle
    }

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
        if (!isHttpsUrl(cleanUrl)) {
            _downloadState.value = ApkUpdateState.Error(cleanUrl)
            return@withContext
        }

        downloadCancelledByUser = false
        _downloadState.value = ApkUpdateState.Downloading(0)
        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        val tempFile = File(updatesDir, "ofiya-update.apk.part")
        val finalFile = File(updatesDir, "ofiya-update.apk")
        try {
            if (tempFile.exists()) tempFile.delete()

            val request = Request.Builder().url(cleanUrl).get().build()
            val call = httpClient.newCall(request)
            activeCall = call
            call.execute().use { response ->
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
                            if (downloadCancelledByUser) {
                                tempFile.delete()
                                _downloadState.value = ApkUpdateState.Idle
                                return@withContext
                            }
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

            if (downloadCancelledByUser) {
                runCatching { if (tempFile.exists()) tempFile.delete() }
                _downloadState.value = ApkUpdateState.Idle
                return@withContext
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
            if (downloadCancelledByUser) {
                _downloadState.value = ApkUpdateState.Idle
            } else {
                Log.e("UpdateManager", "APK download failed: ${e.message}", e)
                _downloadState.value = ApkUpdateState.Error(cleanUrl)
            }
        } finally {
            activeCall = null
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
        private const val PREFS_UPDATE = "ofiya_update_prefs"
        private const val KEY_SNOOZED_VERSION_CODE = "snoozed_version_code"
        private const val KEY_SNOOZED_UNTIL_MS = "snoozed_until_ms"
        const val SNOOZE_DURATION_MS = 24L * 60L * 60L * 1000L

        fun isHttpsUrl(rawUrl: String?): Boolean {
            val clean = rawUrl?.trim().orEmpty()
            return clean.startsWith("https://", ignoreCase = true) && clean.length > "https://".length
        }

        fun isVersionSnoozed(
            snoozedVersionCode: Int,
            snoozedUntilMs: Long,
            candidateVersionCode: Int,
            nowMillis: Long
        ): Boolean {
            if (snoozedVersionCode <= 0 || snoozedUntilMs <= 0L) return false
            return candidateVersionCode == snoozedVersionCode && nowMillis < snoozedUntilMs
        }

        fun shouldShowUpdateDialog(
            candidate: AppVersionInfo?,
            isSnoozed: Boolean,
            manualCheck: Boolean
        ): Boolean {
            if (candidate == null) return false
            if (candidate.isMandatory || manualCheck) return true
            return !isSnoozed
        }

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
            apkSha256: String = "",
            apkSizeBytes: Long = 0L
        ): AppVersionInfo? {
            if (remoteVersionCode <= currentVersionCode) return null
            if (!isHttpsUrl(downloadUrl)) return null
            return AppVersionInfo(
                versionCode = remoteVersionCode,
                versionName = remoteVersionName.ifBlank { "$remoteVersionCode.0" },
                downloadUrl = downloadUrl.trim(),
                releaseNotesEs = releaseNotesEs,
                releaseNotesCa = releaseNotesCa,
                releaseNotesEn = releaseNotesEn,
                isMandatory = isMandatory,
                releaseNotesFr = releaseNotesFr,
                apkSha256 = normalizeSha256(apkSha256),
                apkSizeBytes = apkSizeBytes.coerceAtLeast(0L)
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
            // Fail closed if an expected SHA-256 hash is malformed (must be 64 hex chars)
            if (cleanExpected.length != 64 || !cleanExpected.all { it in '0'..'9' || it in 'a'..'f' }) {
                return false
            }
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

        /**
         * Prefers Supabase `app_versions` as primary source whenever it matches or beats Remote Config.
         */
        fun pickBestUpdateCandidate(
            currentVersionCode: Int,
            remoteConfigCandidate: AppVersionInfo?,
            supabaseCandidate: AppVersionInfo?,
            appUpdatesCandidate: AppVersionInfo?
        ): AppVersionInfo? {
            val validCandidates = listOfNotNull(
                supabaseCandidate,
                remoteConfigCandidate,
                appUpdatesCandidate
            ).filter { it.versionCode > currentVersionCode && isHttpsUrl(it.downloadUrl) }
            if (validCandidates.isEmpty()) return null
            // Supabase comes first, so compareBy with isSupabase tie-breaker keeps it primary on equal versionCode
            return validCandidates.maxWithOrNull(
                compareBy<AppVersionInfo>(
                    { it.versionCode },
                    { it.isMandatory },
                    { it == supabaseCandidate },
                    { it.apkSha256.isNotBlank() },
                    { it.releaseNotesEs.isNotBlank() || it.releaseNotesEn.isNotBlank() || it.releaseNotesFr.isNotBlank() }
                )
            )
        }
    }
}

typealias ApkUpdateManager = UpdateManager
