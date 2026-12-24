package com.example.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.annotation.Keep
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.BuildConfig
import com.example.MainActivity
import com.example.R
import com.example.auth.IsoDateUtil
import com.example.auth.SessionTokenStore
import com.example.supabase.SupabaseClient
import com.example.supabase.SupabaseConfig
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.installations.FirebaseInstallationsException
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.util.Calendar
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean

enum class FcmTokenState {
    IDLE,
    FETCHING,
    READY,
    PERMISSION_DENIED,
    PLAY_SERVICES_MISSING,
    CONFIG_ERROR,
    NETWORK_ERROR,
    UNAVAILABLE
}

data class FcmDiagnostics(
    val state: FcmTokenState = FcmTokenState.IDLE,
    val retryCount: Int = 0,
    val lastErrorCode: String? = null,
    val lastUpdatedMillis: Long = 0L,
    val backendSyncState: String = "idle", // "idle", "guest_pending", "syncing", "synced", "failed"
    val lastSyncedAtMillis: Long = 0L,
    val backendSyncDetail: String = ""
)

@Keep
data class OfiYaNotification(
    val id: String = UUID.randomUUID().toString(),
    val userId: String = "",
    val title: String = "",
    val body: String = "",
    val type: String = "system",
    val requestId: String = "",
    val read: Boolean = false,
    val timestampMillis: Long = System.currentTimeMillis(),
    val category: String = "",
    val locale: String = ""
)

data class PushDeepLink(
    val type: String,
    val requestId: String = "",
    val craftsmanId: String = "",
    val senderName: String = "",
    val senderPhone: String = "",
    val searchQuery: String = "",
    val deepLink: String = ""
)

object NotificationCenter {
    const val CHANNEL_REQUESTS = "ofiya_channel_requests"
    const val CHANNEL_MESSAGES = "ofiya_channel_messages"
    const val CHANNEL_SUBSCRIPTIONS = "ofiya_channel_subscriptions"
    const val CHANNEL_SUPPORT = "ofiya_channel_support"
    const val CHANNEL_ALERTS = "ofiya_channel_alerts"
    const val CHANNEL_MARKETING = "ofiya_channel_marketing"

    const val EXTRA_PUSH_TYPE = "ofiya_push_type"
    const val EXTRA_REQUEST_ID = "ofiya_request_id"
    const val EXTRA_CRAFTSMAN_ID = "ofiya_craftsman_id"
    const val EXTRA_SENDER_NAME = "ofiya_sender_name"
    const val EXTRA_SENDER_PHONE = "ofiya_sender_phone"
    const val EXTRA_SEARCH_QUERY = "ofiya_search_query"
    const val EXTRA_DEEP_LINK = "ofiya_deep_link"

    private const val MAX_AUTO_RETRIES = 3

    private val _notifications = MutableStateFlow<List<OfiYaNotification>>(emptyList())
    val notifications: StateFlow<List<OfiYaNotification>> = _notifications.asStateFlow()

    private val _fcmToken = MutableStateFlow("")
    val fcmToken: StateFlow<String> = _fcmToken.asStateFlow()

    private val _fcmDiagnostics = MutableStateFlow(FcmDiagnostics())
    val fcmDiagnostics: StateFlow<FcmDiagnostics> = _fcmDiagnostics.asStateFlow()

    private val mainHandler by lazy { Handler(Looper.getMainLooper()) }
    private var pendingRetryRunnable: Runnable? = null

    fun updateToken(token: String) {
        val clean = token.trim()
        if (clean.isNotBlank() && clean != "null") {
            _fcmToken.value = clean
            _fcmDiagnostics.value = _fcmDiagnostics.value.copy(
                state = FcmTokenState.READY,
                retryCount = 0,
                lastErrorCode = null,
                lastUpdatedMillis = System.currentTimeMillis()
            )
            Log.i("NotificationCenter", "FCM token updated")
        }
    }

    fun updateBackendSyncState(
        syncState: String,
        errorCode: String? = null,
        detail: String? = null,
        syncedAtMillis: Long? = null
    ) {
        val prev = _fcmDiagnostics.value
        _fcmDiagnostics.value = prev.copy(
            backendSyncState = syncState,
            lastErrorCode = errorCode ?: if (syncState == "synced") null else prev.lastErrorCode,
            lastSyncedAtMillis = syncedAtMillis ?: prev.lastSyncedAtMillis,
            backendSyncDetail = detail ?: if (syncState == "synced") "" else prev.backendSyncDetail
        )
    }

    fun maskTokenForDisplay(token: String): String {
        val clean = token.trim()
        if (clean.length <= 12) return if (clean.isBlank()) "" else "••••••"
        return "${clean.take(6)}…${clean.takeLast(6)}"
    }

    internal fun computeRetryBackoffMs(attempt: Int): Long {
        val clamped = attempt.coerceIn(0, 4)
        return (2_000L shl clamped).coerceAtMost(30_000L)
    }

    internal fun classifyFcmError(message: String?): Pair<FcmTokenState, String> {
        val upper = message?.uppercase().orEmpty()
        return when {
            isBadConfigMessage(upper) -> FcmTokenState.CONFIG_ERROR to "BAD_CONFIG"
            upper.contains("GOOGLE_PLAY_SERVICES") || upper.contains("MISSING_INSTANCEID_SERVICE") ||
                upper.contains("PLAY SERVICES") || upper.contains("SERVICE_INVALID") ->
                FcmTokenState.PLAY_SERVICES_MISSING to "PLAY_SERVICES_MISSING"
            upper.contains("SERVICE_NOT_AVAILABLE") || upper.contains("TIMEOUT") ||
                upper.contains("IOEXCEPTION") || upper.contains("UNKNOWNHOST") ||
                upper.contains("NETWORK") || upper.contains("CONNECTION") ->
                FcmTokenState.NETWORK_ERROR to "NETWORK_ERROR"
            upper.contains("PERMISSION") -> FcmTokenState.PERMISSION_DENIED to "PERMISSION_DENIED"
            else -> FcmTokenState.UNAVAILABLE to (if (upper.isBlank()) "FCM_ERROR" else "FCM_UNAVAILABLE")
        }
    }

    fun setNotifications(items: List<OfiYaNotification>) {
        _notifications.value = items
    }

    fun addNotification(notification: OfiYaNotification) {
        if (_notifications.value.any { it.id == notification.id }) return
        _notifications.value = listOf(notification) + _notifications.value
    }

    fun markAsRead(notificationId: String) {
        if (notificationId.isBlank()) return
        _notifications.value = _notifications.value.map {
            if (it.id == notificationId) it.copy(read = true) else it
        }
    }

    fun markAllAsRead() {
        _notifications.value = _notifications.value.map { it.copy(read = true) }
    }

    fun clearAll() {
        _notifications.value = emptyList()
    }

    private val fcmTokenRequestInFlight = AtomicBoolean(false)
    @Volatile
    private var lastConfigFailureLogged = false

    fun hasValidFirebaseOptions(options: FirebaseOptions?): Boolean {
        if (options == null) return false
        return options.apiKey.isNotBlank() &&
            !options.apiKey.contains("YOUR_") &&
            options.applicationId.isNotBlank() &&
            !options.applicationId.contains("YOUR_") &&
            !options.projectId.isNullOrBlank() &&
            !options.gcmSenderId.isNullOrBlank()
    }

    fun ensureFirebaseApp(context: Context): FirebaseApp? {
        val appContext = context.applicationContext
        val existing = runCatching { FirebaseApp.getApps(appContext).firstOrNull() }.getOrNull()
        if (existing != null) return existing
        val resourceOptions = runCatching { FirebaseOptions.fromResource(appContext) }.getOrNull()
        if (!hasValidFirebaseOptions(resourceOptions)) {
            if (!lastConfigFailureLogged) {
                lastConfigFailureLogged = true
                Log.w(
                    "NotificationCenter",
                    "Firebase options missing/incomplete in google-services resources; skipping Firebase init."
                )
            }
            return null
        }
        return runCatching {
            FirebaseApp.initializeApp(appContext, resourceOptions!!)
        }.onFailure { err ->
            Log.w("NotificationCenter", "FirebaseApp.initializeApp failed: ${err.message}")
        }.getOrNull()
    }

    private val recentNotificationTimestamps = LinkedHashMap<String, Long>()
    private const val DEDUP_WINDOW_MS = 10_000L

    internal fun shouldSuppressDuplicate(
        dedupKey: String,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        if (dedupKey.isBlank()) return false
        synchronized(recentNotificationTimestamps) {
            val iterator = recentNotificationTimestamps.entries.iterator()
            while (iterator.hasNext()) {
                val entry = iterator.next()
                if (nowMs - entry.value > DEDUP_WINDOW_MS) {
                    iterator.remove()
                }
            }
            val lastSeen = recentNotificationTimestamps[dedupKey]
            if (lastSeen != null && (nowMs - lastSeen) <= DEDUP_WINDOW_MS) {
                return true
            }
            recentNotificationTimestamps[dedupKey] = nowMs
            while (recentNotificationTimestamps.size > 64) {
                val firstKey = recentNotificationTimestamps.keys.firstOrNull() ?: break
                recentNotificationTimestamps.remove(firstKey)
            }
            return false
        }
    }

    internal fun notificationIdFor(type: String, requestId: String, title: String, message: String): Int {
        val seed = if (requestId.isNotBlank()) "$type:$requestId" else "$type:$title:$message"
        return (seed.hashCode() and 0x7FFFFFFF).coerceAtLeast(1)
    }

    internal fun isBadConfigMessage(message: String?): Boolean {
        if (message.isNullOrBlank()) return false
        val upper = message.uppercase()
        return upper.contains("BAD_CONFIG") ||
            upper.contains("FIS_AUTH_ERROR") ||
            upper.contains("FIREBASE INSTALLATIONS") ||
            upper.contains("403") ||
            upper.contains("INVALID CONFIGURATION")
    }

    private fun isBadConfigFailure(error: Throwable?): Boolean {
        var current: Throwable? = error
        while (current != null) {
            if (current is FirebaseInstallationsException &&
                current.status == FirebaseInstallationsException.Status.BAD_CONFIG
            ) {
                return true
            }
            if (isBadConfigMessage(current.message)) {
                return true
            }
            current = current.cause
        }
        return false
    }

    fun isPlayServicesAvailable(context: Context): Boolean = runCatching {
        GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(context.applicationContext) == ConnectionResult.SUCCESS
    }.getOrDefault(false)

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context.applicationContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else true
    }

    fun initFcm(context: Context, forceRefresh: Boolean = false, attempt: Int = 0) {
        val appContext = context.applicationContext
        createNotificationChannels(appContext)
        if (!forceRefresh && attempt == 0 && _fcmToken.value.isNotBlank()) return
        if (!forceRefresh && attempt == 0 && lastConfigFailureLogged) {
            _fcmDiagnostics.value = _fcmDiagnostics.value.copy(
                state = FcmTokenState.CONFIG_ERROR,
                lastErrorCode = "BAD_CONFIG"
            )
            return
        }
        if (forceRefresh && attempt == 0) {
            lastConfigFailureLogged = false
            pendingRetryRunnable?.let { mainHandler.removeCallbacks(it) }
            pendingRetryRunnable = null
        }
        if (!fcmTokenRequestInFlight.compareAndSet(false, true)) return

        _fcmDiagnostics.value = _fcmDiagnostics.value.copy(
            state = FcmTokenState.FETCHING,
            retryCount = attempt
        )

        try {
            val gmsAvailable = isPlayServicesAvailable(appContext)
            if (!gmsAvailable) {
                fcmTokenRequestInFlight.set(false)
                Log.i("NotificationCenter", "Google Play Services unavailable; enabling periodic polling fallback.")
                _fcmDiagnostics.value = _fcmDiagnostics.value.copy(
                    state = FcmTokenState.PLAY_SERVICES_MISSING,
                    lastErrorCode = null,
                    lastUpdatedMillis = System.currentTimeMillis()
                )
                NotificationPollJobService.scheduleIfNeeded(appContext)
                return
            }

            val app = ensureFirebaseApp(appContext)
            val opts = app?.options
            if (app == null || !hasValidFirebaseOptions(opts)) {
                fcmTokenRequestInFlight.set(false)
                _fcmDiagnostics.value = _fcmDiagnostics.value.copy(
                    state = FcmTokenState.CONFIG_ERROR,
                    lastErrorCode = "FIREBASE_OPTIONS_MISSING",
                    lastUpdatedMillis = System.currentTimeMillis()
                )
                return
            }

            val messaging = FirebaseMessaging.getInstance()
            messaging.isAutoInitEnabled = true
            @Suppress("DEPRECATION")
            messaging.token.addOnCompleteListener { task ->
                fcmTokenRequestInFlight.set(false)
                if (task.isSuccessful) {
                    lastConfigFailureLogged = false
                    val tokenVal = task.result.orEmpty()
                    if (tokenVal.isNotBlank()) {
                        updateToken(tokenVal)
                    } else {
                        _fcmDiagnostics.value = _fcmDiagnostics.value.copy(
                            state = FcmTokenState.UNAVAILABLE,
                            lastErrorCode = "EMPTY_TOKEN",
                            lastUpdatedMillis = System.currentTimeMillis()
                        )
                    }
                } else {
                    val ex = task.exception
                    val (classifiedState, errCode) = if (isBadConfigFailure(ex)) {
                        FcmTokenState.CONFIG_ERROR to "BAD_CONFIG"
                    } else {
                        classifyFcmError(ex?.message)
                    }
                    if (classifiedState == FcmTokenState.CONFIG_ERROR) {
                        lastConfigFailureLogged = true
                        Log.w(
                            "NotificationCenter",
                            "FCM registration rejected by Firebase Installations (BAD_CONFIG) for " +
                                "project=${opts?.projectId}, package=${appContext.packageName}."
                        )
                    } else {
                        Log.w("NotificationCenter", "Fetching FCM token failed ($errCode): ${ex?.message}")
                    }
                    _fcmDiagnostics.value = _fcmDiagnostics.value.copy(
                        state = classifiedState,
                        retryCount = attempt,
                        lastErrorCode = errCode,
                        lastUpdatedMillis = System.currentTimeMillis()
                    )
                    if (classifiedState == FcmTokenState.NETWORK_ERROR && attempt < MAX_AUTO_RETRIES) {
                        val delayMs = computeRetryBackoffMs(attempt)
                        val runnable = Runnable { initFcm(appContext, forceRefresh = false, attempt = attempt + 1) }
                        pendingRetryRunnable = runnable
                        mainHandler.postDelayed(runnable, delayMs)
                    }
                }
            }
        } catch (e: Exception) {
            fcmTokenRequestInFlight.set(false)
            val (classifiedState, errCode) = classifyFcmError(e.message)
            _fcmDiagnostics.value = _fcmDiagnostics.value.copy(
                state = classifiedState,
                retryCount = attempt,
                lastErrorCode = errCode,
                lastUpdatedMillis = System.currentTimeMillis()
            )
            Log.w("NotificationCenter", "FirebaseMessaging unavailable ($errCode): ${e.message}")
        }
    }

    fun deleteTokenOnLogout(context: Context) {
        pendingRetryRunnable?.let { mainHandler.removeCallbacks(it) }
        pendingRetryRunnable = null
        val appContext = context.applicationContext
        _fcmToken.value = ""
        _fcmDiagnostics.value = FcmDiagnostics(state = FcmTokenState.IDLE, backendSyncState = "idle")
        NotificationPollJobService.cancel(appContext)
        runCatching {
            if (ensureFirebaseApp(appContext) != null) {
                FirebaseMessaging.getInstance().deleteToken().addOnCompleteListener { task ->
                    if (!task.isSuccessful) {
                        Log.w("NotificationCenter", "FCM deleteToken on logout failed: ${task.exception?.message}")
                    }
                }
            }
        }.onFailure { err ->
            Log.w("NotificationCenter", "FCM deleteToken skipped: ${err.message}")
        }
    }

    fun createNotificationChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            val channels = listOf(
                NotificationChannel(
                    CHANNEL_MESSAGES,
                    "Mensajes y chat OfiYa",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Mensajes directos entre clientes y profesionales"
                    lockscreenVisibility = android.app.Notification.VISIBILITY_PRIVATE
                },
                NotificationChannel(
                    CHANNEL_REQUESTS,
                    "Solicitudes y reservas OfiYa",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Solicitudes de servicio, ofertas, aceptaciones, reseñas y estado de reservas"
                    enableLights(true)
                    enableVibration(true)
                    lockscreenVisibility = android.app.Notification.VISIBILITY_PRIVATE
                },
                NotificationChannel(
                    CHANNEL_SUBSCRIPTIONS,
                    "Suscripciones y pagos OfiYa",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Recordatorios de prueba de 14 días, plan mensual de 3 € y Primeros 100"
                    lockscreenVisibility = android.app.Notification.VISIBILITY_PRIVATE
                },
                NotificationChannel(
                    CHANNEL_SUPPORT,
                    "Soporte y disputas OfiYa",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Respuestas de soporte técnico y actualizaciones de disputas"
                    lockscreenVisibility = android.app.Notification.VISIBILITY_PRIVATE
                },
                NotificationChannel(
                    CHANNEL_ALERTS,
                    "Alertas del sistema OfiYa",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Actualizaciones de la app y alertas operativas"
                    lockscreenVisibility = android.app.Notification.VISIBILITY_PRIVATE
                },
                NotificationChannel(
                    CHANNEL_MARKETING,
                    "Novedades y ofertas OfiYa",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Profesionales cercanos, búsquedas guardadas, ofertas y lanzamientos"
                    lockscreenVisibility = android.app.Notification.VISIBILITY_PRIVATE
                }
            )
            manager.createNotificationChannels(channels)
        }
    }

    fun parseDeepLink(intent: Intent?): PushDeepLink? {
        if (intent == null) return null
        val type = intent.getStringExtra(EXTRA_PUSH_TYPE) ?: intent.getStringExtra("type") ?: return null
        return PushDeepLink(
            type = type,
            requestId = intent.getStringExtra(EXTRA_REQUEST_ID)
                ?: intent.getStringExtra("request_id")
                ?: intent.getStringExtra("target_id")
                ?: "",
            craftsmanId = intent.getStringExtra(EXTRA_CRAFTSMAN_ID)
                ?: intent.getStringExtra("craftsman_id")
                ?: "",
            senderName = intent.getStringExtra(EXTRA_SENDER_NAME) ?: intent.getStringExtra("sender_name") ?: "",
            senderPhone = intent.getStringExtra(EXTRA_SENDER_PHONE) ?: intent.getStringExtra("sender_phone") ?: "",
            searchQuery = intent.getStringExtra(EXTRA_SEARCH_QUERY) ?: intent.getStringExtra("search_query") ?: "",
            deepLink = intent.getStringExtra(EXTRA_DEEP_LINK) ?: intent.getStringExtra("deep_link") ?: ""
        )
    }

    fun showLocalNotification(
        context: Context,
        title: String,
        message: String,
        channelId: String = CHANNEL_REQUESTS,
        type: String = "request",
        requestId: String = "",
        craftsmanId: String = "",
        senderName: String = "",
        senderPhone: String = "",
        searchQuery: String = "",
        deepLink: String = ""
    ) {
        createNotificationChannels(context.applicationContext)
        if (!hasNotificationPermission(context)) return

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_PUSH_TYPE, type)
            if (requestId.isNotBlank()) putExtra(EXTRA_REQUEST_ID, requestId)
            if (craftsmanId.isNotBlank()) putExtra(EXTRA_CRAFTSMAN_ID, craftsmanId)
            if (senderName.isNotBlank()) putExtra(EXTRA_SENDER_NAME, senderName)
            if (senderPhone.isNotBlank()) putExtra(EXTRA_SENDER_PHONE, senderPhone)
            if (searchQuery.isNotBlank()) putExtra(EXTRA_SEARCH_QUERY, searchQuery)
            if (deepLink.isNotBlank()) putExtra(EXTRA_DEEP_LINK, deepLink)
        }
        val reqCode = (requestId.ifBlank { "$type:$craftsmanId" }).hashCode()
        val pendingIntent = PendingIntent.getActivity(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notification_ofiya)
            .setColor(0xFFE58A13.toInt())
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPriority(
                if (channelId == CHANNEL_MESSAGES || channelId == CHANNEL_REQUESTS) {
                    NotificationCompat.PRIORITY_HIGH
                } else {
                    NotificationCompat.PRIORITY_DEFAULT
                }
            )

        val notifId = notificationIdFor(type, requestId, title, message)
        try {
            manager.notify(notifId, builder.build())
        } catch (se: SecurityException) {
            Log.w("NotificationCenter", "Notification permission denied: ${se.message}")
        }
    }
}

class OfiYaFirebaseMessagingService : FirebaseMessagingService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Deprecated("Deprecated in firebase-messaging 26; retained for Supabase fcm_token sync")
    @Suppress("DEPRECATION")
    override fun onNewToken(token: String) {
        super.onNewToken(token)
        NotificationCenter.updateToken(token)
        val appCtx = applicationContext
        val store = SessionTokenStore(appCtx)
        val uid = store.userId
        val jwt = store.accessToken
        if (!uid.isNullOrBlank() && !jwt.isNullOrBlank() && SupabaseConfig.isConfigured) {
            serviceScope.launch {
                val client = SupabaseClient(accessTokenProvider = { store.accessToken })
                val payload = JSONObject().apply {
                    put("user_id", uid)
                    put("fcm_token", token.trim())
                    put("platform", "android")
                    put("device_model", Build.MODEL.orEmpty().take(80))
                    put("device_manufacturer", Build.MANUFACTURER.orEmpty().take(60))
                    put("app_version", BuildConfig.VERSION_NAME)
                    put("locale", store.languageCode)
                    put("is_active", true)
                    put("last_seen_at", IsoDateUtil.millisToIso(System.currentTimeMillis()))
                    put("updated_at", IsoDateUtil.millisToIso(System.currentTimeMillis()))
                }.toString()
                val res = client.postResult(
                    table = SupabaseConfig.Tables.DEVICE_TOKENS,
                    jsonPayload = payload,
                    upsert = true,
                    onConflict = "fcm_token",
                    requireAuth = true
                )
                if (res.isSuccess) {
                    val now = System.currentTimeMillis()
                    NotificationPreferencesStore(appCtx).saveTokenSyncStatus("synced", syncedAtMillis = now)
                    NotificationCenter.updateBackendSyncState("synced", syncedAtMillis = now)
                }
            }
        }
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        super.onMessageReceived(remoteMessage)

        val data = remoteMessage.data
        val type = data["type"]?.takeIf { it.isNotBlank() } ?: "request"
        val isTest = data["is_test"] == "true"
        val title = remoteMessage.notification?.title ?: data["title"] ?: "OfiYa"
        val body = remoteMessage.notification?.body ?: data["body"] ?: ""
        val requestId = data["request_id"]?.takeIf { it.isNotBlank() }
            ?: data["job_request_id"]?.takeIf { it.isNotBlank() }
            ?: data["target_id"]?.takeIf { it.isNotBlank() }
            ?: ""
        val craftsmanId = data["craftsman_id"] ?: ""
        val senderName = data["sender_name"] ?: ""
        val senderPhone = data["sender_phone"] ?: ""
        val searchQuery = data["search_query"] ?: ""
        val deepLink = data["deep_link"] ?: ""
        val category = NotificationPolicyEngine.categoryForType(type)
        val channelId = category.channelId

        val messageId = remoteMessage.messageId.orEmpty()
        val dedupKey = if (messageId.isNotBlank()) "fcm:$messageId" else "$type:$requestId:$title:$body"
        if (title.isBlank() && body.isBlank()) return
        if (NotificationCenter.shouldSuppressDuplicate(dedupKey)) return

        val prefsStore = NotificationPreferencesStore(applicationContext)
        val prefs = prefsStore.load()
        val role = SessionTokenStore(applicationContext).loadCachedUser()?.role ?: "client"
        val nowMs = System.currentTimeMillis()
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val decision = NotificationPolicyEngine.evaluateDelivery(
            type = type,
            recipientRole = role,
            prefs = prefs,
            nowMillis = nowMs,
            hourOfDay = hour,
            isTest = isTest
        )

        if (decision is DeliveryDecision.Suppress) {
            Log.i("OfiYaFcmService", "Notification $type suppressed by policy: ${decision.reason}")
            return
        }

        NotificationCenter.addNotification(
            OfiYaNotification(
                id = messageId.ifBlank { UUID.randomUUID().toString() },
                title = title,
                body = body,
                type = type,
                requestId = requestId,
                category = category.id,
                locale = data["locale"] ?: ""
            )
        )

        if (decision is DeliveryDecision.Deliver) {
            if (category == NotificationCategory.MARKETING && !isTest) {
                prefsStore.recordMarketingDelivered(nowMs)
            }
            NotificationCenter.showLocalNotification(
                context = this,
                title = title,
                message = body,
                channelId = channelId,
                type = type,
                requestId = requestId,
                craftsmanId = craftsmanId,
                senderName = senderName,
                senderPhone = senderPhone,
                searchQuery = searchQuery,
                deepLink = deepLink
            )
        }
    }
}
