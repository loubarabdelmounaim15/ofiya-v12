package com.example.data

import com.example.model.AdminAppVersionEntry
import com.example.model.AdminAuditLog
import com.example.model.AdminSubscriptionEntry
import com.example.model.DisputeItem
import com.example.model.ErrorReportEntry
import com.example.model.MaintenanceReminder
import com.example.model.PartnerInfo
import com.example.model.PaymentDetails
import com.example.model.PrivacyRequestItem
import com.example.model.ProJobDiaryEntry
import com.example.model.ProQuoteTemplate
import com.example.model.PromoCodeInfo
import com.example.model.PushCampaign
import com.example.model.ReferralInfo
import com.example.model.SavedSearch
import com.example.model.SeasonalCampaign
import com.example.model.SuccessStory
import com.example.model.VerificationSubmission
import com.example.supabase.SupabaseClient
import com.example.supabase.SupabaseConfig
import com.example.supabase.SupabaseHttpResult
import com.example.v5.ErrorReporter
import org.json.JSONArray
import org.json.JSONObject

/**
 * Result wrapper distinguishing real loaded rows (including empty list) from network/RLS errors.
 * Never fabricates mock data.
 */
sealed class V23Result<out T> {
    data class Ok<T>(val data: T) : V23Result<T>()
    data class Err(val message: String, val statusCode: Int = 0) : V23Result<Nothing>()
}

/**
 * Real PostgREST client for the extended OfiYa V2.3/V5 tables in Supabase project knmbcwufwrbholirzlxa.
 */
class SupabaseV23Client(
    private val client: SupabaseClient
) {
    /**
     * Reports technical details to ErrorReporter (scrubbed) and returns a safe, localized-ready
     * error reference without leaking raw server text to UI users.
     */
    private fun reportErr(res: SupabaseHttpResult, code: String): V23Result.Err {
        val ref = ErrorReporter.reportAsync(
            kind = "v23_http",
            errorCode = code,
            exceptionType = "HTTP_${res.statusCode}",
            message = res.errorMessage ?: "HTTP ${res.statusCode}",
            screen = "v23"
        )
        return V23Result.Err("Ref. $ref", res.statusCode)
    }

    private fun parseArray(body: String?): JSONArray =
        if (body.isNullOrBlank()) JSONArray() else runCatching { JSONArray(body) }.getOrDefault(JSONArray())

    private fun JSONObject.optClean(key: String, fallback: String = ""): String {
        if (!has(key) || isNull(key)) return fallback
        val value = optString(key, fallback)
        return if (value == "null") fallback else value
    }

    private fun JSONObject.optFiniteDouble(key: String, fallback: Double = 0.0): Double {
        if (!has(key) || isNull(key)) return fallback
        return optDouble(key, fallback).takeIf { it.isFinite() } ?: fallback
    }

    private fun <T> mapRows(
        body: String?,
        mapper: (JSONObject) -> T
    ): List<T> {
        val arr = parseArray(body)
        return buildList(arr.length()) {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                add(mapper(obj))
            }
        }
    }

    // --- Customer V2.3 ---

    suspend fun fetchSavedSearches(): V23Result<List<SavedSearch>> {
        val res = client.getResult(SupabaseConfig.Tables.SAVED_SEARCHES, "select=*&limit=50", requireAuth = true)
        if (!res.isSuccess) return reportErr(res, "ERR_V23_HTTP_${res.statusCode}")
        return V23Result.Ok(mapRows(res.body) { o ->
            SavedSearch(
                id = o.optClean("id"),
                userId = o.optClean("user_id"),
                query = o.optClean("query").ifBlank { o.optClean("search_query") },
                trade = o.optClean("trade").ifBlank { o.optClean("craft") },
                city = o.optClean("city"),
                maxPrice = o.optFiniteDouble("max_price", 0.0),
                createdAt = o.optClean("created_at")
            )
        })
    }

    suspend fun createSavedSearch(userId: String, query: String, trade: String, city: String): V23Result<Unit> {
        val payload = JSONObject().apply {
            put("user_id", userId)
            put("query", query.trim())
            put("trade", trade.trim())
            put("city", city.trim())
        }.toString()
        val res = client.postResult(SupabaseConfig.Tables.SAVED_SEARCHES, payload, requireAuth = true)
        return if (res.isSuccess) V23Result.Ok(Unit)
        else reportErr(res, "ERR_V23_HTTP_${res.statusCode}")
    }

    suspend fun deleteSavedSearch(id: String): V23Result<Unit> {
        if (id.isBlank()) return V23Result.Err("ID", 400)
        val res = client.deleteResult(SupabaseConfig.Tables.SAVED_SEARCHES, "id=eq.$id", requireAuth = true)
        return if (res.isSuccess) V23Result.Ok(Unit)
        else reportErr(res, "ERR_V23_HTTP_${res.statusCode}")
    }

    suspend fun fetchMaintenanceReminders(): V23Result<List<MaintenanceReminder>> {
        val res = client.getResult(SupabaseConfig.Tables.MAINTENANCE_REMINDERS, "select=*&limit=50", requireAuth = true)
        if (!res.isSuccess) return reportErr(res, "ERR_V23_HTTP_${res.statusCode}")
        return V23Result.Ok(mapRows(res.body) { o ->
            MaintenanceReminder(
                id = o.optClean("id"),
                userId = o.optClean("user_id"),
                title = o.optClean("title"),
                trade = o.optClean("trade"),
                dueDate = o.optClean("due_date"),
                notes = o.optClean("notes"),
                completed = o.optBoolean("completed", false)
            )
        })
    }

    suspend fun createMaintenanceReminder(userId: String, title: String, trade: String, dueDate: String, notes: String): V23Result<Unit> {
        val payload = JSONObject().apply {
            put("user_id", userId)
            put("title", title.trim())
            put("trade", trade.trim())
            put("due_date", dueDate.trim())
            put("notes", notes.trim())
            put("completed", false)
        }.toString()
        val res = client.postResult(SupabaseConfig.Tables.MAINTENANCE_REMINDERS, payload, requireAuth = true)
        return if (res.isSuccess) V23Result.Ok(Unit)
        else reportErr(res, "ERR_V23_HTTP_${res.statusCode}")
    }

    suspend fun toggleMaintenanceReminder(id: String, completed: Boolean): V23Result<Unit> {
        if (id.isBlank()) return V23Result.Err("ID", 400)
        val payload = JSONObject().apply { put("completed", completed) }.toString()
        val res = client.patchResult(SupabaseConfig.Tables.MAINTENANCE_REMINDERS, "id=eq.$id", payload, requireAuth = true)
        return if (res.isSuccess) V23Result.Ok(Unit)
        else reportErr(res, "ERR_V23_HTTP_${res.statusCode}")
    }

    suspend fun deleteMaintenanceReminder(id: String): V23Result<Unit> {
        if (id.isBlank()) return V23Result.Err("ID", 400)
        val res = client.deleteResult(SupabaseConfig.Tables.MAINTENANCE_REMINDERS, "id=eq.$id", requireAuth = true)
        return if (res.isSuccess) V23Result.Ok(Unit)
        else reportErr(res, "ERR_V23_HTTP_${res.statusCode}")
    }

    suspend fun fetchSuccessStories(): V23Result<List<SuccessStory>> {
        val res = client.getResult(SupabaseConfig.Tables.SUCCESS_STORIES, "select=*&limit=30", requireAuth = false)
        if (!res.isSuccess) return reportErr(res, "ERR_V23_HTTP_${res.statusCode}")
        return V23Result.Ok(mapRows(res.body) { o ->
            SuccessStory(
                id = o.optClean("id"),
                title = o.optClean("title"),
                city = o.optClean("city"),
                summary = o.optClean("summary").ifBlank { o.optClean("story") },
                rating = o.optFiniteDouble("rating", 5.0)
            )
        })
    }

    suspend fun submitPrivacyRequest(userId: String, requestType: String, details: String): V23Result<Unit> {
        val payload = JSONObject().apply {
            put("user_id", userId)
            put("request_type", requestType)
            put("details", details.trim())
            put("status", "pending")
        }.toString()
        val res = client.postResult(SupabaseConfig.Tables.PRIVACY_REQUESTS, payload, requireAuth = true)
        return if (res.isSuccess) V23Result.Ok(Unit)
        else reportErr(res, "ERR_V23_HTTP_${res.statusCode}")
    }

    // --- Pro V2.3 ---

    suspend fun fetchJobDiary(): V23Result<List<ProJobDiaryEntry>> {
        val res = client.getResult(SupabaseConfig.Tables.PRO_JOB_DIARY, "select=*&limit=50", requireAuth = true)
        if (!res.isSuccess) return reportErr(res, "ERR_V23_HTTP_${res.statusCode}")
        return V23Result.Ok(mapRows(res.body) { o ->
            ProJobDiaryEntry(
                id = o.optClean("id"),
                proId = o.optClean("pro_id").ifBlank { o.optClean("professional_id") },
                requestId = o.optClean("request_id"),
                title = o.optClean("title"),
                notes = o.optClean("notes"),
                hoursLogged = o.optFiniteDouble("hours_logged", 0.0),
                materialCostEur = o.optFiniteDouble("material_cost_eur", 0.0),
                createdAt = o.optClean("created_at")
            )
        })
    }

    suspend fun createJobDiaryEntry(proId: String, title: String, notes: String, hours: Double, materialCost: Double): V23Result<Unit> {
        val payload = JSONObject().apply {
            put("pro_id", proId)
            put("title", title.trim())
            put("notes", notes.trim())
            put("hours_logged", hours)
            put("material_cost_eur", materialCost)
        }.toString()
        val res = client.postResult(SupabaseConfig.Tables.PRO_JOB_DIARY, payload, requireAuth = true)
        return if (res.isSuccess) V23Result.Ok(Unit)
        else reportErr(res, "ERR_V23_HTTP_${res.statusCode}")
    }

    suspend fun deleteJobDiaryEntry(id: String): V23Result<Unit> {
        if (id.isBlank()) return V23Result.Err("ID", 400)
        val res = client.deleteResult(SupabaseConfig.Tables.PRO_JOB_DIARY, "id=eq.$id", requireAuth = true)
        return if (res.isSuccess) V23Result.Ok(Unit)
        else reportErr(res, "ERR_V23_HTTP_${res.statusCode}")
    }

    suspend fun fetchQuoteTemplates(): V23Result<List<ProQuoteTemplate>> {
        val res = client.getResult(SupabaseConfig.Tables.PRO_QUOTE_TEMPLATES, "select=*&limit=50", requireAuth = true)
        if (!res.isSuccess) return reportErr(res, "ERR_V23_HTTP_${res.statusCode}")
        return V23Result.Ok(mapRows(res.body) { o ->
            ProQuoteTemplate(
                id = o.optClean("id"),
                proId = o.optClean("pro_id").ifBlank { o.optClean("professional_id") },
                title = o.optClean("title"),
                description = o.optClean("description"),
                basePriceEur = o.optFiniteDouble("base_price_eur", o.optFiniteDouble("base_price", 0.0)),
                vatPercent = o.optInt("vat_percent", 21)
            )
        })
    }

    suspend fun createQuoteTemplate(proId: String, title: String, description: String, basePrice: Double, vatPercent: Int): V23Result<Unit> {
        val payload = JSONObject().apply {
            put("pro_id", proId)
            put("title", title.trim())
            put("description", description.trim())
            put("base_price_eur", basePrice)
            put("vat_percent", vatPercent)
        }.toString()
        val res = client.postResult(SupabaseConfig.Tables.PRO_QUOTE_TEMPLATES, payload, requireAuth = true)
        return if (res.isSuccess) V23Result.Ok(Unit)
        else reportErr(res, "ERR_V23_HTTP_${res.statusCode}")
    }

    suspend fun deleteQuoteTemplate(id: String): V23Result<Unit> {
        if (id.isBlank()) return V23Result.Err("ID", 400)
        val res = client.deleteResult(SupabaseConfig.Tables.PRO_QUOTE_TEMPLATES, "id=eq.$id", requireAuth = true)
        return if (res.isSuccess) V23Result.Ok(Unit)
        else reportErr(res, "ERR_V23_HTTP_${res.statusCode}")
    }

    suspend fun fetchReferrals(): V23Result<List<ReferralInfo>> {
        val res = client.getResult(SupabaseConfig.Tables.REFERRALS, "select=*&limit=50", requireAuth = true)
        if (!res.isSuccess) return reportErr(res, "ERR_V23_HTTP_${res.statusCode}")
        return V23Result.Ok(mapRows(res.body) { o ->
            ReferralInfo(
                id = o.optClean("id"),
                referrerId = o.optClean("referrer_id"),
                code = o.optClean("code"),
                referredEmail = o.optClean("referred_email"),
                status = o.optClean("status", "pending"),
                rewardEur = o.optFiniteDouble("reward_eur", 3.0)
            )
        })
    }

    suspend fun createReferral(referrerId: String, code: String, referredEmail: String): V23Result<Unit> {
        val cleanCode = code.trim().uppercase()
        val cleanEmail = referredEmail.trim().lowercase()
        if (referrerId.isBlank() || cleanCode.isBlank() || cleanEmail.isBlank()) {
            return V23Result.Err("CAMPOS", 400)
        }
        val payload = JSONObject().apply {
            put("referrer_id", referrerId)
            put("code", cleanCode)
            put("referred_email", cleanEmail)
            put("status", "pending")
            put("reward_eur", 3.0)
        }.toString()
        val res = client.postResult(SupabaseConfig.Tables.REFERRALS, payload, requireAuth = true)
        return if (res.isSuccess) V23Result.Ok(Unit)
        else reportErr(res, "ERR_V23_HTTP_${res.statusCode}")
    }

    suspend fun fetchPromoCodes(): V23Result<List<PromoCodeInfo>> {
        val res = client.getResult(SupabaseConfig.Tables.PROMO_CODES, "select=*&limit=30", requireAuth = false)
        if (!res.isSuccess) return reportErr(res, "ERR_V23_HTTP_${res.statusCode}")
        return V23Result.Ok(mapRows(res.body) { o ->
            PromoCodeInfo(
                id = o.optClean("id"),
                code = o.optClean("code"),
                discountLabel = o.optClean("discount_label").ifBlank { o.optClean("description") },
                active = o.optBoolean("active", true)
            )
        })
    }

    suspend fun fetchSeasonalCampaigns(): V23Result<List<SeasonalCampaign>> {
        val res = client.getResult(SupabaseConfig.Tables.SEASONAL_CAMPAIGNS, "select=*&limit=20", requireAuth = false)
        if (!res.isSuccess) return reportErr(res, "ERR_V23_HTTP_${res.statusCode}")
        return V23Result.Ok(mapRows(res.body) { o ->
            SeasonalCampaign(
                id = o.optClean("id"),
                title = o.optClean("title"),
                description = o.optClean("description"),
                season = o.optClean("season"),
                active = o.optBoolean("active", true)
            )
        })
    }

    suspend fun submitVerification(userId: String, docType: String, docNumber: String): V23Result<Unit> {
        val payload = JSONObject().apply {
            put("user_id", userId)
            put("document_type", docType.trim())
            put("document_number", docNumber.trim().uppercase())
            put("status", "pending")
        }.toString()
        val res = client.postResult(SupabaseConfig.Tables.VERIFICATION_SUBMISSIONS, payload, requireAuth = true)
        return if (res.isSuccess) V23Result.Ok(Unit)
        else reportErr(res, "ERR_V23_HTTP_${res.statusCode}")
    }

    // --- Admin V2.3 ---

    suspend fun fetchDisputes(): V23Result<List<DisputeItem>> {
        val res = client.getResult(SupabaseConfig.Tables.DISPUTES, "select=*&limit=50", requireAuth = true)
        if (!res.isSuccess) return reportErr(res, "ERR_V23_HTTP_${res.statusCode}")
        return V23Result.Ok(mapRows(res.body) { o ->
            DisputeItem(
                id = o.optClean("id"),
                requestId = o.optClean("request_id"),
                reason = o.optClean("reason"),
                status = o.optClean("status", "open"),
                details = o.optClean("details"),
                createdAt = o.optClean("created_at")
            )
        })
    }

    suspend fun createDispute(
        requestId: String,
        userId: String,
        reason: String,
        details: String
    ): V23Result<Unit> {
        val cleanReason = reason.trim()
        val cleanDetails = details.trim()
        if (requestId.isBlank() || cleanReason.isBlank()) {
            return V23Result.Err("CAMPOS", 400)
        }
        val payload = JSONObject().apply {
            put("request_id", requestId)
            if (userId.isNotBlank()) put("reporter_id", userId)
            put("reason", cleanReason)
            put("details", cleanDetails)
            put("status", "open")
        }.toString()
        var res = client.postResult(SupabaseConfig.Tables.DISPUTES, payload, requireAuth = true)
        if (!res.isSuccess && res.statusCode == 400) {
            val minimal = JSONObject().apply {
                put("request_id", requestId)
                put("reason", cleanReason)
                put("details", cleanDetails)
                put("status", "open")
            }.toString()
            res = client.postResult(SupabaseConfig.Tables.DISPUTES, minimal, requireAuth = true)
        }
        return if (res.isSuccess) V23Result.Ok(Unit)
        else reportErr(res, "ERR_V23_HTTP_${res.statusCode}")
    }

    suspend fun fetchPrivacyRequests(): V23Result<List<PrivacyRequestItem>> {
        val res = client.getResult(SupabaseConfig.Tables.PRIVACY_REQUESTS, "select=*&limit=50", requireAuth = true)
        if (!res.isSuccess) return reportErr(res, "ERR_V23_HTTP_${res.statusCode}")
        return V23Result.Ok(mapRows(res.body) { o ->
            PrivacyRequestItem(
                id = o.optClean("id"),
                userId = o.optClean("user_id"),
                requestType = o.optClean("request_type", "export"),
                details = o.optClean("details"),
                status = o.optClean("status", "pending"),
                createdAt = o.optClean("created_at")
            )
        })
    }

    suspend fun fetchVerificationSubmissions(): V23Result<List<VerificationSubmission>> {
        val res = client.getResult(SupabaseConfig.Tables.VERIFICATION_SUBMISSIONS, "select=*&limit=50", requireAuth = true)
        if (!res.isSuccess) return reportErr(res, "ERR_V23_HTTP_${res.statusCode}")
        return V23Result.Ok(mapRows(res.body) { o ->
            VerificationSubmission(
                id = o.optClean("id"),
                userId = o.optClean("user_id"),
                documentType = o.optClean("document_type", "DNI"),
                documentNumber = o.optClean("document_number"),
                status = o.optClean("status", "pending"),
                submittedAt = o.optClean("created_at")
            )
        })
    }

    suspend fun fetchPushCampaigns(): V23Result<List<PushCampaign>> {
        val res = client.getResult(SupabaseConfig.Tables.PUSH_CAMPAIGNS, "select=*&order=created_at.desc&limit=50", requireAuth = true)
        if (!res.isSuccess) return reportErr(res, "ERR_V23_HTTP_${res.statusCode}")
        return V23Result.Ok(mapRows(res.body) { o ->
            PushCampaign(
                id = o.optClean("id"),
                title = o.optClean("title").ifBlank { o.optClean("title_es") },
                body = o.optClean("body").ifBlank { o.optClean("body_es") },
                audience = o.optClean("audience", "all"),
                status = o.optClean("status", "draft"),
                createdAt = o.optClean("created_at"),
                titleEs = o.optClean("title_es").ifBlank { o.optClean("title") },
                titleCa = o.optClean("title_ca"),
                titleEn = o.optClean("title_en"),
                titleFr = o.optClean("title_fr"),
                bodyEs = o.optClean("body_es").ifBlank { o.optClean("body") },
                bodyCa = o.optClean("body_ca"),
                bodyEn = o.optClean("body_en"),
                bodyFr = o.optClean("body_fr"),
                targetCity = o.optClean("target_city"),
                targetTrade = o.optClean("target_trade"),
                scheduledAt = o.optClean("scheduled_at"),
                deepLink = o.optClean("deep_link"),
                notificationType = o.optClean("notification_type", "marketing")
            )
        })
    }

    suspend fun createPushCampaign(
        title: String,
        body: String,
        audience: String,
        titleEs: String = title,
        titleCa: String = "",
        titleEn: String = "",
        titleFr: String = "",
        bodyEs: String = body,
        bodyCa: String = "",
        bodyEn: String = "",
        bodyFr: String = "",
        targetCity: String = "",
        targetTrade: String = "",
        scheduledAt: String = "",
        deepLink: String = "",
        notificationType: String = "marketing",
        sendNow: Boolean = false,
        actorId: String = ""
    ): V23Result<String> {
        val status = when {
            sendNow -> "sending"
            scheduledAt.isNotBlank() -> "scheduled"
            else -> "draft"
        }
        val richPayload = JSONObject().apply {
            put("title", title.trim())
            put("body", body.trim())
            put("audience", audience)
            put("status", status)
            put("title_es", titleEs.trim().ifBlank { title.trim() })
            if (titleCa.isNotBlank()) put("title_ca", titleCa.trim())
            if (titleEn.isNotBlank()) put("title_en", titleEn.trim())
            if (titleFr.isNotBlank()) put("title_fr", titleFr.trim())
            put("body_es", bodyEs.trim().ifBlank { body.trim() })
            if (bodyCa.isNotBlank()) put("body_ca", bodyCa.trim())
            if (bodyEn.isNotBlank()) put("body_en", bodyEn.trim())
            if (bodyFr.isNotBlank()) put("body_fr", bodyFr.trim())
            if (targetCity.isNotBlank()) put("target_city", targetCity.trim())
            if (targetTrade.isNotBlank()) put("target_trade", targetTrade.trim())
            if (scheduledAt.isNotBlank()) put("scheduled_at", scheduledAt.trim())
            if (deepLink.isNotBlank()) put("deep_link", deepLink.trim())
            if (notificationType.isNotBlank()) put("notification_type", notificationType.trim())
        }.toString()

        var res = client.postResult(SupabaseConfig.Tables.PUSH_CAMPAIGNS, richPayload, requireAuth = true)
        if (!res.isSuccess && res.statusCode == 400) {
            val minimalPayload = JSONObject().apply {
                put("title", title.trim())
                put("body", body.trim())
                put("audience", audience)
                put("status", if (sendNow) "queued" else "draft")
            }.toString()
            res = client.postResult(SupabaseConfig.Tables.PUSH_CAMPAIGNS, minimalPayload, requireAuth = true)
        }
        if (!res.isSuccess) {
            return reportErr(res, "ERR_V23_HTTP_${res.statusCode}")
        }

        val createdId = runCatching { JSONArray(res.body.orEmpty()).optJSONObject(0)?.optString("id") }.getOrNull().orEmpty()
        if (sendNow) {
            val pushPayload = JSONObject().apply {
                put("type", notificationType.ifBlank { "marketing" })
                put("audience", audience)
                if (targetCity.isNotBlank()) put("city", targetCity.trim())
                if (targetTrade.isNotBlank()) put("trade", targetTrade.trim())
                put("title", title.trim())
                put("body", body.trim())
                put("title_es", titleEs.trim().ifBlank { title.trim() })
                if (titleCa.isNotBlank()) put("title_ca", titleCa.trim())
                if (titleEn.isNotBlank()) put("title_en", titleEn.trim())
                if (titleFr.isNotBlank()) put("title_fr", titleFr.trim())
                put("body_es", bodyEs.trim().ifBlank { body.trim() })
                if (bodyCa.isNotBlank()) put("body_ca", bodyCa.trim())
                if (bodyEn.isNotBlank()) put("body_en", bodyEn.trim())
                if (bodyFr.isNotBlank()) put("body_fr", bodyFr.trim())
                if (deepLink.isNotBlank()) put("deepLink", deepLink.trim())
            }.toString()
            val edgeRes = client.invokeEdgeFunctionResult(SupabaseOfiYaRepository.CANONICAL_PUSH_FUNCTION, pushPayload, requireAuth = true)
            val nextStatus = if (edgeRes.isSuccess) "sent" else "queued"
            if (createdId.isNotBlank()) {
                updatePushCampaignStatus(createdId, nextStatus)
            }
            if (actorId.isNotBlank()) {
                createAuditLog(actorId, "dispatch_push_campaign", SupabaseConfig.Tables.PUSH_CAMPAIGNS, "$audience:$nextStatus")
            }
            return if (edgeRes.isSuccess) {
                val sent = runCatching { JSONObject(edgeRes.body.orEmpty()).optInt("sent", 0) }.getOrDefault(0)
                V23Result.Ok("sent:$sent")
            } else {
                V23Result.Ok("queued:${edgeRes.statusCode}")
            }
        }
        if (actorId.isNotBlank()) {
            createAuditLog(actorId, "create_push_campaign", SupabaseConfig.Tables.PUSH_CAMPAIGNS, "$audience:$status")
        }
        return V23Result.Ok(status)
    }

    suspend fun updateVerificationSubmissionStatus(id: String, status: String): V23Result<Unit> {
        if (id.isBlank()) return V23Result.Err("ID", 400)
        val payload = JSONObject().apply { put("status", status) }.toString()
        val res = client.patchResult(SupabaseConfig.Tables.VERIFICATION_SUBMISSIONS, "id=eq.$id", payload, requireAuth = true)
        return if (res.isSuccess) V23Result.Ok(Unit)
        else reportErr(res, "ERR_V23_HTTP_${res.statusCode}")
    }

    suspend fun resolveDispute(id: String): V23Result<Unit> {
        if (id.isBlank()) return V23Result.Err("ID", 400)
        val payload = JSONObject().apply { put("status", "resolved") }.toString()
        val res = client.patchResult(SupabaseConfig.Tables.DISPUTES, "id=eq.$id", payload, requireAuth = true)
        return if (res.isSuccess) V23Result.Ok(Unit)
        else reportErr(res, "ERR_V23_HTTP_${res.statusCode}")
    }

    suspend fun resolvePrivacyRequest(id: String): V23Result<Unit> {
        if (id.isBlank()) return V23Result.Err("ID", 400)
        val payload = JSONObject().apply { put("status", "resolved") }.toString()
        val res = client.patchResult(SupabaseConfig.Tables.PRIVACY_REQUESTS, "id=eq.$id", payload, requireAuth = true)
        return if (res.isSuccess) V23Result.Ok(Unit)
        else reportErr(res, "ERR_V23_HTTP_${res.statusCode}")
    }

    suspend fun updatePushCampaignStatus(id: String, status: String): V23Result<Unit> {
        if (id.isBlank()) return V23Result.Err("ID", 400)
        val payload = JSONObject().apply { put("status", status) }.toString()
        val res = client.patchResult(SupabaseConfig.Tables.PUSH_CAMPAIGNS, "id=eq.$id", payload, requireAuth = true)
        return if (res.isSuccess) V23Result.Ok(Unit)
        else V23Result.Err(res.errorMessage ?: "HTTP ${res.statusCode}", res.statusCode)
    }

    suspend fun fetchPartners(): V23Result<List<PartnerInfo>> {
        val res = client.getResult(SupabaseConfig.Tables.PARTNERS, "select=*&limit=30", requireAuth = true)
        if (!res.isSuccess) return V23Result.Err(res.errorMessage ?: "HTTP ${res.statusCode}", res.statusCode)
        return V23Result.Ok(mapRows(res.body) { o ->
            PartnerInfo(
                id = o.optClean("id"),
                name = o.optClean("name"),
                code = o.optClean("code"),
                country = o.optClean("country", "ES"),
                active = o.optBoolean("active", true)
            )
        })
    }

    suspend fun togglePartnerActive(id: String, active: Boolean): V23Result<Unit> {
        if (id.isBlank()) return V23Result.Err("ID", 400)
        val payload = JSONObject().apply { put("active", active) }.toString()
        val res = client.patchResult(SupabaseConfig.Tables.PARTNERS, "id=eq.$id", payload, requireAuth = true)
        return if (res.isSuccess) V23Result.Ok(Unit)
        else reportErr(res, "ERR_PARTNER_TOGGLE_${res.statusCode}")
    }

    suspend fun fetchAuditLogs(): V23Result<List<AdminAuditLog>> {
        val res = client.getResult(SupabaseConfig.Tables.ADMIN_AUDIT_LOGS, "select=*&limit=50", requireAuth = true)
        if (!res.isSuccess) return reportErr(res, "ERR_AUDIT_FETCH_${res.statusCode}")
        return V23Result.Ok(mapRows(res.body) { o ->
            AdminAuditLog(
                id = o.optClean("id"),
                actorId = o.optClean("actor_id"),
                action = o.optClean("action"),
                targetTable = o.optClean("target_table"),
                details = o.optClean("details"),
                createdAt = o.optClean("created_at")
            )
        })
    }

    suspend fun createAuditLog(
        actorId: String,
        action: String,
        targetTable: String,
        details: String
    ): V23Result<Unit> {
        val payload = JSONObject().apply {
            if (actorId.isNotBlank()) put("actor_id", actorId)
            put("action", action)
            put("target_table", targetTable)
            put("details", details)
        }.toString()
        val res = client.postResult(SupabaseConfig.Tables.ADMIN_AUDIT_LOGS, payload, requireAuth = true)
        return if (res.isSuccess) V23Result.Ok(Unit)
        else reportErr(res, "ERR_AUDIT_CREATE_${res.statusCode}")
    }

    /**
     * Admin-only fetch of `app_error_reports` for the Admin "Errores" tab.
     */
    suspend fun fetchErrorReports(): V23Result<List<ErrorReportEntry>> {
        val res = client.getResult(
            SupabaseConfig.Tables.APP_ERROR_REPORTS,
            "select=id,fingerprint,kind,error_code,exception_type,message,screen,device,app_version,version_code,status,created_at&order=created_at.desc&limit=200",
            requireAuth = true
        )
        if (!res.isSuccess) return reportErr(res, "ERR_ERROR_REPORTS_FETCH_${res.statusCode}")
        return V23Result.Ok(mapRows(res.body) { o ->
            ErrorReportEntry(
                id = o.optClean("id"),
                fingerprint = o.optClean("fingerprint"),
                kind = o.optClean("kind"),
                errorCode = o.optClean("error_code"),
                exceptionType = o.optClean("exception_type"),
                message = o.optClean("message"),
                screen = o.optClean("screen"),
                device = o.optClean("device"),
                appVersion = o.optClean("app_version"),
                versionCode = o.optInt("version_code", 0),
                status = o.optClean("status", "new").ifBlank { "new" },
                createdAt = o.optClean("created_at")
            )
        })
    }

    suspend fun updateErrorReportStatusByFingerprint(fingerprint: String, newStatus: String): V23Result<Unit> {
        if (fingerprint.isBlank()) return V23Result.Err("ID", 400)
        val safeStatus = when (newStatus) {
            "new", "investigating", "resolved", "ignored" -> newStatus
            else -> "new"
        }
        val payload = JSONObject().apply { put("status", safeStatus) }.toString()
        val res = client.patchResult(
            SupabaseConfig.Tables.APP_ERROR_REPORTS,
            "fingerprint=eq.${java.net.URLEncoder.encode(fingerprint, "UTF-8")}",
            payload,
            requireAuth = true
        )
        return if (res.isSuccess) V23Result.Ok(Unit)
        else reportErr(res, "ERR_ERROR_STATUS_${res.statusCode}")
    }

    suspend fun fetchLandingBaseUrl(): V23Result<String> {
        var res = client.getResult(
            SupabaseConfig.Tables.PUBLIC_APP_CONFIG,
            "key=eq.landing_base_url&select=value&limit=1",
            requireAuth = false
        )
        if (!res.isSuccess) {
            res = client.getResult(
                SupabaseConfig.Tables.APP_CONFIG,
                "key=eq.landing_base_url&select=value&limit=1",
                requireAuth = false
            )
        }
        if (!res.isSuccess) return V23Result.Err(res.errorMessage ?: "HTTP ${res.statusCode}", res.statusCode)
        val first = mapRows(res.body) { o -> o.optClean("value") }.firstOrNull().orEmpty()
        return V23Result.Ok(first)
    }

    suspend fun saveLandingBaseUrl(baseUrl: String, actorId: String? = null): V23Result<Unit> {
        val clean = com.example.v5.OfiYaV116LandingHelper.normalizeBaseUrl(baseUrl)
        if (!com.example.v5.OfiYaV116LandingHelper.isValidLandingBaseUrl(clean)) {
            return V23Result.Err("Invalid landing base URL", 400)
        }
        val payload = JSONObject().apply {
            put("key", "landing_base_url")
            put("value", clean)
            if (!actorId.isNullOrBlank()) put("updated_by", actorId)
        }.toString()
        val res = client.postResult(
            table = SupabaseConfig.Tables.APP_CONFIG,
            jsonPayload = payload,
            upsert = true,
            onConflict = "key",
            requireAuth = true
        )
        return if (res.isSuccess) {
            if (!actorId.isNullOrBlank()) {
                createAuditLog(actorId, "update_landing_base_url", SupabaseConfig.Tables.APP_CONFIG, clean)
            }
            V23Result.Ok(Unit)
        } else {
            reportErr(res, "ERR_APP_CONFIG_SAVE_${res.statusCode}")
        }
    }

    /**
     * DEF-02 / DEF-08b: SECURITY DEFINER RPC for authenticated craftsmen & admins ONLY.
     * Clients, guests, and anon callers are rejected by the database (42501).
     * Never reads app_admin_config directly and never hardcodes or logs IBAN values.
     */
    suspend fun fetchPaymentDetailsRpc(): V23Result<PaymentDetails> {
        val res = client.rpcResult("get_payment_details", "{}", requireAuth = true)
        if (!res.isSuccess) return V23Result.Err(res.errorMessage ?: "HTTP ${res.statusCode}", res.statusCode)
        val raw = res.body.orEmpty().trim()
        val obj = runCatching {
            if (raw.startsWith("[")) JSONArray(raw).optJSONObject(0) else JSONObject(raw)
        }.getOrNull() ?: return V23Result.Ok(PaymentDetails())
        return V23Result.Ok(
            PaymentDetails(
                beneficiary = obj.optClean("beneficiary"),
                iban = obj.optClean("iban"),
                bic = obj.optClean("bic"),
                bank = obj.optClean("bank")
            )
        )
    }

    /**
     * DEF-02 / DEF-08b: Admin-only private config access for payment details.
     * Never logs, exports, or writes IBAN/bank values into audit details.
     */
    suspend fun fetchAdminPaymentDetails(): V23Result<PaymentDetails> {
        val res = client.getResult(
            SupabaseConfig.Tables.APP_ADMIN_CONFIG,
            "key=in.(payment_beneficiary,payment_iban,payment_bic,payment_bank)&select=key,value",
            requireAuth = true
        )
        if (!res.isSuccess) return V23Result.Err(res.errorMessage ?: "HTTP ${res.statusCode}", res.statusCode)
        val values = mutableMapOf<String, String>()
        mapRows(res.body) { o ->
            val k = o.optClean("key")
            if (k.isNotBlank()) values[k] = o.optClean("value")
        }
        return V23Result.Ok(
            PaymentDetails(
                beneficiary = values["payment_beneficiary"].orEmpty(),
                iban = values["payment_iban"].orEmpty(),
                bic = values["payment_bic"].orEmpty(),
                bank = values["payment_bank"].orEmpty()
            )
        )
    }

    suspend fun saveAdminPaymentDetails(details: PaymentDetails, actorId: String? = null): V23Result<Unit> {
        val cleanIban = details.iban.filter { !it.isWhitespace() }.uppercase()
        if (cleanIban.isNotEmpty() && !com.example.v5.OfiYaV5Features.validateIban(cleanIban).isValid) {
            return V23Result.Err("invalid_iban", 400)
        }
        val entries = listOf(
            "payment_beneficiary" to details.beneficiary.trim(),
            "payment_iban" to cleanIban,
            "payment_bic" to details.bic.filter { !it.isWhitespace() }.uppercase(),
            "payment_bank" to details.bank.trim()
        )
        for ((k, v) in entries) {
            val payload = JSONObject().apply {
                put("key", k)
                put("value", v)
                if (!actorId.isNullOrBlank()) put("updated_by", actorId)
            }.toString()
            val res = client.postResult(
                table = SupabaseConfig.Tables.APP_ADMIN_CONFIG,
                jsonPayload = payload,
                upsert = true,
                onConflict = "key",
                requireAuth = true
            )
            if (!res.isSuccess) return reportErr(res, "ERR_ADMIN_CONFIG_SAVE_${res.statusCode}")
        }
        if (!actorId.isNullOrBlank()) {
            // Never log payment values — only whether IBAN was set or cleared
            createAuditLog(
                actorId,
                "update_payment_details",
                SupabaseConfig.Tables.APP_ADMIN_CONFIG,
                if (cleanIban.isEmpty()) "iban_cleared" else "updated"
            )
        }
        return V23Result.Ok(Unit)
    }

    suspend fun fetchAdminPaymentIban(): V23Result<String> =
        when (val r = fetchAdminPaymentDetails()) {
            is V23Result.Ok -> V23Result.Ok(r.data.iban)
            is V23Result.Err -> r
        }

    suspend fun saveAdminPaymentIban(rawIban: String, actorId: String? = null): V23Result<Unit> {
        val current = when (val r = fetchAdminPaymentDetails()) {
            is V23Result.Ok -> r.data
            is V23Result.Err -> PaymentDetails()
        }
        return saveAdminPaymentDetails(current.copy(iban = rawIban), actorId)
    }

    suspend fun fetchAdminSubscriptions(): V23Result<List<AdminSubscriptionEntry>> {
        val subsRes = client.getResult(
            SupabaseConfig.Tables.SUBSCRIPTIONS,
            "select=*&order=updated_at.desc&limit=100",
            requireAuth = true
        )
        val payRes = client.getResult(
            SupabaseConfig.Tables.PAYMENT_REQUESTS,
            "select=*&order=created_at.desc&limit=100",
            requireAuth = true
        )
        if (!subsRes.isSuccess && !payRes.isSuccess) {
            return reportErr(subsRes, "ERR_ADMIN_SUBS_${subsRes.statusCode}")
        }
        val out = mutableListOf<AdminSubscriptionEntry>()
        if (subsRes.isSuccess) {
            out += mapRows(subsRes.body) { o ->
                AdminSubscriptionEntry(
                    id = o.optClean("id").ifBlank { o.optClean("craftsman_id") },
                    craftsmanId = o.optClean("craftsman_id").ifBlank { o.optClean("user_id") },
                    craftsmanName = o.optClean("craftsman_name"),
                    status = o.optClean("status", "pending").ifBlank { "pending" },
                    planPriceEur = o.optFiniteDouble("plan_price_eur", 3.0),
                    hasActiveSubscription = o.optBoolean("has_active_subscription", false),
                    trialEndsAt = o.optClean("trial_ends_at").ifBlank { o.optClean("current_period_end") },
                    paymentReference = o.optClean("payment_reference"),
                    sourceTable = SupabaseConfig.Tables.SUBSCRIPTIONS,
                    createdAt = o.optClean("created_at").ifBlank { o.optClean("updated_at") }
                )
            }
        }
        if (payRes.isSuccess) {
            out += mapRows(payRes.body) { o ->
                AdminSubscriptionEntry(
                    id = o.optClean("id"),
                    craftsmanId = o.optClean("craftsman_id").ifBlank { o.optClean("user_id") },
                    craftsmanName = o.optClean("craftsman_name"),
                    status = o.optClean("status", "pending").ifBlank { "pending" },
                    planPriceEur = o.optFiniteDouble("amount_eur", 3.0),
                    hasActiveSubscription = o.optClean("status") == "approved",
                    trialEndsAt = "",
                    paymentReference = o.optClean("reference").ifBlank { o.optClean("code") },
                    sourceTable = SupabaseConfig.Tables.PAYMENT_REQUESTS,
                    createdAt = o.optClean("created_at")
                )
            }
        }
        return V23Result.Ok(out)
    }

    suspend fun updateSubscriptionAdminStatus(
        entry: AdminSubscriptionEntry,
        newStatus: String,
        actorId: String
    ): V23Result<Unit> {
        val isPayReq = entry.sourceTable == SupabaseConfig.Tables.PAYMENT_REQUESTS
        val filter = if (isPayReq && entry.id.isNotBlank()) {
            "id=eq.${entry.id}"
        } else {
            "craftsman_id=eq.${entry.craftsmanId}"
        }
        val payload = JSONObject().apply {
            put("status", newStatus)
            if (!isPayReq) {
                put("has_active_subscription", newStatus == "active")
            }
        }.toString()
        val res = client.patchResult(entry.sourceTable, filter, payload, requireAuth = true)
        if (!res.isSuccess) return V23Result.Err(res.errorMessage ?: "HTTP ${res.statusCode}", res.statusCode)
        if (isPayReq && newStatus == "approved" && entry.craftsmanId.isNotBlank()) {
            client.patchResult(
                SupabaseConfig.Tables.SUBSCRIPTIONS,
                "craftsman_id=eq.${entry.craftsmanId}",
                JSONObject().put("status", "active").put("has_active_subscription", true).toString(),
                requireAuth = true
            )
        }
        if (actorId.isNotBlank()) {
            createAuditLog(actorId, "subscription_$newStatus", entry.sourceTable, "${entry.craftsmanId}:$newStatus")
        }
        return V23Result.Ok(Unit)
    }

    suspend fun fetchAdminAppVersions(): V23Result<List<AdminAppVersionEntry>> {
        val res = client.getResult(
            SupabaseConfig.Tables.APP_VERSIONS,
            "order=version_code.desc&limit=20&select=*",
            requireAuth = false
        )
        if (!res.isSuccess) return reportErr(res, "ERR_APP_VERSIONS_${res.statusCode}")
        return V23Result.Ok(mapRows(res.body) { o ->
            AdminAppVersionEntry(
                versionCode = o.optInt("version_code", 0),
                versionName = o.optClean("version_name"),
                apkUrl = o.optClean("apk_url").ifBlank { o.optClean("download_url") },
                forceUpdate = o.optBoolean("force_update", false),
                apkSha256 = o.optClean("apk_sha256"),
                apkSizeBytes = o.optLong("apk_size", 0L),
                releaseNotesEs = o.optClean("release_notes_es").ifBlank { o.optClean("release_notes") }
            )
        })
    }
}
