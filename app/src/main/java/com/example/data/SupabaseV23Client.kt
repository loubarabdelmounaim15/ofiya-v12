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
                id = o.optString("id"),
                userId = o.optString("user_id"),
                query = o.optString("query").ifBlank { o.optString("search_query") },
                trade = o.optString("trade").ifBlank { o.optString("craft") },
                city = o.optString("city"),
                maxPrice = o.optDouble("max_price", 0.0),
                createdAt = o.optString("created_at")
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
        val res = client.deleteResult(SupabaseConfig.Tables.SAVED_SEARCHES, "id=eq.$id", requireAuth = true)
        return if (res.isSuccess) V23Result.Ok(Unit)
        else V23Result.Err(res.errorMessage ?: "HTTP ${res.statusCode}", res.statusCode)
    }

    suspend fun fetchMaintenanceReminders(): V23Result<List<MaintenanceReminder>> {
        val res = client.getResult(SupabaseConfig.Tables.MAINTENANCE_REMINDERS, "select=*&limit=50", requireAuth = true)
        if (!res.isSuccess) return V23Result.Err(res.errorMessage ?: "HTTP ${res.statusCode}", res.statusCode)
        return V23Result.Ok(mapRows(res.body) { o ->
            MaintenanceReminder(
                id = o.optString("id"),
                userId = o.optString("user_id"),
                title = o.optString("title"),
                trade = o.optString("trade"),
                dueDate = o.optString("due_date"),
                notes = o.optString("notes"),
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

    suspend fun fetchSuccessStories(): V23Result<List<SuccessStory>> {
        val res = client.getResult(SupabaseConfig.Tables.SUCCESS_STORIES, "select=*&limit=30", requireAuth = false)
        if (!res.isSuccess) return V23Result.Err(res.errorMessage ?: "HTTP ${res.statusCode}", res.statusCode)
        return V23Result.Ok(mapRows(res.body) { o ->
            SuccessStory(
                id = o.optString("id"),
                title = o.optString("title"),
                city = o.optString("city"),
                summary = o.optString("summary").ifBlank { o.optString("story") },
                rating = o.optDouble("rating", 5.0)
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
                id = o.optString("id"),
                proId = o.optString("pro_id").ifBlank { o.optString("professional_id") },
                requestId = o.optString("request_id"),
                title = o.optString("title"),
                notes = o.optString("notes"),
                hoursLogged = o.optDouble("hours_logged", 0.0),
                materialCostEur = o.optDouble("material_cost_eur", 0.0),
                createdAt = o.optString("created_at")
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

    suspend fun fetchQuoteTemplates(): V23Result<List<ProQuoteTemplate>> {
        val res = client.getResult(SupabaseConfig.Tables.PRO_QUOTE_TEMPLATES, "select=*&limit=50", requireAuth = true)
        if (!res.isSuccess) return V23Result.Err(res.errorMessage ?: "HTTP ${res.statusCode}", res.statusCode)
        return V23Result.Ok(mapRows(res.body) { o ->
            ProQuoteTemplate(
                id = o.optString("id"),
                proId = o.optString("pro_id").ifBlank { o.optString("professional_id") },
                title = o.optString("title"),
                description = o.optString("description"),
                basePriceEur = o.optDouble("base_price_eur", o.optDouble("base_price", 0.0)),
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

    suspend fun fetchReferrals(): V23Result<List<ReferralInfo>> {
        val res = client.getResult(SupabaseConfig.Tables.REFERRALS, "select=*&limit=50", requireAuth = true)
        if (!res.isSuccess) return V23Result.Err(res.errorMessage ?: "HTTP ${res.statusCode}", res.statusCode)
        return V23Result.Ok(mapRows(res.body) { o ->
            ReferralInfo(
                id = o.optString("id"),
                referrerId = o.optString("referrer_id"),
                code = o.optString("code"),
                referredEmail = o.optString("referred_email"),
                status = o.optString("status", "pending"),
                rewardEur = o.optDouble("reward_eur", 3.0)
            )
        })
    }

    suspend fun fetchPromoCodes(): V23Result<List<PromoCodeInfo>> {
        val res = client.getResult(SupabaseConfig.Tables.PROMO_CODES, "select=*&limit=30", requireAuth = false)
        if (!res.isSuccess) return V23Result.Err(res.errorMessage ?: "HTTP ${res.statusCode}", res.statusCode)
        return V23Result.Ok(mapRows(res.body) { o ->
            PromoCodeInfo(
                id = o.optString("id"),
                code = o.optString("code"),
                discountLabel = o.optString("discount_label").ifBlank { o.optString("description") },
                active = o.optBoolean("active", true)
            )
        })
    }

    suspend fun fetchSeasonalCampaigns(): V23Result<List<SeasonalCampaign>> {
        val res = client.getResult(SupabaseConfig.Tables.SEASONAL_CAMPAIGNS, "select=*&limit=20", requireAuth = false)
        if (!res.isSuccess) return V23Result.Err(res.errorMessage ?: "HTTP ${res.statusCode}", res.statusCode)
        return V23Result.Ok(mapRows(res.body) { o ->
            SeasonalCampaign(
                id = o.optString("id"),
                title = o.optString("title"),
                description = o.optString("description"),
                season = o.optString("season"),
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
                id = o.optString("id"),
                requestId = o.optString("request_id"),
                reason = o.optString("reason"),
                status = o.optString("status", "open"),
                details = o.optString("details"),
                createdAt = o.optString("created_at")
            )
        })
    }

    suspend fun fetchPrivacyRequests(): V23Result<List<PrivacyRequestItem>> {
        val res = client.getResult(SupabaseConfig.Tables.PRIVACY_REQUESTS, "select=*&limit=50", requireAuth = true)
        if (!res.isSuccess) return V23Result.Err(res.errorMessage ?: "HTTP ${res.statusCode}", res.statusCode)
        return V23Result.Ok(mapRows(res.body) { o ->
            PrivacyRequestItem(
                id = o.optString("id"),
                userId = o.optString("user_id"),
                requestType = o.optString("request_type", "export"),
                details = o.optString("details"),
                status = o.optString("status", "pending"),
                createdAt = o.optString("created_at")
            )
        })
    }

    suspend fun fetchVerificationSubmissions(): V23Result<List<VerificationSubmission>> {
        val res = client.getResult(SupabaseConfig.Tables.VERIFICATION_SUBMISSIONS, "select=*&limit=50", requireAuth = true)
        if (!res.isSuccess) return V23Result.Err(res.errorMessage ?: "HTTP ${res.statusCode}", res.statusCode)
        return V23Result.Ok(mapRows(res.body) { o ->
            VerificationSubmission(
                id = o.optString("id"),
                userId = o.optString("user_id"),
                documentType = o.optString("document_type", "DNI"),
                documentNumber = o.optString("document_number"),
                status = o.optString("status", "pending"),
                submittedAt = o.optString("created_at")
            )
        })
    }

    suspend fun fetchPushCampaigns(): V23Result<List<PushCampaign>> {
        val res = client.getResult(SupabaseConfig.Tables.PUSH_CAMPAIGNS, "select=*&limit=30", requireAuth = true)
        if (!res.isSuccess) return V23Result.Err(res.errorMessage ?: "HTTP ${res.statusCode}", res.statusCode)
        return V23Result.Ok(mapRows(res.body) { o ->
            PushCampaign(
                id = o.optString("id"),
                title = o.optString("title"),
                body = o.optString("body"),
                audience = o.optString("audience", "all"),
                status = o.optString("status", "draft"),
                createdAt = o.optString("created_at")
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
        val payload = JSONObject().apply { put("status", status) }.toString()
        val res = client.patchResult(SupabaseConfig.Tables.VERIFICATION_SUBMISSIONS, "id=eq.$id", payload, requireAuth = true)
        return if (res.isSuccess) V23Result.Ok(Unit)
        else V23Result.Err(res.errorMessage ?: "HTTP ${res.statusCode}", res.statusCode)
    }

    suspend fun resolveDispute(id: String): V23Result<Unit> {
        val payload = JSONObject().apply { put("status", "resolved") }.toString()
        val res = client.patchResult(SupabaseConfig.Tables.DISPUTES, "id=eq.$id", payload, requireAuth = true)
        return if (res.isSuccess) V23Result.Ok(Unit)
        else V23Result.Err(res.errorMessage ?: "HTTP ${res.statusCode}", res.statusCode)
    }

    suspend fun resolvePrivacyRequest(id: String): V23Result<Unit> {
        val payload = JSONObject().apply { put("status", "resolved") }.toString()
        val res = client.patchResult(SupabaseConfig.Tables.PRIVACY_REQUESTS, "id=eq.$id", payload, requireAuth = true)
        return if (res.isSuccess) V23Result.Ok(Unit)
        else V23Result.Err(res.errorMessage ?: "HTTP ${res.statusCode}", res.statusCode)
    }

    suspend fun updatePushCampaignStatus(id: String, status: String): V23Result<Unit> {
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
                id = o.optString("id"),
                name = o.optString("name"),
                code = o.optString("code"),
                country = o.optString("country", "ES"),
                active = o.optBoolean("active", true)
            )
        })
    }

    suspend fun fetchAuditLogs(): V23Result<List<AdminAuditLog>> {
        val res = client.getResult(SupabaseConfig.Tables.ADMIN_AUDIT_LOGS, "select=*&limit=50", requireAuth = true)
        if (!res.isSuccess) return V23Result.Err(res.errorMessage ?: "HTTP ${res.statusCode}", res.statusCode)
        return V23Result.Ok(mapRows(res.body) { o ->
            AdminAuditLog(
                id = o.optString("id"),
                actorId = o.optString("actor_id"),
                action = o.optString("action"),
                targetTable = o.optString("target_table"),
                details = o.optString("details"),
                createdAt = o.optString("created_at")
            )
        })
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
            val url = o.optString("apk_url").ifBlank { o.optString("download_url") }.trim()
            if (code > currentVersionCode && url.isNotBlank()) {
                AppVersionInfo(
                    versionCode = code,
                    versionName = o.optString("version_name").ifBlank { o.optString("latest_version_name") }.ifBlank { "$code.0" },
                    downloadUrl = url,
                    releaseNotesEs = o.optString("release_notes_es").ifBlank { o.optString("release_notes") },
                    releaseNotesCa = o.optString("release_notes_ca"),
                    releaseNotesEn = o.optString("release_notes_en").ifBlank { o.optString("release_notes") },
                    isMandatory = o.optBoolean("force_update", o.optBoolean("is_mandatory", false))
                )
            } else null
        }.filterNotNull()
        return rows.maxByOrNull { it.versionCode }
    }
}
