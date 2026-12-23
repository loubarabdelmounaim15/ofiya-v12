package com.example.data

import com.example.model.AdminAuditLog
import com.example.model.AppVersionInfo
import com.example.model.DisputeItem
import com.example.model.MaintenanceReminder
import com.example.model.PartnerInfo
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
        if (!res.isSuccess) return V23Result.Err(res.errorMessage ?: "HTTP ${res.statusCode}", res.statusCode)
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
        else V23Result.Err(res.errorMessage ?: "HTTP ${res.statusCode}", res.statusCode)
    }

    suspend fun deleteSavedSearch(id: String): V23Result<Unit> {
        if (id.isBlank()) return V23Result.Err("Invalid ID", 400)
        val res = client.deleteResult(SupabaseConfig.Tables.SAVED_SEARCHES, "id=eq.$id", requireAuth = true)
        return if (res.isSuccess) V23Result.Ok(Unit)
        else V23Result.Err(res.errorMessage ?: "HTTP ${res.statusCode}", res.statusCode)
    }

    suspend fun fetchMaintenanceReminders(): V23Result<List<MaintenanceReminder>> {
        val res = client.getResult(SupabaseConfig.Tables.MAINTENANCE_REMINDERS, "select=*&limit=50", requireAuth = true)
        if (!res.isSuccess) return V23Result.Err(res.errorMessage ?: "HTTP ${res.statusCode}", res.statusCode)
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
        else V23Result.Err(res.errorMessage ?: "HTTP ${res.statusCode}", res.statusCode)
    }

    suspend fun toggleMaintenanceReminder(id: String, completed: Boolean): V23Result<Unit> {
        if (id.isBlank()) return V23Result.Err("Invalid ID", 400)
        val payload = JSONObject().apply { put("completed", completed) }.toString()
        val res = client.patchResult(SupabaseConfig.Tables.MAINTENANCE_REMINDERS, "id=eq.$id", payload, requireAuth = true)
        return if (res.isSuccess) V23Result.Ok(Unit)
        else V23Result.Err(res.errorMessage ?: "HTTP ${res.statusCode}", res.statusCode)
    }

    suspend fun deleteMaintenanceReminder(id: String): V23Result<Unit> {
        if (id.isBlank()) return V23Result.Err("Invalid ID", 400)
        val res = client.deleteResult(SupabaseConfig.Tables.MAINTENANCE_REMINDERS, "id=eq.$id", requireAuth = true)
        return if (res.isSuccess) V23Result.Ok(Unit)
        else V23Result.Err(res.errorMessage ?: "HTTP ${res.statusCode}", res.statusCode)
    }

    suspend fun fetchSuccessStories(): V23Result<List<SuccessStory>> {
        val res = client.getResult(SupabaseConfig.Tables.SUCCESS_STORIES, "select=*&limit=30", requireAuth = false)
        if (!res.isSuccess) return V23Result.Err(res.errorMessage ?: "HTTP ${res.statusCode}", res.statusCode)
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
        else V23Result.Err(res.errorMessage ?: "HTTP ${res.statusCode}", res.statusCode)
    }

    // --- Pro V2.3 ---

    suspend fun fetchJobDiary(): V23Result<List<ProJobDiaryEntry>> {
        val res = client.getResult(SupabaseConfig.Tables.PRO_JOB_DIARY, "select=*&limit=50", requireAuth = true)
        if (!res.isSuccess) return V23Result.Err(res.errorMessage ?: "HTTP ${res.statusCode}", res.statusCode)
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
        else V23Result.Err(res.errorMessage ?: "HTTP ${res.statusCode}", res.statusCode)
    }

    suspend fun deleteJobDiaryEntry(id: String): V23Result<Unit> {
        if (id.isBlank()) return V23Result.Err("Invalid ID", 400)
        val res = client.deleteResult(SupabaseConfig.Tables.PRO_JOB_DIARY, "id=eq.$id", requireAuth = true)
        return if (res.isSuccess) V23Result.Ok(Unit)
        else V23Result.Err(res.errorMessage ?: "HTTP ${res.statusCode}", res.statusCode)
    }

    suspend fun fetchQuoteTemplates(): V23Result<List<ProQuoteTemplate>> {
        val res = client.getResult(SupabaseConfig.Tables.PRO_QUOTE_TEMPLATES, "select=*&limit=50", requireAuth = true)
        if (!res.isSuccess) return V23Result.Err(res.errorMessage ?: "HTTP ${res.statusCode}", res.statusCode)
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
        else V23Result.Err(res.errorMessage ?: "HTTP ${res.statusCode}", res.statusCode)
    }

    suspend fun deleteQuoteTemplate(id: String): V23Result<Unit> {
        if (id.isBlank()) return V23Result.Err("Invalid ID", 400)
        val res = client.deleteResult(SupabaseConfig.Tables.PRO_QUOTE_TEMPLATES, "id=eq.$id", requireAuth = true)
        return if (res.isSuccess) V23Result.Ok(Unit)
        else V23Result.Err(res.errorMessage ?: "HTTP ${res.statusCode}", res.statusCode)
    }

    suspend fun fetchReferrals(): V23Result<List<ReferralInfo>> {
        val res = client.getResult(SupabaseConfig.Tables.REFERRALS, "select=*&limit=50", requireAuth = true)
        if (!res.isSuccess) return V23Result.Err(res.errorMessage ?: "HTTP ${res.statusCode}", res.statusCode)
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
            return V23Result.Err("Missing referral fields", 400)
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
        else V23Result.Err(res.errorMessage ?: "HTTP ${res.statusCode}", res.statusCode)
    }

    suspend fun fetchPromoCodes(): V23Result<List<PromoCodeInfo>> {
        val res = client.getResult(SupabaseConfig.Tables.PROMO_CODES, "select=*&limit=30", requireAuth = false)
        if (!res.isSuccess) return V23Result.Err(res.errorMessage ?: "HTTP ${res.statusCode}", res.statusCode)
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
        if (!res.isSuccess) return V23Result.Err(res.errorMessage ?: "HTTP ${res.statusCode}", res.statusCode)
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
        else V23Result.Err(res.errorMessage ?: "HTTP ${res.statusCode}", res.statusCode)
    }

    // --- Admin V2.3 ---

    suspend fun fetchDisputes(): V23Result<List<DisputeItem>> {
        val res = client.getResult(SupabaseConfig.Tables.DISPUTES, "select=*&limit=50", requireAuth = true)
        if (!res.isSuccess) return V23Result.Err(res.errorMessage ?: "HTTP ${res.statusCode}", res.statusCode)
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
            return V23Result.Err("Missing dispute fields", 400)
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
        else V23Result.Err(res.errorMessage ?: "HTTP ${res.statusCode}", res.statusCode)
    }

    suspend fun fetchPrivacyRequests(): V23Result<List<PrivacyRequestItem>> {
        val res = client.getResult(SupabaseConfig.Tables.PRIVACY_REQUESTS, "select=*&limit=50", requireAuth = true)
        if (!res.isSuccess) return V23Result.Err(res.errorMessage ?: "HTTP ${res.statusCode}", res.statusCode)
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
        if (!res.isSuccess) return V23Result.Err(res.errorMessage ?: "HTTP ${res.statusCode}", res.statusCode)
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
        val res = client.getResult(SupabaseConfig.Tables.PUSH_CAMPAIGNS, "select=*&limit=30", requireAuth = true)
        if (!res.isSuccess) return V23Result.Err(res.errorMessage ?: "HTTP ${res.statusCode}", res.statusCode)
        return V23Result.Ok(mapRows(res.body) { o ->
            PushCampaign(
                id = o.optClean("id"),
                title = o.optClean("title"),
                body = o.optClean("body"),
                audience = o.optClean("audience", "all"),
                status = o.optClean("status", "draft"),
                createdAt = o.optClean("created_at")
            )
        })
    }

    suspend fun createPushCampaign(title: String, body: String, audience: String): V23Result<Unit> {
        val payload = JSONObject().apply {
            put("title", title.trim())
            put("body", body.trim())
            put("audience", audience)
            put("status", "draft")
        }.toString()
        val res = client.postResult(SupabaseConfig.Tables.PUSH_CAMPAIGNS, payload, requireAuth = true)
        return if (res.isSuccess) V23Result.Ok(Unit)
        else V23Result.Err(res.errorMessage ?: "HTTP ${res.statusCode}", res.statusCode)
    }

    suspend fun updateVerificationSubmissionStatus(id: String, status: String): V23Result<Unit> {
        if (id.isBlank()) return V23Result.Err("Invalid ID", 400)
        val payload = JSONObject().apply { put("status", status) }.toString()
        val res = client.patchResult(SupabaseConfig.Tables.VERIFICATION_SUBMISSIONS, "id=eq.$id", payload, requireAuth = true)
        return if (res.isSuccess) V23Result.Ok(Unit)
        else V23Result.Err(res.errorMessage ?: "HTTP ${res.statusCode}", res.statusCode)
    }

    suspend fun resolveDispute(id: String): V23Result<Unit> {
        if (id.isBlank()) return V23Result.Err("Invalid ID", 400)
        val payload = JSONObject().apply { put("status", "resolved") }.toString()
        val res = client.patchResult(SupabaseConfig.Tables.DISPUTES, "id=eq.$id", payload, requireAuth = true)
        return if (res.isSuccess) V23Result.Ok(Unit)
        else V23Result.Err(res.errorMessage ?: "HTTP ${res.statusCode}", res.statusCode)
    }

    suspend fun resolvePrivacyRequest(id: String): V23Result<Unit> {
        if (id.isBlank()) return V23Result.Err("Invalid ID", 400)
        val payload = JSONObject().apply { put("status", "resolved") }.toString()
        val res = client.patchResult(SupabaseConfig.Tables.PRIVACY_REQUESTS, "id=eq.$id", payload, requireAuth = true)
        return if (res.isSuccess) V23Result.Ok(Unit)
        else V23Result.Err(res.errorMessage ?: "HTTP ${res.statusCode}", res.statusCode)
    }

    suspend fun updatePushCampaignStatus(id: String, status: String): V23Result<Unit> {
        if (id.isBlank()) return V23Result.Err("Invalid ID", 400)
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
        if (id.isBlank()) return V23Result.Err("Invalid ID", 400)
        val payload = JSONObject().apply { put("active", active) }.toString()
        val res = client.patchResult(SupabaseConfig.Tables.PARTNERS, "id=eq.$id", payload, requireAuth = true)
        return if (res.isSuccess) V23Result.Ok(Unit)
        else V23Result.Err(res.errorMessage ?: "HTTP ${res.statusCode}", res.statusCode)
    }

    suspend fun fetchAuditLogs(): V23Result<List<AdminAuditLog>> {
        val res = client.getResult(SupabaseConfig.Tables.ADMIN_AUDIT_LOGS, "select=*&limit=50", requireAuth = true)
        if (!res.isSuccess) return V23Result.Err(res.errorMessage ?: "HTTP ${res.statusCode}", res.statusCode)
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
        else V23Result.Err(res.errorMessage ?: "HTTP ${res.statusCode}", res.statusCode)
    }

    /**
     * Checks Supabase `app_updates` table as an additional fallback alongside `app_versions` and Remote Config.
     */
    suspend fun fetchAppUpdatesFallback(currentVersionCode: Int): AppVersionInfo? {
        val res = client.getResult(
            SupabaseConfig.Tables.APP_UPDATES,
            "select=*&order=version_code.desc&limit=5",
            requireAuth = false
        )
        if (!res.isSuccess) return null
        val rows = mapRows(res.body) { o ->
            val code = o.optInt("version_code", o.optInt("latest_version_code", 0))
            val url = o.optClean("apk_url").ifBlank { o.optClean("download_url") }.trim()
            if (code > currentVersionCode && url.isNotBlank()) {
                AppVersionInfo(
                    versionCode = code,
                    versionName = o.optClean("version_name").ifBlank { o.optClean("latest_version_name") }.ifBlank { "$code.0" },
                    downloadUrl = url,
                    releaseNotesEs = o.optClean("release_notes_es").ifBlank { o.optClean("release_notes") },
                    releaseNotesCa = o.optClean("release_notes_ca"),
                    releaseNotesEn = o.optClean("release_notes_en").ifBlank { o.optClean("release_notes") },
                    isMandatory = o.optBoolean("force_update", o.optBoolean("is_mandatory", false)),
                    releaseNotesFr = o.optClean("release_notes_fr").ifBlank { o.optClean("release_notes") },
                    apkSha256 = o.optClean("apk_sha256").ifBlank { o.optClean("sha256") }
                )
            } else null
        }.filterNotNull()
        return rows.maxWithOrNull(
            compareBy<AppVersionInfo>(
                { it.versionCode },
                { it.isMandatory },
                { it.apkSha256.isNotBlank() },
                { it.releaseNotesEs.isNotBlank() || it.releaseNotesEn.isNotBlank() || it.releaseNotesFr.isNotBlank() }
            )
        )
    }
}
