package com.example.notifications

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

enum class NotificationCategory(val id: String, val channelId: String) {
    MESSAGES("messages", "ofiya_channel_messages"),
    BOOKINGS("bookings", "ofiya_channel_requests"),
    SUBSCRIPTIONS("subscriptions", "ofiya_channel_subscriptions"),
    SUPPORT("support", "ofiya_channel_support"),
    ALERTS("alerts", "ofiya_channel_alerts"),
    MARKETING("marketing", "ofiya_channel_marketing")
}

object OfiYaNotificationTypes {
    const val MESSAGE = "message"
    const val BOOKING_REQUEST = "booking_request"
    const val BOOKING_OFFER = "booking_offer"
    const val BOOKING_ACCEPTED = "booking_accepted"
    const val BOOKING_CANCELLED = "booking_cancelled"
    const val BOOKING_COMPLETED = "booking_completed"
    const val REVIEW = "review"
    const val TRIAL_REMINDER = "trial_reminder"
    const val PAYMENT_PENDING = "payment_pending"
    const val PAYMENT_APPROVED = "payment_approved"
    const val SUPPORT_REPLY = "support_reply"
    const val DISPUTE = "dispute"
    const val ERROR_ADMIN_ALERT = "error_admin_alert"
    const val NEW_CRAFTSMAN_NEARBY = "new_craftsman_nearby"
    const val SAVED_SEARCH_MATCH = "saved_search_match"
    const val PRICE_DROP_OFFER = "price_drop_offer"
    const val LAUNCH_COUNTDOWN = "launch_countdown"
    const val RE_ENGAGEMENT = "re_engagement"
    const val FIRST_100_SEATS_REMAINING = "first_100_seats_remaining"
    const val UPDATE_AVAILABLE = "update_available"
    const val MARKETING = "marketing"

    // Legacy compatibility aliases
    const val REQUEST = "request"
    const val SUBSCRIPTION = "subscription"
    const val SUPPORT = "support"
    const val SYSTEM = "system"

    val ALL_CANONICAL_TYPES: List<String> = listOf(
        MESSAGE,
        BOOKING_REQUEST,
        BOOKING_OFFER,
        BOOKING_ACCEPTED,
        BOOKING_CANCELLED,
        BOOKING_COMPLETED,
        REVIEW,
        TRIAL_REMINDER,
        PAYMENT_PENDING,
        PAYMENT_APPROVED,
        SUPPORT_REPLY,
        DISPUTE,
        ERROR_ADMIN_ALERT,
        NEW_CRAFTSMAN_NEARBY,
        SAVED_SEARCH_MATCH,
        PRICE_DROP_OFFER,
        LAUNCH_COUNTDOWN,
        RE_ENGAGEMENT,
        FIRST_100_SEATS_REMAINING,
        UPDATE_AVAILABLE,
        MARKETING
    )
}

data class NotificationPreferences(
    val globalEnabled: Boolean = true,
    val messagesEnabled: Boolean = true,
    val bookingsEnabled: Boolean = true,
    val subscriptionsEnabled: Boolean = true,
    val supportEnabled: Boolean = true,
    val alertsEnabled: Boolean = true,
    val marketingEnabled: Boolean = true,
    val quietHoursEnabled: Boolean = true,
    val quietStartHour: Int = 22,
    val quietEndHour: Int = 8,
    val marketingSentTimestampsMs: List<Long> = emptyList()
) {
    fun isCategoryEnabled(category: NotificationCategory): Boolean = when (category) {
        NotificationCategory.MESSAGES -> messagesEnabled
        NotificationCategory.BOOKINGS -> bookingsEnabled
        NotificationCategory.SUBSCRIPTIONS -> subscriptionsEnabled
        NotificationCategory.SUPPORT -> supportEnabled
        NotificationCategory.ALERTS -> alertsEnabled
        NotificationCategory.MARKETING -> marketingEnabled
    }
}

sealed class DeliveryDecision {
    data object Deliver : DeliveryDecision()
    data class Suppress(val reason: String) : DeliveryDecision()
    data class DeferQuietHours(val reason: String) : DeliveryDecision()
}

data class NotificationDestination(
    val routeKey: String,
    val requestId: String = "",
    val craftsmanId: String = "",
    val searchQuery: String = "",
    val tabIndex: Int = -1
)

object NotificationPolicyEngine {
    const val MAX_MARKETING_PER_WEEK = 2
    const val MARKETING_WINDOW_MS = 7L * 24L * 60L * 60L * 1000L

    fun categoryForType(rawType: String?): NotificationCategory {
        return when (rawType?.trim()?.lowercase(Locale.ROOT).orEmpty()) {
            OfiYaNotificationTypes.MESSAGE -> NotificationCategory.MESSAGES

            OfiYaNotificationTypes.BOOKING_REQUEST,
            OfiYaNotificationTypes.BOOKING_OFFER,
            OfiYaNotificationTypes.BOOKING_ACCEPTED,
            OfiYaNotificationTypes.BOOKING_CANCELLED,
            OfiYaNotificationTypes.BOOKING_COMPLETED,
            OfiYaNotificationTypes.REVIEW,
            OfiYaNotificationTypes.REQUEST,
            "booking" -> NotificationCategory.BOOKINGS

            OfiYaNotificationTypes.TRIAL_REMINDER,
            OfiYaNotificationTypes.PAYMENT_PENDING,
            OfiYaNotificationTypes.PAYMENT_APPROVED,
            OfiYaNotificationTypes.FIRST_100_SEATS_REMAINING,
            OfiYaNotificationTypes.SUBSCRIPTION -> NotificationCategory.SUBSCRIPTIONS

            OfiYaNotificationTypes.SUPPORT_REPLY,
            OfiYaNotificationTypes.DISPUTE,
            OfiYaNotificationTypes.SUPPORT,
            "ticket" -> NotificationCategory.SUPPORT

            OfiYaNotificationTypes.ERROR_ADMIN_ALERT,
            OfiYaNotificationTypes.UPDATE_AVAILABLE,
            OfiYaNotificationTypes.SYSTEM,
            "error",
            "admin_alert" -> NotificationCategory.ALERTS

            OfiYaNotificationTypes.NEW_CRAFTSMAN_NEARBY,
            OfiYaNotificationTypes.SAVED_SEARCH_MATCH,
            OfiYaNotificationTypes.PRICE_DROP_OFFER,
            OfiYaNotificationTypes.LAUNCH_COUNTDOWN,
            OfiYaNotificationTypes.RE_ENGAGEMENT,
            OfiYaNotificationTypes.MARKETING -> NotificationCategory.MARKETING

            else -> NotificationCategory.ALERTS
        }
    }

    fun channelIdForType(rawType: String?): String = categoryForType(rawType).channelId

    fun isUrgentType(rawType: String?): Boolean {
        return when (rawType?.trim()?.lowercase(Locale.ROOT).orEmpty()) {
            OfiYaNotificationTypes.MESSAGE,
            OfiYaNotificationTypes.BOOKING_REQUEST,
            OfiYaNotificationTypes.BOOKING_OFFER,
            OfiYaNotificationTypes.BOOKING_ACCEPTED,
            OfiYaNotificationTypes.BOOKING_CANCELLED,
            OfiYaNotificationTypes.BOOKING_COMPLETED,
            OfiYaNotificationTypes.REQUEST,
            "booking",
            OfiYaNotificationTypes.ERROR_ADMIN_ALERT,
            "error",
            "admin_alert" -> true
            else -> false
        }
    }

    fun isCraftsmanOnlyType(rawType: String?): Boolean {
        return rawType?.trim()?.lowercase(Locale.ROOT) == OfiYaNotificationTypes.FIRST_100_SEATS_REMAINING
    }

    fun isWithinQuietHours(hourOfDay: Int, startHour: Int = 22, endHour: Int = 8): Boolean {
        val h = ((hourOfDay % 24) + 24) % 24
        val start = ((startHour % 24) + 24) % 24
        val end = ((endHour % 24) + 24) % 24
        if (start == end) return false
        return if (start > end) {
            h >= start || h < end
        } else {
            h in start until end
        }
    }

    fun countRecentMarketing(timestampsMs: List<Long>, nowMillis: Long): Int {
        val cutoff = nowMillis - MARKETING_WINDOW_MS
        return timestampsMs.count { it in cutoff..nowMillis }
    }

    fun recordMarketingDelivery(timestampsMs: List<Long>, nowMillis: Long): List<Long> {
        val cutoff = nowMillis - MARKETING_WINDOW_MS
        return (timestampsMs.filter { it >= cutoff } + nowMillis).takeLast(16)
    }

    fun evaluateDelivery(
        type: String,
        recipientRole: String,
        prefs: NotificationPreferences,
        nowMillis: Long,
        hourOfDay: Int,
        isTest: Boolean = false
    ): DeliveryDecision {
        if (isTest) return DeliveryDecision.Deliver

        if (!prefs.globalEnabled) {
            return DeliveryDecision.Suppress("global_opt_out")
        }
        val cleanRole = recipientRole.trim().lowercase(Locale.ROOT)
        if (isCraftsmanOnlyType(type) && cleanRole != "craftsman") {
            return DeliveryDecision.Suppress("craftsman_only")
        }

        val category = categoryForType(type)
        if (!prefs.isCategoryEnabled(category)) {
            return DeliveryDecision.Suppress("category_opt_out:${category.id}")
        }

        if (category == NotificationCategory.MARKETING) {
            if (!prefs.marketingEnabled) {
                return DeliveryDecision.Suppress("marketing_opt_out")
            }
            if (countRecentMarketing(prefs.marketingSentTimestampsMs, nowMillis) >= MAX_MARKETING_PER_WEEK) {
                return DeliveryDecision.Suppress("marketing_weekly_cap")
            }
        }

        if (prefs.quietHoursEnabled &&
            !isUrgentType(type) &&
            isWithinQuietHours(hourOfDay, prefs.quietStartHour, prefs.quietEndHour)
        ) {
            return DeliveryDecision.DeferQuietHours("quiet_hours")
        }

        return DeliveryDecision.Deliver
    }
}

object NotificationTemplateHelper {
    fun normalizeLang(raw: String?): String {
        val clean = raw?.trim()?.lowercase(Locale.ROOT)?.take(2).orEmpty()
        return if (clean in setOf("es", "ca", "en", "fr")) clean else "es"
    }

    fun testNotificationTitle(languageCode: String): String = when (normalizeLang(languageCode)) {
        "ca" -> "OfiYa • Notificació de prova"
        "en" -> "OfiYa • Test notification"
        "fr" -> "OfiYa • Notification de test"
        else -> "OfiYa • Notificación de prueba"
    }

    fun testNotificationBody(languageCode: String): String = when (normalizeLang(languageCode)) {
        "ca" -> "Les alertes locals i els canals d'OfiYa funcionen en aquest dispositiu."
        "en" -> "Local alerts and OfiYa notification channels are working on this device."
        "fr" -> "Les alertes locales et les canaux OfiYa fonctionnent sur cet appareil."
        else -> "Las alertas locales y los canales de OfiYa funcionan en este dispositivo."
    }

    fun photoAttachmentSummary(languageCode: String): String = when (normalizeLang(languageCode)) {
        "ca" -> "📷 Foto"
        "en" -> "📷 Photo"
        "fr" -> "📷 Photo"
        else -> "📷 Foto"
    }

    fun supportTeamAuthorName(languageCode: String): String = when (normalizeLang(languageCode)) {
        "ca" -> "Suport OfiYa"
        "en" -> "OfiYa Support"
        "fr" -> "Support OfiYa"
        else -> "Soporte OfiYa"
    }

    fun bookingCreatedNotification(
        languageCode: String,
        clientName: String,
        title: String,
        city: String
    ): Pair<String, String> {
        val head = when (normalizeLang(languageCode)) {
            "ca" -> "Nova sol·licitud de servei"
            "en" -> "New service request"
            "fr" -> "Nouvelle demande de service"
            else -> "Nueva solicitud de servicio"
        }
        return head to "$clientName: $title ($city)"
    }

    fun bookingStatusNotification(
        languageCode: String,
        craftsmanName: String,
        newStatus: String
    ): Pair<String, String> {
        return when (normalizeLang(languageCode)) {
            "ca" -> "Actualització de sol·licitud" to "$craftsmanName ha actualitzat la sol·licitud: $newStatus"
            "en" -> "Request update" to "$craftsmanName updated your request: $newStatus"
            "fr" -> "Mise à jour de demande" to "$craftsmanName a mis à jour votre demande : $newStatus"
            else -> "Actualización de solicitud" to "$craftsmanName actualizó tu solicitud: $newStatus"
        }
    }

    fun resolveDestination(
        type: String,
        userRole: String,
        requestId: String = "",
        craftsmanId: String = "",
        searchQuery: String = ""
    ): NotificationDestination {
        val cleanType = type.trim().lowercase(Locale.ROOT)
        val isPro = userRole == "craftsman"
        val isAdmin = userRole == "admin"
        return when (cleanType) {
            OfiYaNotificationTypes.MESSAGE -> {
                if (requestId.isNotBlank()) NotificationDestination("chat", requestId = requestId, craftsmanId = craftsmanId)
                else NotificationDestination("conversations")
            }
            OfiYaNotificationTypes.BOOKING_REQUEST,
            OfiYaNotificationTypes.BOOKING_OFFER,
            OfiYaNotificationTypes.BOOKING_ACCEPTED,
            OfiYaNotificationTypes.BOOKING_CANCELLED,
            OfiYaNotificationTypes.BOOKING_COMPLETED,
            OfiYaNotificationTypes.REQUEST,
            "booking" -> {
                NotificationDestination("requests", requestId = requestId, tabIndex = if (isPro) 3 else 2)
            }
            OfiYaNotificationTypes.REVIEW -> {
                if (craftsmanId.isNotBlank()) NotificationDestination("craftsman_detail", craftsmanId = craftsmanId)
                else NotificationDestination("requests", tabIndex = if (isPro) 3 else 2)
            }
            OfiYaNotificationTypes.TRIAL_REMINDER,
            OfiYaNotificationTypes.PAYMENT_PENDING,
            OfiYaNotificationTypes.PAYMENT_APPROVED,
            OfiYaNotificationTypes.SUBSCRIPTION,
            OfiYaNotificationTypes.FIRST_100_SEATS_REMAINING -> {
                NotificationDestination("subscription")
            }
            OfiYaNotificationTypes.SUPPORT_REPLY,
            OfiYaNotificationTypes.DISPUTE,
            OfiYaNotificationTypes.SUPPORT,
            "ticket" -> {
                NotificationDestination("support", tabIndex = 4)
            }
            OfiYaNotificationTypes.ERROR_ADMIN_ALERT,
            "error",
            "admin_alert" -> {
                if (isAdmin) NotificationDestination("admin", tabIndex = 3)
                else NotificationDestination("notifications")
            }
            OfiYaNotificationTypes.NEW_CRAFTSMAN_NEARBY -> {
                if (craftsmanId.isNotBlank()) NotificationDestination("craftsman_detail", craftsmanId = craftsmanId)
                else NotificationDestination("search", tabIndex = 0)
            }
            OfiYaNotificationTypes.SAVED_SEARCH_MATCH,
            OfiYaNotificationTypes.PRICE_DROP_OFFER -> {
                NotificationDestination("search", searchQuery = searchQuery, tabIndex = 0)
            }
            OfiYaNotificationTypes.UPDATE_AVAILABLE -> {
                NotificationDestination("update", tabIndex = 4)
            }
            OfiYaNotificationTypes.LAUNCH_COUNTDOWN,
            OfiYaNotificationTypes.RE_ENGAGEMENT,
            OfiYaNotificationTypes.MARKETING,
            OfiYaNotificationTypes.SYSTEM -> {
                if (craftsmanId.isNotBlank()) NotificationDestination("craftsman_detail", craftsmanId = craftsmanId)
                else if (requestId.isNotBlank()) NotificationDestination("requests", requestId = requestId, tabIndex = if (isPro) 3 else 2)
                else NotificationDestination("notifications")
            }
            else -> NotificationDestination("notifications")
        }
    }
}

class NotificationPreferencesStore(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): NotificationPreferences {
        val tsRaw = prefs.getString(KEY_MARKETING_TS, "[]").orEmpty()
        val tsList = runCatching {
            val arr = JSONArray(tsRaw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val v = arr.optLong(i, 0L)
                    if (v > 0L) add(v)
                }
            }
        }.getOrDefault(emptyList())

        return NotificationPreferences(
            globalEnabled = prefs.getBoolean(KEY_GLOBAL, true),
            messagesEnabled = prefs.getBoolean(KEY_MESSAGES, true),
            bookingsEnabled = prefs.getBoolean(KEY_BOOKINGS, true),
            subscriptionsEnabled = prefs.getBoolean(KEY_SUBSCRIPTIONS, true),
            supportEnabled = prefs.getBoolean(KEY_SUPPORT, true),
            alertsEnabled = prefs.getBoolean(KEY_ALERTS, true),
            marketingEnabled = prefs.getBoolean(KEY_MARKETING, true),
            quietHoursEnabled = prefs.getBoolean(KEY_QUIET_ENABLED, true),
            quietStartHour = prefs.getInt(KEY_QUIET_START, 22).coerceIn(0, 23),
            quietEndHour = prefs.getInt(KEY_QUIET_END, 8).coerceIn(0, 23),
            marketingSentTimestampsMs = tsList
        )
    }

    fun save(value: NotificationPreferences) {
        val arr = JSONArray().apply {
            value.marketingSentTimestampsMs.forEach { put(it) }
        }
        prefs.edit()
            .putBoolean(KEY_GLOBAL, value.globalEnabled)
            .putBoolean(KEY_MESSAGES, value.messagesEnabled)
            .putBoolean(KEY_BOOKINGS, value.bookingsEnabled)
            .putBoolean(KEY_SUBSCRIPTIONS, value.subscriptionsEnabled)
            .putBoolean(KEY_SUPPORT, value.supportEnabled)
            .putBoolean(KEY_ALERTS, value.alertsEnabled)
            .putBoolean(KEY_MARKETING, value.marketingEnabled)
            .putBoolean(KEY_QUIET_ENABLED, value.quietHoursEnabled)
            .putInt(KEY_QUIET_START, value.quietStartHour.coerceIn(0, 23))
            .putInt(KEY_QUIET_END, value.quietEndHour.coerceIn(0, 23))
            .putString(KEY_MARKETING_TS, arr.toString())
            .apply()
    }

    fun recordMarketingDelivered(nowMillis: Long = System.currentTimeMillis()): NotificationPreferences {
        val current = load()
        val updated = current.copy(
            marketingSentTimestampsMs = NotificationPolicyEngine.recordMarketingDelivery(
                current.marketingSentTimestampsMs,
                nowMillis
            )
        )
        save(updated)
        return updated
    }

    fun getSeenRemoteNotificationIds(): Set<String> {
        val raw = prefs.getString(KEY_SEEN_IDS, "[]").orEmpty()
        return runCatching {
            val arr = JSONArray(raw)
            buildSet {
                for (i in 0 until arr.length()) {
                    val v = arr.optString(i, "")
                    if (v.isNotBlank()) add(v)
                }
            }
        }.getOrDefault(emptySet())
    }

    fun markRemoteNotificationIdsSeen(ids: Collection<String>) {
        if (ids.isEmpty()) return
        val merged = (getSeenRemoteNotificationIds() + ids.filter { it.isNotBlank() }).toList().takeLast(150)
        val arr = JSONArray().apply { merged.forEach { put(it) } }
        prefs.edit().putString(KEY_SEEN_IDS, arr.toString()).apply()
    }

    fun saveTokenSyncStatus(status: String, detail: String? = null, syncedAtMillis: Long? = null) {
        prefs.edit()
            .putString(KEY_TOKEN_SYNC_STATUS, status)
            .apply {
                if (detail != null) putString(KEY_TOKEN_SYNC_DETAIL, detail.take(180))
                if (syncedAtMillis != null && syncedAtMillis > 0L) putLong(KEY_TOKEN_SYNC_AT, syncedAtMillis)
            }
            .apply()
    }

    fun getLastTokenSyncMillis(): Long = prefs.getLong(KEY_TOKEN_SYNC_AT, 0L)
    fun getLastTokenSyncStatus(): String = prefs.getString(KEY_TOKEN_SYNC_STATUS, "idle") ?: "idle"
    fun getLastTokenSyncDetail(): String = prefs.getString(KEY_TOKEN_SYNC_DETAIL, "") ?: ""

    fun toOptOutPayloadJson(): String {
        val p = load()
        return JSONObject().apply {
            put("global_disabled", !p.globalEnabled)
            put("marketing_opt_out", !p.marketingEnabled)
            put("bookings_opt_out", !p.bookingsEnabled)
            put("messages_opt_out", !p.messagesEnabled)
            put("subscriptions_opt_out", !p.subscriptionsEnabled)
            put("support_opt_out", !p.supportEnabled)
            put("alerts_opt_out", !p.alertsEnabled)
            put("quiet_hours_enabled", p.quietHoursEnabled)
            put("quiet_start_hour", p.quietStartHour)
            put("quiet_end_hour", p.quietEndHour)
        }.toString()
    }

    companion object {
        private const val PREFS_NAME = "ofiya_notification_prefs"
        private const val KEY_GLOBAL = "global_enabled"
        private const val KEY_MESSAGES = "messages_enabled"
        private const val KEY_BOOKINGS = "bookings_enabled"
        private const val KEY_SUBSCRIPTIONS = "subscriptions_enabled"
        private const val KEY_SUPPORT = "support_enabled"
        private const val KEY_ALERTS = "alerts_enabled"
        private const val KEY_MARKETING = "marketing_enabled"
        private const val KEY_QUIET_ENABLED = "quiet_hours_enabled"
        private const val KEY_QUIET_START = "quiet_start_hour"
        private const val KEY_QUIET_END = "quiet_end_hour"
        private const val KEY_MARKETING_TS = "marketing_sent_ts"
        private const val KEY_SEEN_IDS = "seen_remote_ids"
        private const val KEY_TOKEN_SYNC_STATUS = "token_sync_status"
        private const val KEY_TOKEN_SYNC_DETAIL = "token_sync_detail"
        private const val KEY_TOKEN_SYNC_AT = "token_sync_at"
    }
}
