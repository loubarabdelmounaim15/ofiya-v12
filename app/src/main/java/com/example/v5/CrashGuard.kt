package com.example.v5

import android.content.Context
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject

/**
 * Global uncaught exception guard & pure-JVM safe parsing helpers.
 * Captures fatal exceptions prior to crash so the next launch can show a calm recovery banner
 * without losing cached data or leaking stack traces to users.
 */
object CrashGuard {

    private const val PREFS_NAME = "ofiya_crash_guard"
    private const val KEY_LAST_CRASH_SUMMARY = "last_crash_summary"
    private const val KEY_LAST_CRASH_STACK = "last_crash_stack"
    private const val KEY_LAST_CRASH_TYPE = "last_crash_type"
    private const val KEY_LAST_CRASH_THREAD = "last_crash_thread"
    private const val KEY_LAST_CRASH_TIME_MS = "last_crash_time_ms"
    @Volatile
    private var installed = false

    fun install(context: Context) {
        ErrorReporter.init(context)
        if (installed) return
        synchronized(this) {
            if (installed) return
            installed = true
            val appCtx = context.applicationContext
            val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
            Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
                runCatching {
                    val summary = ErrorReporter.scrubPii(formatCrashSummary(thread.name, throwable))
                    val stack = ErrorReporter.truncateUtf8(
                        ErrorReporter.scrubPii(Log.getStackTraceString(throwable)),
                        ErrorReporter.MAX_STACK_BYTES
                    )
                    val exType = throwable?.javaClass?.simpleName ?: "Exception"
                    appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                        .edit()
                        .putString(KEY_LAST_CRASH_SUMMARY, summary)
                        .putString(KEY_LAST_CRASH_STACK, stack)
                        .putString(KEY_LAST_CRASH_TYPE, exType)
                        .putString(KEY_LAST_CRASH_THREAD, thread.name.take(32))
                        .putLong(KEY_LAST_CRASH_TIME_MS, System.currentTimeMillis())
                        .commit()
                    Log.e("CrashGuard", "Captured fatal exception on thread ${thread.name}", throwable)
                }
                previousHandler?.uncaughtException(thread, throwable)
            }
        }
    }

    fun consumePendingCrashNotice(context: Context, nowMillis: Long = System.currentTimeMillis()): String? {
        ErrorReporter.init(context)
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val summary = prefs.getString(KEY_LAST_CRASH_SUMMARY, null)?.takeIf { it.isNotBlank() } ?: return null
        val stack = prefs.getString(KEY_LAST_CRASH_STACK, null).orEmpty()
        val exType = prefs.getString(KEY_LAST_CRASH_TYPE, "Exception").orEmpty().ifBlank { "Exception" }
        val threadName = prefs.getString(KEY_LAST_CRASH_THREAD, "unknown").orEmpty().ifBlank { "unknown" }
        val timestamp = prefs.getLong(KEY_LAST_CRASH_TIME_MS, 0L)
        prefs.edit()
            .remove(KEY_LAST_CRASH_SUMMARY)
            .remove(KEY_LAST_CRASH_STACK)
            .remove(KEY_LAST_CRASH_TYPE)
            .remove(KEY_LAST_CRASH_THREAD)
            .remove(KEY_LAST_CRASH_TIME_MS)
            .apply()
        val maxAgeMs = 24L * 60L * 60L * 1000L
        return if (timestamp <= 0L || (nowMillis - timestamp) <= maxAgeMs) {
            val ref = ErrorReporter.report(
                kind = "fatal_crash",
                errorCode = "ERR_FATAL_CRASH",
                exceptionType = exType,
                message = summary,
                stackTrace = stack,
                screen = "global",
                contextMap = mapOf("thread" to threadName)
            )
            ref
        } else {
            null
        }
    }

    fun formatCrashSummary(threadName: String, throwable: Throwable?): String {
        val type = throwable?.javaClass?.simpleName ?: "Exception"
        val msg = throwable?.message?.replace("\n", " ")?.trim().orEmpty().take(160)
        return buildString {
            append(type)
            if (threadName.isNotBlank()) append(" [").append(threadName.take(32)).append("]")
            if (msg.isNotBlank()) append(": ").append(msg)
        }
    }

    fun safeParseJsonObject(raw: String?): JSONObject? {
        if (raw.isNullOrBlank()) return null
        val trimmed = raw.trim()
        if (!trimmed.startsWith("{")) return null
        return runCatching { JSONObject(trimmed) }.getOrNull()
    }

    fun safeParseJsonArray(raw: String?): JSONArray {
        if (raw.isNullOrBlank()) return JSONArray()
        val trimmed = raw.trim()
        if (!trimmed.startsWith("[")) return JSONArray()
        return runCatching { JSONArray(trimmed) }.getOrElse { JSONArray() }
    }
}
