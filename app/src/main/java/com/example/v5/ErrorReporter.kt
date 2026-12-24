package com.example.v5

import android.content.Context
import android.os.Build
import android.util.Log
import com.example.BuildConfig
import com.example.supabase.SupabaseClient
import com.example.supabase.SupabaseConfig
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.util.Locale

/**
 * Privacy-safe error reporting queue backed by Supabase `app_error_reports`.
 * - Scrubs tokens, emails, phone numbers, and IBANs before persisting or uploading.
 * - Caps local disk queue at [MAX_QUEUE_SIZE] (50) entries.
 * - Deduplicates identical fingerprints within [DEDUP_WINDOW_MS] (1 hour).
 * - Never throws back into UI or coroutine callers.
 */
object ErrorReporter {

    private const val PREFS_NAME = "ofiya_error_queue"
    private const val KEY_QUEUE = "pending_reports_json"
    private const val KEY_FINGERPRINT_TIMESTAMPS = "fingerprint_last_ts_json"

    const val MAX_QUEUE_SIZE = 50
    const val DEDUP_WINDOW_MS = 60L * 60L * 1000L // 1 hour
    const val MAX_MESSAGE_LEN = 500
    const val MAX_STACK_BYTES = 8 * 1024

    private val JWT_REGEX = Regex("eyJ[A-Za-z0-9_-]{8,}\\.[A-Za-z0-9_-]{8,}\\.[A-Za-z0-9_-]{4,}")
    private val BEARER_REGEX = Regex("(?i)(bearer\\s+)[A-Za-z0-9._~+/=-]{8,}")
    private val SECRET_KV_REGEX = Regex("(?i)(access_token|refresh_token|id_token|client_secret|apikey|api_key|password|authorization)([\"'\\s:=]+)([^&\\s\",}]+)")
    private val SB_KEY_REGEX = Regex("sb_(?:publishable|secret)_[A-Za-z0-9_-]{8,}")
    private val EMAIL_REGEX = Regex("[A-Za-z0-9._%+\\-]+@[A-Za-z0-9.\\-]+\\.[A-Za-z]{2,}")
    private val IBAN_REGEX = Regex("\\b[A-Z]{2}\\d{2}[\\s]?[A-Z0-9]{4}(?:[\\s]?[A-Z0-9]{4}){2,6}(?:[\\s]?[A-Z0-9]{1,4})?\\b", RegexOption.IGNORE_CASE)
    private val PHONE_REGEX = Regex("(?<!\\w)(?:\\+\\d{1,3}[\\s.-]?)?(?:\\d[\\s.-]?){9,12}(?!\\w)")

    private val reporterScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var appContext: Context? = null

    data class PendingErrorReport(
        val kind: String,
        val errorCode: String,
        val exceptionType: String,
        val message: String,
        val stack: String,
        val screen: String,
        val contextJson: String,
        val fingerprint: String,
        val locale: String,
        val device: String,
        val sdk: Int,
        val appVersion: String,
        val versionCode: Int,
        val userId: String?,
        val role: String?,
        val createdAtMs: Long
    )

    fun init(context: Context) {
        appContext = context.applicationContext
    }

    /**
     * Removes credentials, JWTs, API keys, emails, IBANs, and phone numbers from diagnostic text.
     */
    fun scrubPii(raw: String?): String {
        if (raw.isNullOrEmpty()) return ""
        return raw
            .replace(JWT_REGEX, "[redacted_jwt]")
            .replace(SB_KEY_REGEX, "[redacted_key]")
            .replace(BEARER_REGEX) { "${it.groupValues[1]}[redacted_token]" }
            .replace(SECRET_KV_REGEX) { "${it.groupValues[1]}${it.groupValues[2]}[redacted]" }
            .replace(EMAIL_REGEX, "[redacted_email]")
            .replace(IBAN_REGEX) { match ->
                val compact = match.value.replace(" ", "")
                // Avoid scrubbing pure timestamps or short numeric hashes without country letters
                if (compact.length >= 15 && compact.take(2).all { it.isLetter() }) "[redacted_iban]" else match.value
            }
            .replace(PHONE_REGEX) { match ->
                val digits = match.value.count { it.isDigit() }
                if (digits in 9..13) "[redacted_phone]" else match.value
            }
    }

    fun truncateUtf8(text: String, maxBytes: Int): String {
        if (maxBytes <= 0 || text.isEmpty()) return ""
        val bytes = text.toByteArray(Charsets.UTF_8)
        if (bytes.size <= maxBytes) return text
        var end = maxBytes
        while (end > 0 && (bytes[end].toInt() and 0xC0) == 0x80) {
            end--
        }
        return String(bytes, 0, end, Charsets.UTF_8)
    }

    fun computeFingerprint(
        kind: String,
        errorCode: String,
        exceptionType: String,
        screen: String
    ): String {
        val canonical = listOf(
            kind.trim().lowercase(Locale.ROOT),
            errorCode.trim().lowercase(Locale.ROOT),
            exceptionType.trim().lowercase(Locale.ROOT),
            screen.trim().lowercase(Locale.ROOT)
        ).joinToString("|")
        val digest = MessageDigest.getInstance("SHA-256").digest(canonical.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }.take(24)
    }

    fun shortReference(fingerprint: String?): String {
        val clean = fingerprint?.filter { it.isLetterOrDigit() }?.uppercase(Locale.ROOT).orEmpty()
        return if (clean.length >= 6) clean.take(6) else "GENERR"
    }

    fun shouldEnqueue(
        fingerprint: String,
        lastSentByFingerprint: Map<String, Long>,
        nowMillis: Long,
        dedupWindowMs: Long = DEDUP_WINDOW_MS
    ): Boolean {
        val last = lastSentByFingerprint[fingerprint] ?: return true
        return (nowMillis - last) >= dedupWindowMs
    }

    fun <T> capQueue(items: List<T>, maxSize: Int = MAX_QUEUE_SIZE): List<T> {
        if (maxSize <= 0) return emptyList()
        return if (items.size <= maxSize) items else items.takeLast(maxSize)
    }

    fun createCoroutineExceptionHandler(
        screen: String = "global",
        onUnhandled: ((errorRef: String) -> Unit)? = null
    ): CoroutineExceptionHandler = CoroutineExceptionHandler { _, throwable ->
        val ref = report(
            kind = "coroutine_crash",
            errorCode = "ERR_COROUTINE_UNCAUGHT",
            exceptionType = throwable.javaClass.simpleName.ifBlank { "Throwable" },
            message = throwable.message ?: "Uncaught coroutine exception",
            stackTrace = Log.getStackTraceString(throwable),
            screen = screen
        )
        onUnhandled?.invoke(ref)
    }

    fun report(
        kind: String,
        errorCode: String,
        exceptionType: String = "",
        message: String = "",
        stackTrace: String = "",
        screen: String = "app",
        contextMap: Map<String, String> = emptyMap(),
        userId: String? = null,
        role: String? = null
    ): String {
        val fp = computeFingerprint(kind, errorCode, exceptionType, screen)
        val ref = shortReference(fp)
        val ctx = appContext ?: return ref
        runCatching {
            val now = System.currentTimeMillis()
            val prefs = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val tsMap = loadFingerprintTimestamps(prefs.getString(KEY_FINGERPRINT_TIMESTAMPS, null))
            if (!shouldEnqueue(fp, tsMap, now)) {
                return ref
            }
            tsMap[fp] = now
            // Prune stale timestamp entries older than 7 days
            val cutoff = now - 7L * 24L * 60L * 60L * 1000L
            tsMap.entries.removeAll { it.value < cutoff }

            val scrubbedMsg = scrubPii(message).replace("\n", " ").trim().take(MAX_MESSAGE_LEN)
            val scrubbedStack = truncateUtf8(scrubPii(stackTrace), MAX_STACK_BYTES)
            val scrubbedContextObj = JSONObject().apply {
                contextMap.forEach { (k, v) ->
                    put(k.take(40), scrubPii(v).take(200))
                }
            }

            val report = PendingErrorReport(
                kind = kind.take(40),
                errorCode = errorCode.take(64),
                exceptionType = exceptionType.take(80),
                message = scrubbedMsg,
                stack = scrubbedStack,
                screen = screen.take(64),
                contextJson = scrubbedContextObj.toString(),
                fingerprint = fp,
                locale = Locale.getDefault().toLanguageTag().take(16),
                device = "${Build.MANUFACTURER} ${Build.MODEL}".trim().take(80),
                sdk = Build.VERSION.SDK_INT,
                appVersion = BuildConfig.VERSION_NAME,
                versionCode = BuildConfig.VERSION_CODE,
                userId = userId?.takeIf { it.isNotBlank() },
                role = role?.takeIf { it.isNotBlank() },
                createdAtMs = now
            )

            synchronized(this) {
                val existing = loadQueue(prefs.getString(KEY_QUEUE, null)).toMutableList()
                existing.add(report)
                val capped = capQueue(existing, MAX_QUEUE_SIZE)
                prefs.edit()
                    .putString(KEY_QUEUE, serializeQueue(capped))
                    .putString(KEY_FINGERPRINT_TIMESTAMPS, serializeTimestamps(tsMap))
                    .apply()
            }
        }
        return ref
    }

    fun reportAsync(
        kind: String,
        errorCode: String,
        exceptionType: String = "",
        message: String = "",
        stackTrace: String = "",
        screen: String = "app",
        contextMap: Map<String, String> = emptyMap(),
        userId: String? = null,
        role: String? = null
    ): String {
        val ref = shortReference(computeFingerprint(kind, errorCode, exceptionType, screen))
        reporterScope.launch {
            report(kind, errorCode, exceptionType, message, stackTrace, screen, contextMap, userId, role)
        }
        return ref
    }

    suspend fun uploadPendingErrors(
        supabaseClient: SupabaseClient,
        userId: String? = null,
        role: String? = null
    ): Int {
        val ctx = appContext ?: return 0
        val prefs = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val pending = synchronized(this) {
            loadQueue(prefs.getString(KEY_QUEUE, null))
        }
        if (pending.isEmpty()) return 0

        val remaining = mutableListOf<PendingErrorReport>()
        var uploaded = 0
        for (item in pending) {
            val payload = buildSupabasePayload(item, userId, role).toString()
            val res = runCatching {
                supabaseClient.postResult(
                    table = SupabaseConfig.Tables.APP_ERROR_REPORTS,
                    jsonPayload = payload,
                    requireAuth = false
                )
            }.getOrNull()
            if (res != null && res.isSuccess) {
                uploaded++
            } else {
                // Keep unsent entries for retry (unless permanently rejected as malformed 400/422)
                val status = res?.statusCode ?: 0
                if (status == 400 || status == 422) {
                    Log.w("ErrorReporter", "Dropping rejected error report ${item.errorCode}: HTTP $status")
                } else {
                    remaining.add(item)
                }
            }
        }
        synchronized(this) {
            val capped = capQueue(remaining, MAX_QUEUE_SIZE)
            prefs.edit().putString(KEY_QUEUE, serializeQueue(capped)).apply()
        }
        return uploaded
    }

    fun buildSupabasePayload(
        item: PendingErrorReport,
        overrideUserId: String? = null,
        overrideRole: String? = null
    ): JSONObject = JSONObject().apply {
        val uid = item.userId ?: overrideUserId?.takeIf { it.isNotBlank() }
        if (!uid.isNullOrBlank()) put("user_id", uid)
        val r = item.role ?: overrideRole?.takeIf { it.isNotBlank() }
        if (!r.isNullOrBlank()) put("role", r)
        put("app_version", item.appVersion)
        put("version_code", item.versionCode)
        put("device", item.device)
        put("sdk", item.sdk)
        put("locale", item.locale)
        put("screen", item.screen)
        put("kind", item.kind)
        put("error_code", item.errorCode)
        put("exception_type", item.exceptionType)
        put("message", scrubPii(item.message).take(MAX_MESSAGE_LEN))
        put("stack", truncateUtf8(scrubPii(item.stack), MAX_STACK_BYTES))
        put("context", runCatching { JSONObject(item.contextJson) }.getOrElse { JSONObject() })
        put("status", "new")
        put("fingerprint", item.fingerprint)
    }

    private fun serializeQueue(items: List<PendingErrorReport>): String {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("kind", item.kind)
                    put("error_code", item.errorCode)
                    put("exception_type", item.exceptionType)
                    put("message", item.message)
                    put("stack", item.stack)
                    put("screen", item.screen)
                    put("context_json", item.contextJson)
                    put("fingerprint", item.fingerprint)
                    put("locale", item.locale)
                    put("device", item.device)
                    put("sdk", item.sdk)
                    put("app_version", item.appVersion)
                    put("version_code", item.versionCode)
                    put("user_id", item.userId ?: JSONObject.NULL)
                    put("role", item.role ?: JSONObject.NULL)
                    put("created_at_ms", item.createdAtMs)
                }
            )
        }
        return arr.toString()
    }

    private fun loadQueue(raw: String?): List<PendingErrorReport> {
        val arr = CrashGuard.safeParseJsonArray(raw)
        val out = mutableListOf<PendingErrorReport>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            out.add(
                PendingErrorReport(
                    kind = obj.optString("kind", "error"),
                    errorCode = obj.optString("error_code", "ERR_UNKNOWN"),
                    exceptionType = obj.optString("exception_type", ""),
                    message = obj.optString("message", ""),
                    stack = obj.optString("stack", ""),
                    screen = obj.optString("screen", "app"),
                    contextJson = obj.optString("context_json", "{}"),
                    fingerprint = obj.optString("fingerprint", ""),
                    locale = obj.optString("locale", "es-ES"),
                    device = obj.optString("device", ""),
                    sdk = obj.optInt("sdk", 0),
                    appVersion = obj.optString("app_version", BuildConfig.VERSION_NAME),
                    versionCode = obj.optInt("version_code", BuildConfig.VERSION_CODE),
                    userId = obj.optString("user_id").takeIf { it.isNotBlank() && it != "null" },
                    role = obj.optString("role").takeIf { it.isNotBlank() && it != "null" },
                    createdAtMs = obj.optLong("created_at_ms", 0L)
                )
            )
        }
        return out
    }

    private fun serializeTimestamps(map: Map<String, Long>): String {
        val obj = JSONObject()
        map.forEach { (k, v) -> obj.put(k, v) }
        return obj.toString()
    }

    private fun loadFingerprintTimestamps(raw: String?): MutableMap<String, Long> {
        val obj = CrashGuard.safeParseJsonObject(raw) ?: return mutableMapOf()
        val out = mutableMapOf<String, Long>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            out[k] = obj.optLong(k, 0L)
        }
        return out
    }
}
