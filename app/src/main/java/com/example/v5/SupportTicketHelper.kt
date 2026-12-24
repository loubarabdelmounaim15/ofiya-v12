package com.example.v5

import com.example.model.SupportTicket
import com.example.model.SupportTicketReply
import org.json.JSONArray
import org.json.JSONObject

/**
 * Pure-JVM helpers for support tickets: validation, safe inline encoding of
 * optional photo URLs and reply threads inside Supabase `support_tickets.message`
 * (zero schema migration required), status filtering, and offline queue serialization.
 */
object SupportTicketHelper {

    val CATEGORIES = listOf("technical", "booking", "payments", "account", "abuse", "other")

    const val MIN_SUBJECT_LEN = 3
    const val MAX_SUBJECT_LEN = 120
    const val MIN_MESSAGE_LEN = 8
    const val MAX_MESSAGE_LEN = 2000
    const val MIN_REPLY_LEN = 2
    const val MAX_REPLY_LEN = 1000

    private const val PHOTO_MARKER_PREFIX = "\n[FOTO:"
    private const val REPLIES_MARKER_PREFIX = "\n[HILOS:"

    data class ValidationResult(
        val isValid: Boolean,
        val errorKey: String? = null
    )

    data class DecodedTicketMessage(
        val body: String,
        val photoUrl: String = "",
        val replies: List<SupportTicketReply> = emptyList()
    )

    fun validateTicket(category: String, subject: String, message: String): ValidationResult {
        val cleanCat = category.trim().lowercase()
        if (cleanCat !in CATEGORIES) {
            return ValidationResult(false, "invalid_category")
        }
        val cleanSubject = subject.trim()
        if (cleanSubject.isEmpty()) return ValidationResult(false, "empty_subject")
        if (cleanSubject.length < MIN_SUBJECT_LEN) return ValidationResult(false, "subject_too_short")
        if (cleanSubject.length > MAX_SUBJECT_LEN) return ValidationResult(false, "subject_too_long")

        val cleanMessage = message.trim()
        if (cleanMessage.isEmpty()) return ValidationResult(false, "empty_message")
        if (cleanMessage.length < MIN_MESSAGE_LEN) return ValidationResult(false, "message_too_short")
        if (cleanMessage.length > MAX_MESSAGE_LEN) return ValidationResult(false, "message_too_long")

        return ValidationResult(true)
    }

    fun validateReply(replyText: String): ValidationResult {
        val clean = replyText.trim()
        if (clean.length < MIN_REPLY_LEN) return ValidationResult(false, "empty_reply")
        if (clean.length > MAX_REPLY_LEN) return ValidationResult(false, "reply_too_long")
        return ValidationResult(true)
    }

    fun encodeTicketMessage(
        body: String,
        photoUrl: String = "",
        replies: List<SupportTicketReply> = emptyList()
    ): String {
        val sb = StringBuilder(body.trim())
        val cleanPhoto = photoUrl.trim()
        if (cleanPhoto.isNotBlank() && isSafeHttpOrContentUrl(cleanPhoto)) {
            sb.append(PHOTO_MARKER_PREFIX).append(cleanPhoto).append("]")
        }
        if (replies.isNotEmpty()) {
            val arr = JSONArray()
            replies.forEach { r ->
                arr.put(
                    JSONObject().apply {
                        put("id", r.id)
                        put("author_name", r.authorName)
                        put("author_role", r.authorRole)
                        put("body", r.body)
                        put("created_at_ms", r.createdAtMillis)
                    }
                )
            }
            sb.append(REPLIES_MARKER_PREFIX).append(arr.toString()).append("]")
        }
        return sb.toString()
    }

    fun decodeTicketMessage(raw: String): DecodedTicketMessage {
        if (raw.isBlank()) return DecodedTicketMessage("")
        var working = raw
        var replies = emptyList<SupportTicketReply>()
        var photoUrl = ""

        val repliesIdx = working.indexOf(REPLIES_MARKER_PREFIX)
        if (repliesIdx >= 0) {
            val jsonStart = repliesIdx + REPLIES_MARKER_PREFIX.length
            val jsonEnd = working.lastIndexOf(']')
            if (jsonEnd > jsonStart) {
                val jsonRaw = working.substring(jsonStart, jsonEnd)
                replies = parseRepliesJson(jsonRaw)
                working = working.removeRange(repliesIdx, jsonEnd + 1)
            }
        }

        val photoIdx = working.indexOf(PHOTO_MARKER_PREFIX)
        if (photoIdx >= 0) {
            val urlStart = photoIdx + PHOTO_MARKER_PREFIX.length
            val urlEnd = working.indexOf(']', startIndex = urlStart)
            if (urlEnd > urlStart) {
                photoUrl = working.substring(urlStart, urlEnd).trim()
                working = working.removeRange(photoIdx, urlEnd + 1)
            }
        }

        return DecodedTicketMessage(
            body = working.trim(),
            photoUrl = photoUrl,
            replies = replies
        )
    }

    private fun parseRepliesJson(raw: String): List<SupportTicketReply> {
        return runCatching {
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val body = o.optString("body").trim()
                    if (body.isBlank()) continue
                    add(
                        SupportTicketReply(
                            id = o.optString("id"),
                            authorName = o.optString("author_name", "OfiYa"),
                            authorRole = o.optString("author_role", "user"),
                            body = body,
                            createdAtMillis = o.optLong("created_at_ms", 0L)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun isSafeHttpOrContentUrl(url: String): Boolean {
        val lower = url.lowercase()
        return lower.startsWith("https://") ||
            lower.startsWith("http://") ||
            lower.startsWith("content://")
    }

    fun filterTickets(tickets: List<SupportTicket>, filter: String): List<SupportTicket> {
        return when (filter.lowercase()) {
            "open", "pending" -> tickets.filter { it.status != "resolved" }
            "resolved" -> tickets.filter { it.status == "resolved" }
            else -> tickets
        }
    }

    fun serializeTickets(tickets: List<SupportTicket>): String {
        val arr = JSONArray()
        tickets.forEach { t ->
            arr.put(
                JSONObject().apply {
                    put("id", t.id)
                    put("user_id", t.userId)
                    put("user_name", t.userName)
                    put("user_email", t.userEmail)
                    put("subject", t.subject)
                    put("category", t.category)
                    put("message", t.message)
                    put("status", t.status)
                    put("photo_url", t.photoUrl)
                    put("pending_sync", t.pendingSync)
                    put("created_at_ms", t.createdAtMillis)
                    val repliesArr = JSONArray()
                    t.replies.forEach { r ->
                        repliesArr.put(
                            JSONObject().apply {
                                put("id", r.id)
                                put("author_name", r.authorName)
                                put("author_role", r.authorRole)
                                put("body", r.body)
                                put("created_at_ms", r.createdAtMillis)
                            }
                        )
                    }
                    put("replies", repliesArr)
                }
            )
        }
        return arr.toString()
    }

    fun deserializeTickets(raw: String): List<SupportTicket> = runCatching {
        val arr = JSONArray(raw)
        buildList(arr.length()) {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val repliesArr = o.optJSONArray("replies")
                val replies = if (repliesArr != null) parseRepliesJson(repliesArr.toString()) else emptyList()
                add(
                    SupportTicket(
                        id = o.optString("id"),
                        userId = o.optString("user_id"),
                        userName = o.optString("user_name"),
                        userEmail = o.optString("user_email"),
                        subject = o.optString("subject"),
                        category = o.optString("category", "technical").ifBlank { "technical" },
                        message = o.optString("message"),
                        status = o.optString("status", "open").ifBlank { "open" },
                        photoUrl = o.optString("photo_url"),
                        replies = replies,
                        pendingSync = o.optBoolean("pending_sync", false),
                        createdAtMillis = o.optLong("created_at_ms", 0L)
                    )
                )
            }
        }
    }.getOrDefault(emptyList())
}
