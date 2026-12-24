package com.example.notifications

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.util.Log
import androidx.annotation.Keep
import com.example.auth.IsoDateUtil
import com.example.auth.SessionTokenStore
import com.example.supabase.SupabaseClient
import com.example.supabase.SupabaseConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.json.JSONArray
import java.util.Calendar
import java.util.UUID

/**
 * Battery-friendly non-FCM polling fallback using Android's built-in JobScheduler (API 24+, zero APK overhead).
 * Periodically polls Supabase `notifications` for unread alerts on devices without Google Play Services
 * (e.g. Huawei/HarmonyOS) or when FCM is unavailable, delivering localized system notifications.
 */
@Keep
class NotificationPollJobService : JobService() {

    private var serviceScope: CoroutineScope? = null
    private var pollJob: Job? = null

    override fun onStartJob(params: JobParameters?): Boolean {
        val tokenStore = SessionTokenStore(applicationContext)
        val accessToken = tokenStore.accessToken
        val userId = tokenStore.userId
        if (accessToken.isNullOrBlank() || userId.isNullOrBlank() || !SupabaseConfig.isConfigured) {
            return false
        }

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        serviceScope = scope
        pollJob = scope.launch {
            try {
                val client = SupabaseClient(accessTokenProvider = { tokenStore.accessToken })
                pollUnreadNotificationsOnce(
                    context = applicationContext,
                    supabaseClient = client,
                    userId = userId,
                    userRole = tokenStore.loadCachedUser()?.role ?: "client"
                )
            } catch (e: Exception) {
                Log.w("NotifPollJob", "Periodic poll skipped: ${e.message}")
            } finally {
                jobFinished(params, false)
            }
        }
        return true
    }

    override fun onStopJob(params: JobParameters?): Boolean {
        pollJob?.cancel()
        serviceScope?.cancel()
        serviceScope = null
        return true
    }

    companion object {
        const val JOB_ID = 1160
        private const val POLL_INTERVAL_MS = 15L * 60L * 1000L

        fun scheduleIfNeeded(context: Context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return
            val appCtx = context.applicationContext
            val scheduler = appCtx.getSystemService(JobScheduler::class.java) ?: return
            val alreadyScheduled = scheduler.allPendingJobs.any { it.id == JOB_ID }
            if (alreadyScheduled) return

            val component = ComponentName(appCtx, NotificationPollJobService::class.java)
            val info = JobInfo.Builder(JOB_ID, component)
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setPeriodic(POLL_INTERVAL_MS)
                .setPersisted(false)
                .build()
            runCatching { scheduler.schedule(info) }
                .onFailure { Log.w("NotifPollJob", "Schedule failed: ${it.message}") }
        }

        fun cancel(context: Context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return
            val scheduler = context.applicationContext.getSystemService(JobScheduler::class.java) ?: return
            runCatching { scheduler.cancel(JOB_ID) }
        }

        suspend fun pollUnreadNotificationsOnce(
            context: Context,
            supabaseClient: SupabaseClient,
            userId: String,
            userRole: String
        ): List<OfiYaNotification> {
            if (!SupabaseConfig.isConfigured || userId.isBlank()) return emptyList()
            NotificationCenter.createNotificationChannels(context)

            var res = supabaseClient.getResult(
                table = SupabaseConfig.Tables.NOTIFICATIONS,
                queryParams = "user_id=eq.$userId&read=eq.false&select=*&order=created_at.desc&limit=20",
                requireAuth = true
            )
            if (!res.isSuccess && res.statusCode == 400) {
                res = supabaseClient.getResult(
                    table = SupabaseConfig.Tables.NOTIFICATIONS,
                    queryParams = "user_id=eq.$userId&select=*&order=created_at.desc&limit=20",
                    requireAuth = true
                )
            }
            if (!res.isSuccess || res.body.isNullOrBlank()) return emptyList()

            val prefsStore = NotificationPreferencesStore(context)
            val prefs = prefsStore.load()
            val seenIds = prefsStore.getSeenRemoteNotificationIds()
            val newlySeen = mutableListOf<String>()
            val parsed = parseNotificationArray(res.body)
            val nowMs = System.currentTimeMillis()
            val hourOfDay = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)

            parsed.forEach { item ->
                NotificationCenter.addNotification(item)
                if (!item.read && item.id.isNotBlank() && item.id !in seenIds) {
                    newlySeen += item.id
                    val decision = NotificationPolicyEngine.evaluateDelivery(
                        type = item.type,
                        recipientRole = userRole,
                        prefs = prefs,
                        nowMillis = nowMs,
                        hourOfDay = hourOfDay,
                        isTest = false
                    )
                    if (decision is DeliveryDecision.Deliver &&
                        !NotificationCenter.shouldSuppressDuplicate("poll:${item.id}", nowMs)
                    ) {
                        if (NotificationPolicyEngine.categoryForType(item.type) == NotificationCategory.MARKETING) {
                            prefsStore.recordMarketingDelivered(nowMs)
                        }
                        NotificationCenter.showLocalNotification(
                            context = context,
                            title = item.title.ifBlank { "OfiYa" },
                            message = item.body,
                            channelId = NotificationPolicyEngine.channelIdForType(item.type),
                            type = item.type,
                            requestId = item.requestId
                        )
                    }
                }
            }
            if (newlySeen.isNotEmpty()) {
                prefsStore.markRemoteNotificationIdsSeen(newlySeen)
            }
            return parsed
        }

        private fun parseNotificationArray(rawJson: String): List<OfiYaNotification> {
            val arr = runCatching { JSONArray(rawJson) }.getOrNull() ?: return emptyList()
            val out = mutableListOf<OfiYaNotification>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id").takeIf { it != "null" }.orEmpty()
                    .ifBlank { UUID.randomUUID().toString() }
                val body = obj.optString("body").takeIf { it != "null" }.orEmpty()
                    .ifBlank { obj.optString("message").takeIf { it != "null" }.orEmpty() }
                val readFlag = if (obj.has("read") && !obj.isNull("read")) {
                    obj.optBoolean("read", false)
                } else {
                    obj.optBoolean("is_read", false)
                }
                out.add(
                    OfiYaNotification(
                        id = id,
                        userId = obj.optString("user_id").takeIf { it != "null" }.orEmpty(),
                        title = obj.optString("title").takeIf { it != "null" }.orEmpty(),
                        body = body,
                        type = obj.optString("type", "system").takeIf { it != "null" && it.isNotBlank() } ?: "system",
                        requestId = obj.optString("request_id").takeIf { it != "null" }.orEmpty()
                            .ifBlank { obj.optString("job_request_id").takeIf { it != "null" }.orEmpty() },
                        read = readFlag,
                        timestampMillis = IsoDateUtil.parseIsoToMillis(obj.optString("created_at")),
                        category = obj.optString("category").takeIf { it != "null" }.orEmpty(),
                        locale = obj.optString("locale").takeIf { it != "null" }.orEmpty()
                    )
                )
            }
            return out
        }
    }
}
