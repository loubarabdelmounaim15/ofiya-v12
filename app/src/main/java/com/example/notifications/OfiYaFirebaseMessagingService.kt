package com.example.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.annotation.Keep
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.installations.FirebaseInstallationsException
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean

@Keep
data class OfiYaNotification(
    val id: String = UUID.randomUUID().toString(),
    val userId: String = "",
    val title: String = "",
    val body: String = "",
    val type: String = "system", // "request", "message", "subscription", "system"
    val requestId: String = "",
    val read: Boolean = false,
    val timestampMillis: Long = System.currentTimeMillis()
)

data class PushDeepLink(
    val type: String,
    val requestId: String = "",
    val craftsmanId: String = "",
    val senderName: String = "",
    val senderPhone: String = ""
)

object NotificationCenter {
    const val CHANNEL_REQUESTS = "ofiya_channel_requests"
    const val CHANNEL_MESSAGES = "ofiya_channel_messages"
    const val CHANNEL_SUBSCRIPTIONS = "ofiya_channel_subscriptions"

    const val EXTRA_PUSH_TYPE = "ofiya_push_type"
    const val EXTRA_REQUEST_ID = "ofiya_request_id"
    const val EXTRA_CRAFTSMAN_ID = "ofiya_craftsman_id"
    const val EXTRA_SENDER_NAME = "ofiya_sender_name"
    const val EXTRA_SENDER_PHONE = "ofiya_sender_phone"

    private val _notifications = MutableStateFlow<List<OfiYaNotification>>(emptyList())
    val notifications: StateFlow<List<OfiYaNotification>> = _notifications.asStateFlow()

    private val _fcmToken = MutableStateFlow("")
    val fcmToken: StateFlow<String> = _fcmToken.asStateFlow()

    fun updateToken(token: String) {
        val clean = token.trim()
        if (clean.isNotBlank() && clean != "null") {
            _fcmToken.value = clean
            Log.i("NotificationCenter", "FCM token updated")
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

    fun initFcm(context: Context, forceRefresh: Boolean = false) {
        createNotificationChannels(context)
        if (!forceRefresh && _fcmToken.value.isNotBlank()) return
        if (!forceRefresh && lastConfigFailureLogged) return
        if (!fcmTokenRequestInFlight.compareAndSet(false, true)) return

        try {
            val app = ensureFirebaseApp(context)
            val opts = app?.options
            if (app == null || !hasValidFirebaseOptions(opts)) {
                fcmTokenRequestInFlight.set(false)
                return
            }

            val messaging = FirebaseMessaging.getInstance()
            messaging.isAutoInitEnabled = true
            // Retained for compatibility with Supabase profiles.fcm_token delivery schema
            @Suppress("DEPRECATION")
            messaging.token.addOnCompleteListener { task ->
                fcmTokenRequestInFlight.set(false)
                if (task.isSuccessful) {
                    lastConfigFailureLogged = false
                    updateToken(task.result.orEmpty())
                } else {
                    val ex = task.exception
                    if (isBadConfigFailure(ex)) {
                        lastConfigFailureLogged = true
                        Log.w(
                            "NotificationCenter",
                            "FCM registration rejected by Firebase Installations (BAD_CONFIG) for " +
                                "project=${opts?.projectId}, package=${context.packageName}. " +
                                "Verify Firebase Installations API is enabled and API key restrictions " +
                                "allow ${context.packageName} + signing SHA-1."
                        )
                    } else {
                        Log.w("NotificationCenter", "Fetching FCM token failed: ${ex?.message}")
                    }
                }
            }
        } catch (e: Exception) {
            fcmTokenRequestInFlight.set(false)
            Log.w("NotificationCenter", "FirebaseMessaging unavailable: ${e.message}")
        }
    }

    fun createNotificationChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            val reqChannel = NotificationChannel(
                CHANNEL_REQUESTS,
                "Solicitudes y Presupuestos OfiYa",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Notificaciones de solicitudes de clientes y confirmaciones de artesanos"
                enableLights(true)
                enableVibration(true)
            }

            val msgChannel = NotificationChannel(
                CHANNEL_MESSAGES,
                "Mensajes y Chat OfiYa",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Mensajes directos entre clientes y profesionales"
            }

            val subChannel = NotificationChannel(
                CHANNEL_SUBSCRIPTIONS,
                "Suscripciones y Pagos OfiYa",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Avisos de periodo de prueba de 14 días y cuota mensual de 3 €"
            }

            manager.createNotificationChannel(reqChannel)
            manager.createNotificationChannel(msgChannel)
            manager.createNotificationChannel(subChannel)
        }
    }

    fun parseDeepLink(intent: Intent?): PushDeepLink? {
        if (intent == null) return null
        val type = intent.getStringExtra(EXTRA_PUSH_TYPE) ?: intent.getStringExtra("type") ?: return null
        return PushDeepLink(
            type = type,
            requestId = intent.getStringExtra(EXTRA_REQUEST_ID) ?: intent.getStringExtra("request_id") ?: "",
            craftsmanId = intent.getStringExtra(EXTRA_CRAFTSMAN_ID) ?: intent.getStringExtra("craftsman_id") ?: "",
            senderName = intent.getStringExtra(EXTRA_SENDER_NAME) ?: intent.getStringExtra("sender_name") ?: "",
            senderPhone = intent.getStringExtra(EXTRA_SENDER_PHONE) ?: intent.getStringExtra("sender_phone") ?: ""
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
        senderPhone: String = ""
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_PUSH_TYPE, type)
            if (requestId.isNotBlank()) putExtra(EXTRA_REQUEST_ID, requestId)
            if (craftsmanId.isNotBlank()) putExtra(EXTRA_CRAFTSMAN_ID, craftsmanId)
            if (senderName.isNotBlank()) putExtra(EXTRA_SENDER_NAME, senderName)
            if (senderPhone.isNotBlank()) putExtra(EXTRA_SENDER_PHONE, senderPhone)
        }
        val reqCode = (requestId.ifBlank { type }).hashCode()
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
            .setPriority(NotificationCompat.PRIORITY_HIGH)

        val notifId = notificationIdFor(type, requestId, title, message)
        try {
            manager.notify(notifId, builder.build())
        } catch (se: SecurityException) {
            Log.w("NotificationCenter", "Notification permission denied: ${se.message}")
        }
    }
}

class OfiYaFirebaseMessagingService : FirebaseMessagingService() {

    @Deprecated("Deprecated in firebase-messaging 26; retained for Supabase fcm_token sync")
    @Suppress("DEPRECATION")
    override fun onNewToken(token: String) {
        super.onNewToken(token)
        NotificationCenter.updateToken(token)
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        super.onMessageReceived(remoteMessage)

        val data = remoteMessage.data
        val title = remoteMessage.notification?.title ?: data["title"] ?: "OfiYa"
        val body = remoteMessage.notification?.body ?: data["body"] ?: ""
        val type = data["type"] ?: "request"
        val requestId = data["request_id"]?.takeIf { it.isNotBlank() }
            ?: data["job_request_id"]?.takeIf { it.isNotBlank() }
            ?: ""
        val craftsmanId = data["craftsman_id"] ?: ""
        val senderName = data["sender_name"] ?: ""
        val senderPhone = data["sender_phone"] ?: ""

        val channelId = when (type) {
            "message" -> NotificationCenter.CHANNEL_MESSAGES
            "subscription" -> NotificationCenter.CHANNEL_SUBSCRIPTIONS
            else -> NotificationCenter.CHANNEL_REQUESTS
        }

        val messageId = remoteMessage.messageId.orEmpty()
        val dedupKey = if (messageId.isNotBlank()) {
            "fcm:$messageId"
        } else {
            "$type:$requestId:$title:$body"
        }

        if ((title.isNotBlank() || body.isNotBlank()) && !NotificationCenter.shouldSuppressDuplicate(dedupKey)) {
            NotificationCenter.addNotification(
                OfiYaNotification(
                    id = messageId.ifBlank { UUID.randomUUID().toString() },
                    title = title,
                    body = body,
                    type = type,
                    requestId = requestId
                )
            )
            NotificationCenter.showLocalNotification(
                context = this,
                title = title,
                message = body,
                channelId = channelId,
                type = type,
                requestId = requestId,
                craftsmanId = craftsmanId,
                senderName = senderName,
                senderPhone = senderPhone
            )
        }
    }
}
