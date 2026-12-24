package com.example.data

import android.content.Context
import android.util.Log
import com.example.model.ChatMessage
import com.example.model.Craftsman
import com.example.model.MessageSendStatus
import com.example.model.SavedSearch
import com.example.model.ServiceRequest
import com.example.model.SupportTicket
import com.example.v5.SupportTicketHelper
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Pure-JVM serialization + local file cache for Craftsmen, ServiceRequests, and ChatMessages.
 * Survives cold restarts offline and powers stale-data indicators with retry.
 */
class OfflineCacheStore(context: Context? = null) {

    private val cacheDir: File? = context?.applicationContext?.filesDir?.let { File(it, "ofiya_cache") }
    private val prefs = context?.applicationContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun saveCraftsmen(craftsmen: List<Craftsman>, timestampMillis: Long = System.currentTimeMillis()) {
        writeText(FILE_CRAFTSMEN, serializeCraftsmen(craftsmen))
        prefs?.edit()?.putLong(KEY_CRAFTSMEN_SYNC_AT, timestampMillis)?.apply()
    }

    fun loadCraftsmen(): List<Craftsman> {
        val raw = readText(FILE_CRAFTSMEN) ?: return emptyList()
        return deserializeCraftsmen(raw)
    }

    fun getCraftsmenLastSyncMillis(): Long = prefs?.getLong(KEY_CRAFTSMEN_SYNC_AT, 0L) ?: 0L

    fun saveRequests(userId: String, requests: List<ServiceRequest>, timestampMillis: Long = System.currentTimeMillis()) {
        if (userId.isBlank()) return
        writeText(requestsFileName(userId), serializeRequests(requests))
        prefs?.edit()?.putLong(KEY_REQUESTS_SYNC_AT, timestampMillis)?.apply()
    }

    fun loadRequests(userId: String): List<ServiceRequest> {
        if (userId.isBlank()) return emptyList()
        val raw = readText(requestsFileName(userId)) ?: return emptyList()
        return deserializeRequests(raw)
    }

    fun saveMessages(userId: String, messages: List<ChatMessage>) {
        if (userId.isBlank()) return
        val bounded = messages.sortedByDescending { it.timestampMillis }.take(MAX_CACHED_MESSAGES)
        writeText(messagesFileName(userId), serializeMessages(bounded))
    }

    fun loadMessages(userId: String): List<ChatMessage> {
        if (userId.isBlank()) return emptyList()
        val raw = readText(messagesFileName(userId)) ?: return emptyList()
        return deserializeMessages(raw)
    }

    fun saveSupportTickets(userId: String, tickets: List<SupportTicket>) {
        if (userId.isBlank()) return
        writeText(ticketsFileName(userId), SupportTicketHelper.serializeTickets(tickets))
    }

    fun loadSupportTickets(userId: String): List<SupportTicket> {
        if (userId.isBlank()) return emptyList()
        val raw = readText(ticketsFileName(userId)) ?: return emptyList()
        return SupportTicketHelper.deserializeTickets(raw)
    }

    fun savePendingSupportTickets(userId: String, tickets: List<SupportTicket>) {
        if (userId.isBlank()) return
        writeText(pendingTicketsFileName(userId), SupportTicketHelper.serializeTickets(tickets))
    }

    fun loadPendingSupportTickets(userId: String): List<SupportTicket> {
        if (userId.isBlank()) return emptyList()
        val raw = readText(pendingTicketsFileName(userId)) ?: return emptyList()
        return SupportTicketHelper.deserializeTickets(raw)
    }

    fun clearUserScopedCaches(userId: String?) {
        if (!userId.isNullOrBlank()) {
            runCatching { cacheDir?.let { File(it, requestsFileName(userId)).delete() } }
            runCatching { cacheDir?.let { File(it, messagesFileName(userId)).delete() } }
            runCatching { cacheDir?.let { File(it, ticketsFileName(userId)).delete() } }
            runCatching { cacheDir?.let { File(it, pendingTicketsFileName(userId)).delete() } }
        }
        prefs?.edit()?.remove(KEY_REQUESTS_SYNC_AT)?.apply()
    }

    fun isSearchAlertEnabled(searchId: String): Boolean {
        if (searchId.isBlank()) return false
        return prefs?.getBoolean("$KEY_SEARCH_ALERT_PREFIX$searchId", false) ?: false
    }

    fun setSearchAlertEnabled(searchId: String, enabled: Boolean) {
        if (searchId.isBlank()) return
        prefs?.edit()?.putBoolean("$KEY_SEARCH_ALERT_PREFIX$searchId", enabled)?.apply()
    }

    private fun requestsFileName(userId: String): String =
        "requests_${userId.replace(Regex("[^a-zA-Z0-9_-]"), "_")}.json"

    private fun messagesFileName(userId: String): String =
        "messages_${userId.replace(Regex("[^a-zA-Z0-9_-]"), "_")}.json"

    private fun ticketsFileName(userId: String): String =
        "support_tickets_${userId.replace(Regex("[^a-zA-Z0-9_-]"), "_")}.json"

    private fun pendingTicketsFileName(userId: String): String =
        "support_pending_${userId.replace(Regex("[^a-zA-Z0-9_-]"), "_")}.json"

    private fun writeText(fileName: String, content: String) {
        val dir = cacheDir ?: return
        runCatching {
            if (!dir.exists()) dir.mkdirs()
            File(dir, fileName).writeText(content, Charsets.UTF_8)
        }.onFailure { e ->
            Log.w("OfflineCacheStore", "writeText failed ($fileName): ${e.message}")
        }
    }

    private fun readText(fileName: String): String? {
        val dir = cacheDir ?: return null
        return runCatching {
            val file = File(dir, fileName)
            if (file.exists() && file.isFile) file.readText(Charsets.UTF_8) else null
        }.getOrNull()
    }

    companion object {
        private const val FILE_CRAFTSMEN = "craftsmen.json"
        private const val PREFS_NAME = "ofiya_offline_cache_prefs"
        private const val KEY_CRAFTSMEN_SYNC_AT = "craftsmen_last_sync_ms"
        private const val KEY_REQUESTS_SYNC_AT = "requests_last_sync_ms"
        private const val KEY_SEARCH_ALERT_PREFIX = "saved_search_alert_"
        private const val MAX_CACHED_MESSAGES = 200
        const val DEFAULT_STALE_TTL_MILLIS: Long = 15L * 60L * 1000L

        fun isCacheStale(
            lastSyncMillis: Long,
            nowMillis: Long = System.currentTimeMillis(),
            ttlMillis: Long = DEFAULT_STALE_TTL_MILLIS
        ): Boolean {
            if (lastSyncMillis <= 0L) return true
            return (nowMillis - lastSyncMillis) > ttlMillis
        }

        fun countMatchingCraftsmen(
            savedSearch: SavedSearch,
            craftsmen: List<Craftsman>,
            languageCode: String = "es"
        ): Int {
            val active = craftsmen.filter { it.isProAccessAllowed() }
            if (active.isEmpty()) return 0
            val rawQuery = savedSearch.query.trim().ifBlank { savedSearch.trade.trim() }
            val matchedBaseCrafts = if (rawQuery.isBlank()) {
                emptySet()
            } else {
                TradeCatalog.search(rawQuery, languageCode)
                    .map { it.baseCraftType.id.lowercase() }
                    .toSet()
            }
            val cityFilter = savedSearch.city.trim()
            return active.count { c ->
                val matchesCity = cityFilter.isBlank() || c.city.equals(cityFilter, ignoreCase = true)
                val matchesTradeOrQuery = rawQuery.isBlank() ||
                    c.name.contains(rawQuery, ignoreCase = true) ||
                    c.craft.contains(rawQuery, ignoreCase = true) ||
                    matchedBaseCrafts.contains(c.craft.lowercase())
                val matchesPrice = savedSearch.maxPrice <= 0.0 || c.pricePerHour <= savedSearch.maxPrice
                matchesCity && matchesTradeOrQuery && matchesPrice
            }
        }

        fun serializeCraftsmen(list: List<Craftsman>): String {
            val arr = JSONArray()
            list.forEach { c ->
                arr.put(
                    JSONObject().apply {
                        put("id", c.id)
                        put("user_id", c.userId)
                        put("name", c.name)
                        put("craft", c.craft)
                        put("bio", c.bio)
                        put("city", c.city)
                        put("province", c.province)
                        put("postal_code", c.postalCode)
                        put("address", c.address)
                        put("latitude", c.latitude)
                        put("longitude", c.longitude)
                        put("rating", c.rating)
                        put("review_count", c.reviewCount)
                        put("price_per_hour", c.pricePerHour)
                        put("verified", c.verified)
                        put("availability", c.availability)
                        put("years_experience", c.yearsExperience)
                        put("phone", c.phone)
                        put("portfolio_images", JSONArray(c.portfolioImages))
                        put("service_radius_km", c.serviceRadiusKm)
                        put("has_active_subscription", c.hasActiveSubscription)
                        put("subscription_status", c.subscriptionStatus)
                        put("trial_started_at_ms", c.trialStartedAtMillis)
                        put("trial_ends_at_ms", c.trialEndsAtMillis)
                        put("trial_used", c.trialUsed)
                        put("trial_days_remaining", c.trialDaysRemaining)
                        put("iban", c.iban)
                        put("created_at_ms", c.createdAtMillis)
                    }
                )
            }
            return arr.toString()
        }

        fun deserializeCraftsmen(raw: String): List<Craftsman> = runCatching {
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val portfolioArr = o.optJSONArray("portfolio_images")
                    val portfolio = buildList {
                        if (portfolioArr != null) {
                            for (j in 0 until portfolioArr.length()) {
                                val u = portfolioArr.optString(j)
                                if (u.isNotBlank()) add(u)
                            }
                        }
                    }
                    add(
                        Craftsman(
                            id = o.optString("id"),
                            userId = o.optString("user_id"),
                            name = o.optString("name"),
                            craft = o.optString("craft", "plumber"),
                            bio = o.optString("bio"),
                            city = o.optString("city", "Madrid"),
                            province = o.optString("province", "Madrid"),
                            postalCode = o.optString("postal_code", "28001"),
                            address = o.optString("address"),
                            latitude = o.optDouble("latitude", 40.4168),
                            longitude = o.optDouble("longitude", -3.7038),
                            rating = o.optDouble("rating", 5.0),
                            reviewCount = o.optInt("review_count", 0),
                            pricePerHour = o.optDouble("price_per_hour", 35.0),
                            verified = o.optBoolean("verified", false),
                            availability = o.optString("availability", "available"),
                            yearsExperience = o.optInt("years_experience", 1),
                            phone = o.optString("phone"),
                            portfolioImages = portfolio,
                            serviceRadiusKm = o.optDouble("service_radius_km", 35.0),
                            hasActiveSubscription = o.optBoolean("has_active_subscription", true),
                            subscriptionStatus = o.optString("subscription_status", "trial"),
                            trialStartedAtMillis = o.optLong("trial_started_at_ms", 0L),
                            trialEndsAtMillis = o.optLong("trial_ends_at_ms", 0L),
                            trialUsed = o.optBoolean("trial_used", true),
                            trialDaysRemaining = o.optInt("trial_days_remaining", 14),
                            iban = o.optString("iban", ""),
                            createdAtMillis = o.optLong("created_at_ms", 0L)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())

        fun serializeRequests(list: List<ServiceRequest>): String {
            val arr = JSONArray()
            list.forEach { r ->
                arr.put(
                    JSONObject().apply {
                        put("id", r.id)
                        put("client_id", r.clientId)
                        put("client_name", r.clientName)
                        put("client_phone", r.clientPhone)
                        put("craftsman_id", r.craftsmanId)
                        put("craftsman_name", r.craftsmanName)
                        put("craft", r.craft)
                        put("title", r.title)
                        put("description", r.description)
                        put("photo_uris", JSONArray(r.photoUris))
                        put("city", r.city)
                        put("postal_code", r.postalCode)
                        put("address", r.address)
                        put("preferred_date", r.preferredDate)
                        put("preferred_time", r.preferredTime)
                        put("urgency", r.urgency)
                        put("status", r.status)
                        put("completion_code", r.completionCode)
                        put("estimated_price", r.estimatedPrice)
                        put("created_at_ms", r.createdAtMillis)
                    }
                )
            }
            return arr.toString()
        }

        fun deserializeRequests(raw: String): List<ServiceRequest> = runCatching {
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val photosArr = o.optJSONArray("photo_uris")
                    val photos = buildList {
                        if (photosArr != null) {
                            for (j in 0 until photosArr.length()) {
                                val u = photosArr.optString(j)
                                if (u.isNotBlank()) add(u)
                            }
                        }
                    }
                    add(
                        ServiceRequest(
                            id = o.optString("id"),
                            clientId = o.optString("client_id"),
                            clientName = o.optString("client_name"),
                            clientPhone = o.optString("client_phone"),
                            craftsmanId = o.optString("craftsman_id"),
                            craftsmanName = o.optString("craftsman_name"),
                            craft = o.optString("craft", "plumber"),
                            title = o.optString("title"),
                            description = o.optString("description"),
                            photoUris = photos,
                            city = o.optString("city", "Madrid"),
                            postalCode = o.optString("postal_code", "28001"),
                            address = o.optString("address"),
                            preferredDate = o.optString("preferred_date"),
                            preferredTime = o.optString("preferred_time"),
                            urgency = o.optString("urgency", "normal"),
                            status = o.optString("status", "pending"),
                            completionCode = o.optString("completion_code"),
                            estimatedPrice = o.optDouble("estimated_price", 70.0),
                            createdAtMillis = o.optLong("created_at_ms", 0L)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())

        fun serializeMessages(list: List<ChatMessage>): String {
            val arr = JSONArray()
            list.forEach { m ->
                arr.put(
                    JSONObject().apply {
                        put("id", m.id)
                        put("request_id", m.requestId)
                        put("sender_id", m.senderId)
                        put("receiver_id", m.receiverId)
                        put("sender_name", m.senderName)
                        put("text", m.text)
                        put("attachment_url", m.attachmentUrl)
                        put("attachment_name", m.attachmentName)
                        put("timestamp_ms", m.timestampMillis)
                        put("is_read", m.isRead)
                        put("send_status", m.sendStatus.name)
                    }
                )
            }
            return arr.toString()
        }

        fun deserializeMessages(raw: String): List<ChatMessage> = runCatching {
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val statusName = o.optString("send_status", MessageSendStatus.SENT.name)
                    val sendStatus = runCatching { MessageSendStatus.valueOf(statusName) }
                        .getOrDefault(MessageSendStatus.SENT)
                    add(
                        ChatMessage(
                            id = o.optString("id"),
                            requestId = o.optString("request_id"),
                            senderId = o.optString("sender_id"),
                            receiverId = o.optString("receiver_id"),
                            senderName = o.optString("sender_name"),
                            text = o.optString("text"),
                            attachmentUrl = o.optString("attachment_url"),
                            attachmentName = o.optString("attachment_name"),
                            timestampMillis = o.optLong("timestamp_ms", 0L),
                            isRead = o.optBoolean("is_read", false),
                            sendStatus = sendStatus
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}
