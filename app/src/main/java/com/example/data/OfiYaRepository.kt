package com.example.data

import android.content.Context
import android.os.Build
import android.util.Log
import com.example.BuildConfig
import com.example.auth.IsoDateUtil
import com.example.auth.SessionTokenStore
import com.example.model.AppVersionInfo
import com.example.model.ChatConversation
import com.example.model.ChatMessage
import com.example.model.Craftsman
import com.example.model.MessageSendStatus
import com.example.model.ModerationReport
import com.example.model.Review
import com.example.model.ServiceRequest
import com.example.model.SupportTicket
import com.example.model.SupportTicketReply
import com.example.model.UserAccount
import com.example.notifications.NotificationCenter
import com.example.notifications.NotificationPollJobService
import com.example.notifications.NotificationPreferencesStore
import com.example.notifications.NotificationTemplateHelper
import com.example.notifications.OfiYaNotification
import com.example.v5.ErrorReporter
import com.example.v5.OfiYaV115Features
import com.example.v5.SupportTicketHelper
import com.example.supabase.SupabaseClient
import com.example.supabase.SupabaseConfig
import com.example.update.UpdateManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import kotlin.math.ceil

sealed class AppUpdateFetchResult {
    data class Found(val info: AppVersionInfo) : AppUpdateFetchResult()
    data object UpToDate : AppUpdateFetchResult()
    data object Offline : AppUpdateFetchResult()
    data object Error : AppUpdateFetchResult()
}

interface OfiYaRepository {
    val isLoading: StateFlow<Boolean>
    val hasLoadError: StateFlow<Boolean>
    val isShowingCachedData: StateFlow<Boolean>
    val isUsingSeedFallback: StateFlow<Boolean>
    val lastSyncMillis: StateFlow<Long>

    fun observeCraftsmen(): Flow<List<Craftsman>>
    suspend fun getCraftsmanById(id: String): Craftsman?
    suspend fun uploadImageAttachment(
        bucket: String,
        objectPath: String,
        bytes: ByteArray,
        mimeType: String = "image/jpeg"
    ): Result<String>
    suspend fun removeCraftsmanPortfolioImage(craftsmanId: String, imageUrl: String): Result<Unit>
    suspend fun updateCraftsmanProfile(
        craftsmanId: String,
        bio: String,
        pricePerHour: Double,
        city: String,
        postalCode: String,
        serviceRadiusKm: Double,
        availability: String,
        newPortfolioUrl: String? = null
    ): Result<Unit>

    fun observeRequestsForClient(clientId: String): Flow<List<ServiceRequest>>
    fun observeRequestsForCraftsman(craftsmanId: String): Flow<List<ServiceRequest>>
    fun observeAllRequests(): Flow<List<ServiceRequest>>
    suspend fun createRequest(request: ServiceRequest): Result<String>
    suspend fun updateRequestStatus(requestId: String, newStatus: String): Result<Unit>
    suspend fun completeRequestWithCode(requestId: String, enteredCode: String): Result<Unit>

    fun observeReviewsForCraftsman(craftsmanId: String): Flow<List<Review>>
    fun observeAllReviews(): Flow<List<Review>>
    suspend fun loadReviewsForCraftsman(craftsmanId: String)
    suspend fun addReview(review: Review): Result<Unit>

    fun observeChatMessages(requestId: String): Flow<List<ChatMessage>>
    fun observeHasMoreMessages(requestId: String): Flow<Boolean>
    fun observeChatLoading(requestId: String): Flow<Boolean>
    fun observeConversations(currentUserId: String): Flow<List<ChatConversation>>
    fun observeTotalUnreadMessages(currentUserId: String): Flow<Int>
    suspend fun refreshConversations(currentUserId: String)
    suspend fun loadChatMessages(requestId: String, limit: Int = 30)
    suspend fun loadOlderMessages(requestId: String, limit: Int = 30): Boolean
    suspend fun markConversationMessagesRead(requestId: String, currentUserId: String)
    suspend fun sendMessage(message: ChatMessage): Result<Unit>
    suspend fun retryFailedMessage(requestId: String, messageId: String): Result<Unit>
    suspend fun flushPendingMessages(currentUserId: String): Int

    suspend fun createSupportTicket(ticket: SupportTicket): Result<Unit>
    fun observeSupportTickets(): Flow<List<SupportTicket>>
    fun observeSupportLoading(): Flow<Boolean>
    fun observeSupportLoadError(): Flow<Boolean>
    suspend fun refreshSupportTickets(userId: String, role: String)
    suspend fun replyToSupportTicket(ticketId: String, reply: SupportTicketReply): Result<Unit>
    suspend fun retryPendingSupportTickets(userId: String): Int
    suspend fun resolveSupportTicket(ticketId: String): Result<Unit>

    fun observeModerationReports(): Flow<List<ModerationReport>>
    suspend fun resolveModerationReport(reportId: String): Result<Unit>

    fun observeUsers(): Flow<List<UserAccount>>
    suspend fun updateCraftsmanVerification(craftsmanId: String, verified: Boolean): Result<Unit>
    suspend fun updateCraftsmanIban(craftsmanId: String, iban: String): Result<Unit>
    suspend fun cancelSubscription(craftsmanId: String): Result<Unit>
    suspend fun activatePaidSubscription(craftsmanId: String): Result<Unit>

    fun observeFavourites(): Flow<Set<String>>
    suspend fun toggleFavourite(craftsmanId: String, userId: String): Result<Unit>
    suspend fun markNotificationRead(userId: String, notificationId: String): Result<Unit>
    suspend fun markAllNotificationsRead(userId: String): Result<Unit>
    suspend fun saveFcmTokenToProfile(userId: String, token: String, localeCode: String = "es"): Result<Unit>
    suspend fun unregisterFcmToken(userId: String, token: String): Result<Unit>
    suspend fun syncDeviceLocale(userId: String, token: String, localeCode: String): Result<Unit>
    suspend fun sendTestPushViaEdgeFunction(userId: String, token: String, languageCode: String): Result<String>
    suspend fun pollUnreadNotifications(userId: String, userRole: String): List<OfiYaNotification>

    suspend fun refreshPublicCatalog()
    suspend fun refreshUserWorkspace(userId: String, role: String)
    suspend fun refreshAdminData()
    suspend fun checkAppUpdate(currentVersionCode: Int): AppVersionInfo?
    suspend fun checkAppUpdateDetailed(currentVersionCode: Int): AppUpdateFetchResult
    fun clearUserWorkspaceData()
}

class SupabaseOfiYaRepository(
    private val context: Context,
    private val supabaseClient: SupabaseClient
) : OfiYaRepository {

    private val offlineCache = OfflineCacheStore(context)
    private val prefsStore = NotificationPreferencesStore(context)
    private var activeCacheUserId: String? = null

    private fun activeLanguageCode(): String =
        NotificationTemplateHelper.normalizeLang(SessionTokenStore(context).languageCode)

    private val _isLoading = MutableStateFlow(false)
    override val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _hasLoadError = MutableStateFlow(false)
    override val hasLoadError: StateFlow<Boolean> = _hasLoadError.asStateFlow()

    private val _isShowingCachedData = MutableStateFlow(false)
    override val isShowingCachedData: StateFlow<Boolean> = _isShowingCachedData.asStateFlow()

    private val _isUsingSeedFallback = MutableStateFlow(false)
    override val isUsingSeedFallback: StateFlow<Boolean> = _isUsingSeedFallback.asStateFlow()

    private val _lastSyncMillis = MutableStateFlow(offlineCache.getCraftsmenLastSyncMillis())
    override val lastSyncMillis: StateFlow<Long> = _lastSyncMillis.asStateFlow()

    private val inFlightMessageIds = java.util.Collections.synchronizedSet(mutableSetOf<String>())

    private val craftsmenState = MutableStateFlow<List<Craftsman>>(emptyList())
    private val requestsState = MutableStateFlow<List<ServiceRequest>>(emptyList())
    private val reviewsState = MutableStateFlow<List<Review>>(emptyList())
    private val usersState = MutableStateFlow<List<UserAccount>>(emptyList())
    private val ticketsState = MutableStateFlow<List<SupportTicket>>(emptyList())
    private val supportLoadingState = MutableStateFlow(false)
    private val supportLoadErrorState = MutableStateFlow(false)
    private val reportsState = MutableStateFlow<List<ModerationReport>>(emptyList())
    private val favouritesState = MutableStateFlow<Set<String>>(emptySet())
    private val chatMessagesState = MutableStateFlow<Map<String, List<ChatMessage>>>(emptyMap())
    private val allUserMessagesState = MutableStateFlow<List<ChatMessage>>(emptyList())
    private val chatHasMoreState = MutableStateFlow<Map<String, Boolean>>(emptyMap())
    private val chatLoadingState = MutableStateFlow<Map<String, Boolean>>(emptyMap())

    init {
        val cachedCraftsmen = offlineCache.loadCraftsmen()
        if (cachedCraftsmen.isNotEmpty()) {
            craftsmenState.value = cachedCraftsmen
            _isShowingCachedData.value = true
            _isUsingSeedFallback.value = false
        } else {
            craftsmenState.value = SeedSpanishCraftsmen.ALL_24_SEED_PROS
            _isShowingCachedData.value = true
            _isUsingSeedFallback.value = true
        }
    }

    override suspend fun refreshPublicCatalog() {
        if (!SupabaseConfig.isConfigured) {
            if (craftsmenState.value.isEmpty()) {
                craftsmenState.value = SeedSpanishCraftsmen.ALL_24_SEED_PROS
                _isUsingSeedFallback.value = true
            }
            _hasLoadError.value = false
            _isShowingCachedData.value = true
            return
        }
        _isLoading.value = true
        _hasLoadError.value = false
        try {
            // DEF-12: Query canonical anon-safe public_catalog first; fallback safely to craftsmen view if missing/empty pre-migration.
            var res = supabaseClient.getResult(
                table = SupabaseConfig.Tables.PUBLIC_CATALOG,
                queryParams = "select=*&order=rating.desc",
                requireAuth = false
            )
            if (!res.isSuccess || res.body.isNullOrBlank() || res.body.trim() == "[]") {
                res = supabaseClient.getResult(
                    table = SupabaseConfig.Tables.CRAFTSMEN,
                    queryParams = "select=*&order=rating.desc",
                    requireAuth = false
                )
            }
            if (res.isSuccess && !res.body.isNullOrBlank()) {
                val parsed = parseCraftsmenJson(res.body)
                if (parsed.isNotEmpty()) {
                    craftsmenState.value = parsed
                    val now = System.currentTimeMillis()
                    offlineCache.saveCraftsmen(parsed, now)
                    _lastSyncMillis.value = now
                    _isShowingCachedData.value = false
                    _isUsingSeedFallback.value = false
                } else {
                    applySeedOrCacheFallback()
                }
            } else {
                applySeedOrCacheFallback()
            }
        } catch (e: Exception) {
            Log.e("OfiYaRepo", "refreshPublicCatalog error: ${e.message}", e)
            applySeedOrCacheFallback()
        } finally {
            _isLoading.value = false
        }
    }

    private fun applySeedOrCacheFallback() {
        val cached = offlineCache.loadCraftsmen()
        if (cached.isNotEmpty()) {
            craftsmenState.value = cached
            _isUsingSeedFallback.value = false
        } else if (craftsmenState.value.isEmpty() || _isUsingSeedFallback.value) {
            craftsmenState.value = SeedSpanishCraftsmen.ALL_24_SEED_PROS
            _isUsingSeedFallback.value = true
        }
        _hasLoadError.value = craftsmenState.value.isEmpty()
        _isShowingCachedData.value = craftsmenState.value.isNotEmpty()
    }

    override suspend fun refreshUserWorkspace(userId: String, role: String) {
        if (!SupabaseConfig.isConfigured || userId.isBlank()) return
        activeCacheUserId = userId
        if (requestsState.value.isEmpty()) {
            val cachedReqs = offlineCache.loadRequests(userId)
            if (cachedReqs.isNotEmpty()) {
                requestsState.value = cachedReqs
                _isShowingCachedData.value = true
            }
        }
        if (allUserMessagesState.value.isEmpty()) {
            val cachedMsgs = offlineCache.loadMessages(userId)
            if (cachedMsgs.isNotEmpty()) {
                allUserMessagesState.value = cachedMsgs
                chatMessagesState.value = cachedMsgs
                    .groupBy { it.requestId }
                    .mapValues { (_, list) -> list.sortedBy { it.timestampMillis } }
            }
        }
        try {
            val reqQuery = if (role == "admin") {
                "select=*&order=created_at.desc"
            } else {
                "select=*&or=(client_id.eq.$userId,craftsman_id.eq.$userId)&order=created_at.desc"
            }
            val reqRes = supabaseClient.getResult(SupabaseConfig.Tables.SERVICE_REQUESTS, reqQuery, requireAuth = true)
            if (reqRes.isSuccess && !reqRes.body.isNullOrBlank()) {
                val parsedReqs = parseRequestsJson(reqRes.body)
                requestsState.value = parsedReqs
                offlineCache.saveRequests(userId, parsedReqs)
                _isShowingCachedData.value = false
            } else if (requestsState.value.isNotEmpty()) {
                _isShowingCachedData.value = true
            }

            val notifRes = supabaseClient.getResult(
                SupabaseConfig.Tables.NOTIFICATIONS,
                "user_id=eq.$userId&select=*&order=created_at.desc&limit=50",
                requireAuth = true
            )
            if (notifRes.isSuccess && !notifRes.body.isNullOrBlank()) {
                NotificationCenter.setNotifications(parseNotificationsJson(notifRes.body))
            }

            val favRes = supabaseClient.getResult(
                SupabaseConfig.Tables.FAVOURITES,
                "user_id=eq.$userId&select=craftsman_id",
                requireAuth = true
            )
            if (favRes.isSuccess && !favRes.body.isNullOrBlank()) {
                val arr = JSONArray(favRes.body)
                val ids = mutableSetOf<String>()
                for (i in 0 until arr.length()) {
                    val cid = arr.optJSONObject(i)?.optString("craftsman_id").orEmpty()
                    if (cid.isNotBlank()) ids.add(cid)
                }
                favouritesState.value = ids
            }

            // Refresh craftsman's own row even if paused/expired so dashboard & subscription screen stay accurate
            if (role == "craftsman") {
                val selfRes = supabaseClient.getResult(
                    SupabaseConfig.Tables.CRAFTSMEN,
                    "id=eq.$userId&select=*",
                    requireAuth = true
                )
                if (selfRes.isSuccess && !selfRes.body.isNullOrBlank()) {
                    val parsedSelf = parseCraftsmenJson(selfRes.body).firstOrNull()
                    if (parsedSelf != null) {
                        val existing = craftsmenState.value.any { it.id == parsedSelf.id }
                        craftsmenState.value = if (existing) {
                            craftsmenState.value.map { if (it.id == parsedSelf.id) parsedSelf else it }
                        } else {
                            listOf(parsedSelf) + craftsmenState.value
                        }
                    }
                }
            }

            val revRes = supabaseClient.getResult(
                SupabaseConfig.Tables.REVIEWS,
                "select=*&or=(client_id.eq.$userId,craftsman_id.eq.$userId)&order=created_at.desc&limit=100",
                requireAuth = true
            )
            if (revRes.isSuccess && !revRes.body.isNullOrBlank()) {
                val parsedReviews = parseReviewsJson(revRes.body)
                val existingIds = parsedReviews.map { it.id }.toSet()
                reviewsState.value = parsedReviews + reviewsState.value.filter { !existingIds.contains(it.id) }
            }

            refreshSupportTickets(userId, role)

            if (role == "admin") {
                refreshAdminData()
            }

            refreshConversations(userId)
        } catch (e: Exception) {
            Log.e("OfiYaRepo", "refreshUserWorkspace error: ${e.message}", e)
        }
    }

    override suspend fun refreshAdminData() {
        if (!SupabaseConfig.isConfigured) return
        try {
            val profilesRes = supabaseClient.getResult(SupabaseConfig.Tables.PROFILES, "select=*&order=created_at.desc", requireAuth = true)
            if (profilesRes.isSuccess && !profilesRes.body.isNullOrBlank()) {
                usersState.value = parseProfilesJson(profilesRes.body)
            }

            val ticketsRes = supabaseClient.getResult(SupabaseConfig.Tables.SUPPORT_TICKETS, "select=*&order=created_at.desc", requireAuth = true)
            if (ticketsRes.isSuccess && !ticketsRes.body.isNullOrBlank()) {
                ticketsState.value = parseTicketsJson(ticketsRes.body)
            }

            val reportsRes = supabaseClient.getResult(SupabaseConfig.Tables.REPORTS, "select=*&order=created_at.desc", requireAuth = true)
            if (reportsRes.isSuccess && !reportsRes.body.isNullOrBlank()) {
                reportsState.value = parseReportsJson(reportsRes.body)
            }
        } catch (e: Exception) {
            Log.e("OfiYaRepo", "refreshAdminData error: ${e.message}", e)
        }
    }

    override fun clearUserWorkspaceData() {
        offlineCache.clearUserScopedCaches(activeCacheUserId)
        activeCacheUserId = null
        _isShowingCachedData.value = false
        requestsState.value = emptyList()
        reviewsState.value = emptyList()
        usersState.value = emptyList()
        ticketsState.value = emptyList()
        supportLoadingState.value = false
        supportLoadErrorState.value = false
        reportsState.value = emptyList()
        favouritesState.value = emptySet()
        chatMessagesState.value = emptyMap()
        allUserMessagesState.value = emptyList()
        chatHasMoreState.value = emptyMap()
        chatLoadingState.value = emptyMap()
        NotificationCenter.clearAll()
    }

    override fun observeCraftsmen(): Flow<List<Craftsman>> = craftsmenState.asStateFlow()

    override suspend fun getCraftsmanById(id: String): Craftsman? {
        return craftsmenState.value.firstOrNull { it.id == id }
    }

    override suspend fun uploadImageAttachment(
        bucket: String,
        objectPath: String,
        bytes: ByteArray,
        mimeType: String
    ): Result<String> {
        val cleanBucket = bucket.trim().trim('/')
        val cleanPath = objectPath.trim().trim('/')
        val privateBuckets = setOf(
            SupabaseConfig.Buckets.JOB_PHOTOS,
            SupabaseConfig.Buckets.CHAT_PHOTOS,
            SupabaseConfig.Buckets.BOOKING_PHOTOS,
            SupabaseConfig.Buckets.VERIFICATION_DOCS,
            SupabaseConfig.Buckets.DIARY_PHOTOS
        )
        var usedBucket = cleanBucket
        var usedPath = cleanPath
        var res = supabaseClient.storageUploadBytes(cleanBucket, cleanPath, bytes, mimeType)
        if (!res.isSuccess && (res.statusCode == 400 || res.statusCode == 404)) {
            if (cleanBucket in privateBuckets && cleanBucket != SupabaseConfig.Buckets.JOB_PHOTOS) {
                usedBucket = SupabaseConfig.Buckets.JOB_PHOTOS
                usedPath = cleanPath
                res = supabaseClient.storageUploadBytes(usedBucket, usedPath, bytes, mimeType)
            } else if (cleanBucket !in privateBuckets && cleanBucket != SupabaseConfig.Buckets.PORTFOLIO) {
                usedBucket = SupabaseConfig.Buckets.PORTFOLIO
                usedPath = cleanPath
                res = supabaseClient.storageUploadBytes(usedBucket, usedPath, bytes, mimeType)
            }
        }
        return if (res.isSuccess) {
            val resolvedUrl = if (usedBucket in privateBuckets) {
                supabaseClient.storageCreateSignedUrl(usedBucket, usedPath, 86400)
                    ?: "${SupabaseConfig.SUPABASE_URL}/storage/v1/object/authenticated/$usedBucket/$usedPath"
            } else {
                "${SupabaseConfig.SUPABASE_URL}/storage/v1/object/public/$usedBucket/$usedPath"
            }
            Result.success(resolvedUrl)
        } else {
            val ref = ErrorReporter.reportAsync(
                kind = "storage_upload",
                errorCode = "ERR_UPLOAD_${res.statusCode}",
                message = res.errorMessage ?: "upload_failed",
                screen = "upload"
            )
            Result.failure(IllegalStateException("ERR_UPLOAD_FAILED:$ref"))
        }
    }

    override suspend fun removeCraftsmanPortfolioImage(craftsmanId: String, imageUrl: String): Result<Unit> {
        val current = craftsmenState.value.firstOrNull { it.id == craftsmanId }
            ?: return Result.failure(IllegalStateException("craftsman_not_found"))
        val updatedPortfolio = current.portfolioImages.filterNot { it == imageUrl }
        val payload = JSONObject().apply {
            put("portfolio_urls", JSONArray(updatedPortfolio))
        }.toString()
        val res = supabaseClient.patchResult(SupabaseConfig.Tables.PROFESSIONALS, "id=eq.$craftsmanId", payload, requireAuth = true)
        return if (res.isSuccess) {
            craftsmenState.value = craftsmenState.value.map { c ->
                if (c.id == craftsmanId) c.copy(portfolioImages = updatedPortfolio) else c
            }
            offlineCache.saveCraftsmen(craftsmenState.value)
            Result.success(Unit)
        } else {
            val ref = ErrorReporter.reportAsync(
                kind = "repo_error",
                errorCode = "ERR_PORTFOLIO_REMOVE_${res.statusCode}",
                message = res.errorMessage ?: "portfolio_remove_failed",
                screen = "pro_profile"
            )
            Result.failure(IllegalStateException("ERR_UPDATE_FAILED:$ref"))
        }
    }

    override suspend fun updateCraftsmanProfile(
        craftsmanId: String,
        bio: String,
        pricePerHour: Double,
        city: String,
        postalCode: String,
        serviceRadiusKm: Double,
        availability: String,
        newPortfolioUrl: String?
    ): Result<Unit> {
        val current = craftsmenState.value.firstOrNull { it.id == craftsmanId }
        val updatedPortfolio = if (!newPortfolioUrl.isNullOrBlank()) {
            ((current?.portfolioImages ?: emptyList()) + newPortfolioUrl.trim()).distinct()
        } else {
            current?.portfolioImages ?: emptyList()
        }
        val cityInfo = SpainData.findCityOrMadrid(city)

        val payload = JSONObject().apply {
            put("bio_es", bio)
            put("hourly_rate_eur", pricePerHour)
            put("city", cityInfo.name)
            put("approx_area_label", cityInfo.name)
            put("approx_lat", cityInfo.latitude)
            put("approx_lng", cityInfo.longitude)
            put("service_radius_km", serviceRadiusKm)
            put("availability", availability)
            put("is_available", availability == "available")
            put("portfolio_urls", JSONArray(updatedPortfolio))
        }.toString()

        val res = supabaseClient.patchResult(SupabaseConfig.Tables.PROFESSIONALS, "id=eq.$craftsmanId", payload, requireAuth = true)
        return if (res.isSuccess) {
            craftsmenState.value = craftsmenState.value.map { c ->
                if (c.id == craftsmanId) {
                    c.copy(
                        bio = bio,
                        pricePerHour = pricePerHour,
                        city = cityInfo.name,
                        province = cityInfo.province,
                        postalCode = postalCode,
                        latitude = cityInfo.latitude,
                        longitude = cityInfo.longitude,
                        serviceRadiusKm = serviceRadiusKm,
                        availability = availability,
                        portfolioImages = updatedPortfolio
                    )
                } else c
            }
            offlineCache.saveCraftsmen(craftsmenState.value)
            Result.success(Unit)
        } else {
            val ref = ErrorReporter.reportAsync(
                kind = "repo_error",
                errorCode = "ERR_PRO_UPDATE_${res.statusCode}",
                message = res.errorMessage ?: "pro_update_failed",
                screen = "pro_profile"
            )
            Result.failure(IllegalStateException("ERR_UPDATE_FAILED:$ref"))
        }
    }

    override fun observeRequestsForClient(clientId: String): Flow<List<ServiceRequest>> {
        return requestsState.map { list ->
            if (clientId.isBlank()) emptyList() else list.filter { it.clientId == clientId }
        }
    }

    override fun observeRequestsForCraftsman(craftsmanId: String): Flow<List<ServiceRequest>> {
        return requestsState.map { list ->
            if (craftsmanId.isBlank()) emptyList() else list.filter { it.craftsmanId == craftsmanId }
        }
    }

    override fun observeAllRequests(): Flow<List<ServiceRequest>> = requestsState.asStateFlow()

    override suspend fun createRequest(request: ServiceRequest): Result<String> {
        val reqId = if (request.id.isNotBlank()) request.id else UUID.randomUUID().toString()
        val code = if (request.completionCode.length == 4) request.completionCode else (1000..9999).random().toString()
        val toSave = request.copy(id = reqId, completionCode = code)

        // DEF-13: Never transmit or persist plaintext completion_code in job_requests/service_requests.
        val payload = JSONObject().apply {
            put("id", reqId)
            put("client_id", toSave.clientId)
            put("client_name", toSave.clientName)
            put("client_phone", toSave.clientPhone)
            put("craftsman_id", toSave.craftsmanId)
            put("craftsman_name", toSave.craftsmanName)
            put("craft", toSave.craft)
            put("title", toSave.title)
            put("description", toSave.description)
            put("city", toSave.city)
            put("postal_code", toSave.postalCode)
            put("address", toSave.address)
            put("preferred_date", toSave.preferredDate)
            put("preferred_time", toSave.preferredTime)
            put("status", toSave.status)
            put("urgency", toSave.urgency)
            put("estimated_price", toSave.estimatedPrice)
            if (toSave.photoUris.isNotEmpty()) {
                put("photo_urls", JSONArray(toSave.photoUris))
            }
        }.toString()

        val res = supabaseClient.postResult(SupabaseConfig.Tables.SERVICE_REQUESTS, payload, upsert = false, requireAuth = true)
        if (!res.isSuccess) {
            val ref = ErrorReporter.reportAsync(
                kind = "booking_create",
                errorCode = "ERR_BOOKING_CREATE_${res.statusCode}",
                message = res.errorMessage ?: "booking_create_failed",
                screen = "booking",
                userId = toSave.clientId,
                role = "client"
            )
            return Result.failure(IllegalStateException("ERR_BOOKING_FAILED:$ref"))
        }

        // Store only salted SHA-256 hash on server via RPC
        val rpcSetPayload = JSONObject()
            .put("p_request_id", reqId)
            .put("p_plain_code", code)
            .toString()
        supabaseClient.rpcResult("set_completion_code", rpcSetPayload, requireAuth = true)

        requestsState.value = listOf(toSave) + requestsState.value

        val (notifTitle, notifBody) = NotificationTemplateHelper.bookingCreatedNotification(
            languageCode = activeLanguageCode(),
            clientName = toSave.clientName,
            title = toSave.title,
            city = toSave.city
        )
        val notifPayload = JSONObject().apply {
            put("id", UUID.randomUUID().toString())
            put("user_id", toSave.craftsmanId)
            put("title", notifTitle)
            put("body", notifBody)
            put("type", "booking_request")
            put("request_id", reqId)
            put("read", false)
        }.toString()
        supabaseClient.postResult(SupabaseConfig.Tables.NOTIFICATIONS, notifPayload, requireAuth = true)

        return Result.success(reqId)
    }

    override suspend fun updateRequestStatus(requestId: String, newStatus: String): Result<Unit> {
        val req = requestsState.value.firstOrNull { it.id == requestId }
        if (newStatus == "accepted" && req != null) {
            val pro = craftsmenState.value.firstOrNull { it.id == req.craftsmanId }
            if (pro != null && !pro.isProAccessAllowed()) {
                return Result.failure(IllegalStateException("subscription_required"))
            }
        }

        val payload = JSONObject().apply { put("status", newStatus) }.toString()
        val res = supabaseClient.patchResult(SupabaseConfig.Tables.SERVICE_REQUESTS, "id=eq.$requestId", payload, requireAuth = true)
        if (!res.isSuccess) {
            val ref = ErrorReporter.reportAsync(
                kind = "request_status",
                errorCode = "ERR_REQ_STATUS_${res.statusCode}",
                message = res.errorMessage ?: "status_update_failed",
                screen = "requests"
            )
            return Result.failure(IllegalStateException("ERR_UPDATE_FAILED:$ref"))
        }

        requestsState.value = requestsState.value.map {
            if (it.id == requestId) it.copy(status = newStatus) else it
        }

        if (req != null) {
            val mappedType = when (newStatus) {
                "accepted" -> "booking_accepted"
                "cancelled" -> "booking_cancelled"
                "completed" -> "booking_completed"
                else -> "request"
            }
            val (notifTitle, notifBody) = NotificationTemplateHelper.bookingStatusNotification(
                languageCode = activeLanguageCode(),
                craftsmanName = req.craftsmanName,
                newStatus = newStatus
            )
            val notifPayload = JSONObject().apply {
                put("id", UUID.randomUUID().toString())
                put("user_id", req.clientId)
                put("title", notifTitle)
                put("body", notifBody)
                put("type", mappedType)
                put("request_id", req.id)
                put("read", false)
            }.toString()
            supabaseClient.postResult(SupabaseConfig.Tables.NOTIFICATIONS, notifPayload, requireAuth = true)
        }

        return Result.success(Unit)
    }

    override suspend fun completeRequestWithCode(requestId: String, enteredCode: String): Result<Unit> {
        val req = requestsState.value.firstOrNull { it.id == requestId }
            ?: return Result.failure(IllegalStateException("request_not_found"))
        val pro = craftsmenState.value.firstOrNull { it.id == req.craftsmanId }
        if (pro != null && !pro.isProAccessAllowed()) {
            return Result.failure(IllegalStateException("subscription_required"))
        }
        // DEF-13: Do not verify completion codes against plaintext client copies; enforce server RPC.
        val rpcPayload = JSONObject()
            .put("p_request_id", requestId)
            .put("p_code", enteredCode.trim())
            .toString()
        val rpcRes = supabaseClient.rpcResult("verify_completion_code", rpcPayload, requireAuth = true)
        if (!rpcRes.isSuccess || rpcRes.body.isNullOrBlank()) {
            return Result.failure(IllegalStateException("invalid_completion_code"))
        }
        val parsed = runCatching { JSONObject(rpcRes.body) }.getOrNull()
        val ok = parsed?.optBoolean("ok", false) == true
        return if (ok) {
            requestsState.value = requestsState.value.map {
                if (it.id == requestId) it.copy(status = "completed") else it
            }
            Result.success(Unit)
        } else {
            val reason = parsed?.optString("reason", "mismatch").orEmpty()
            val errorKey = when (reason) {
                "expired" -> "completion_code_expired"
                "too_many_attempts" -> "completion_code_locked"
                else -> "invalid_completion_code"
            }
            Result.failure(IllegalArgumentException(errorKey))
        }
    }

    override fun observeReviewsForCraftsman(craftsmanId: String): Flow<List<Review>> {
        return reviewsState.map { list ->
            list.filter { it.craftsmanId == craftsmanId }
        }
    }

    override fun observeAllReviews(): Flow<List<Review>> = reviewsState.asStateFlow()

    override suspend fun loadReviewsForCraftsman(craftsmanId: String) {
        if (!SupabaseConfig.isConfigured || craftsmanId.isBlank()) return
        val res = supabaseClient.getResult(
            table = SupabaseConfig.Tables.REVIEWS,
            queryParams = "craftsman_id=eq.$craftsmanId&select=*&order=created_at.desc",
            requireAuth = false
        )
        if (res.isSuccess && !res.body.isNullOrBlank()) {
            val parsed = parseReviewsJson(res.body)
            val others = reviewsState.value.filter { it.craftsmanId != craftsmanId }
            reviewsState.value = parsed + others
        }
    }

    override suspend fun addReview(review: Review): Result<Unit> {
        val revId = if (review.id.isNotBlank()) review.id else UUID.randomUUID().toString()
        val toSave = review.copy(id = revId)

        val payload = JSONObject().apply {
            put("id", revId)
            put("request_id", toSave.requestId)
            put("craftsman_id", toSave.craftsmanId)
            put("client_id", toSave.clientId)
            put("client_name", toSave.clientName)
            put("rating", toSave.rating)
            put("comment", toSave.comment)
            put("craft", toSave.craft)
        }.toString()

        val res = supabaseClient.postResult(SupabaseConfig.Tables.REVIEWS, payload, requireAuth = true)
        if (!res.isSuccess) {
            return Result.failure(IllegalStateException(res.errorMessage ?: "Review failed"))
        }

        reviewsState.value = listOf(toSave) + reviewsState.value
        val craftsmanReviews = reviewsState.value.filter { it.craftsmanId == review.craftsmanId }
        val avg = if (craftsmanReviews.isNotEmpty()) craftsmanReviews.map { it.rating }.average() else 5.0
        val roundedAvg = (avg * 100).toInt() / 100.0

        craftsmenState.value = craftsmenState.value.map {
            if (it.id == review.craftsmanId) it.copy(rating = roundedAvg, reviewCount = craftsmanReviews.size) else it
        }
        return Result.success(Unit)
    }

    override fun observeChatMessages(requestId: String): Flow<List<ChatMessage>> {
        return chatMessagesState.map { map ->
            map[requestId] ?: emptyList()
        }
    }

    override fun observeHasMoreMessages(requestId: String): Flow<Boolean> {
        return chatHasMoreState.map { map -> map[requestId] ?: false }
    }

    override fun observeChatLoading(requestId: String): Flow<Boolean> {
        return chatLoadingState.map { map -> map[requestId] ?: false }
    }

    override fun observeConversations(currentUserId: String): Flow<List<ChatConversation>> {
        return combine(allUserMessagesState, requestsState, craftsmenState) { messages, requests, craftsmen ->
            if (currentUserId.isBlank()) return@combine emptyList()
            buildConversationsList(
                currentUserId = currentUserId,
                messages = messages,
                requests = requests,
                craftsmen = craftsmen
            )
        }
    }

    override fun observeTotalUnreadMessages(currentUserId: String): Flow<Int> {
        return allUserMessagesState.map { messages ->
            if (currentUserId.isBlank()) 0
            else messages.count {
                it.receiverId == currentUserId &&
                    !it.isRead &&
                    it.sendStatus == MessageSendStatus.SENT
            }
        }
    }

    override suspend fun refreshConversations(currentUserId: String) {
        if (!SupabaseConfig.isConfigured || currentUserId.isBlank()) return
        activeCacheUserId = currentUserId
        // DEF-03: Flush durably queued failed/pending messages first on reconnect
        flushPendingMessages(currentUserId)
        val res = supabaseClient.getResult(
            table = SupabaseConfig.Tables.MESSAGES,
            queryParams = "select=*&or=(sender_id.eq.$currentUserId,receiver_id.eq.$currentUserId)&order=created_at.desc&limit=200",
            requireAuth = true
        )
        if (res.isSuccess && !res.body.isNullOrBlank()) {
            val parsed = parseMessagesJson(res.body, "")
            val parsedIds = parsed.map { it.id }.toSet()
            val pendingLocal = allUserMessagesState.value.filter {
                it.sendStatus != MessageSendStatus.SENT && !parsedIds.contains(it.id)
            }
            val merged = (pendingLocal + parsed).distinctBy { it.id }
            allUserMessagesState.value = merged
            offlineCache.saveMessages(currentUserId, merged)
        }
    }

    override suspend fun loadChatMessages(requestId: String, limit: Int) {
        if (!SupabaseConfig.isConfigured || requestId.isBlank()) return
        chatLoadingState.value = chatLoadingState.value.toMutableMap().apply { put(requestId, true) }
        try {
            val res = supabaseClient.getResult(
                table = SupabaseConfig.Tables.MESSAGES,
                queryParams = "request_id=eq.$requestId&select=*&order=created_at.desc&limit=$limit",
                requireAuth = true
            )
            if (res.isSuccess && !res.body.isNullOrBlank()) {
                val arr = JSONArray(res.body)
                val latestChrono = parseMessagesJson(res.body, requestId).reversed()
                val existing = chatMessagesState.value[requestId] ?: emptyList()
                val existingOlder = existing.filter { old ->
                    old.sendStatus == MessageSendStatus.SENT &&
                        latestChrono.none { it.id == old.id } &&
                        (latestChrono.firstOrNull()?.timestampMillis?.let { old.timestampMillis < it } == true)
                }
                val pendingOrFailed = existing.filter { pending ->
                    pending.sendStatus != MessageSendStatus.SENT && latestChrono.none { it.id == pending.id }
                }
                val merged = (existingOlder + latestChrono + pendingOrFailed)
                    .distinctBy { it.id }
                    .sortedBy { it.timestampMillis }

                val updated = chatMessagesState.value.toMutableMap()
                updated[requestId] = merged
                chatMessagesState.value = updated

                // Only initialize hasMore if not already fetched older or if first page returned full page
                val hasMoreMap = chatHasMoreState.value.toMutableMap()
                if (!hasMoreMap.containsKey(requestId) || arr.length() >= limit) {
                    hasMoreMap[requestId] = arr.length() >= limit
                    chatHasMoreState.value = hasMoreMap
                }
            }
        } finally {
            chatLoadingState.value = chatLoadingState.value.toMutableMap().apply { put(requestId, false) }
        }
    }

    override suspend fun loadOlderMessages(requestId: String, limit: Int): Boolean {
        if (!SupabaseConfig.isConfigured || requestId.isBlank()) return false
        val existing = chatMessagesState.value[requestId] ?: emptyList()
        val oldestMillis = existing.firstOrNull { it.sendStatus == MessageSendStatus.SENT && it.timestampMillis > 0L }
            ?.timestampMillis ?: return false
        val beforeIso = IsoDateUtil.millisToIso(oldestMillis)

        chatLoadingState.value = chatLoadingState.value.toMutableMap().apply { put(requestId, true) }
        return try {
            val res = supabaseClient.getResult(
                table = SupabaseConfig.Tables.MESSAGES,
                queryParams = "request_id=eq.$requestId&created_at=lt.$beforeIso&select=*&order=created_at.desc&limit=$limit",
                requireAuth = true
            )
            if (res.isSuccess && !res.body.isNullOrBlank()) {
                val arr = JSONArray(res.body)
                val olderChrono = parseMessagesJson(res.body, requestId).reversed()
                val existingIds = existing.map { it.id }.toSet()
                val uniqueOlder = olderChrono.filter { !existingIds.contains(it.id) }
                val updated = chatMessagesState.value.toMutableMap()
                updated[requestId] = (uniqueOlder + existing).sortedBy { it.timestampMillis }
                chatMessagesState.value = updated
                chatHasMoreState.value = chatHasMoreState.value.toMutableMap().apply {
                    put(requestId, arr.length() >= limit)
                }
                uniqueOlder.isNotEmpty()
            } else {
                false
            }
        } finally {
            chatLoadingState.value = chatLoadingState.value.toMutableMap().apply { put(requestId, false) }
        }
    }

    override suspend fun markConversationMessagesRead(requestId: String, currentUserId: String) {
        if (requestId.isBlank() || currentUserId.isBlank()) return
        val threadMsgs = chatMessagesState.value[requestId] ?: emptyList()
        val hasUnreadInThread = threadMsgs.any { it.receiverId == currentUserId && !it.isRead && it.sendStatus == MessageSendStatus.SENT }
        val hasUnreadInInbox = allUserMessagesState.value.any {
            it.requestId == requestId && it.receiverId == currentUserId && !it.isRead && it.sendStatus == MessageSendStatus.SENT
        }
        if (!hasUnreadInThread && !hasUnreadInInbox) return

        // Optimistically mark read locally for instant badge update
        if (hasUnreadInThread) {
            val updatedMap = chatMessagesState.value.toMutableMap()
            updatedMap[requestId] = threadMsgs.map { msg ->
                if (msg.receiverId == currentUserId && !msg.isRead) msg.copy(isRead = true) else msg
            }
            chatMessagesState.value = updatedMap
        }
        if (hasUnreadInInbox) {
            allUserMessagesState.value = allUserMessagesState.value.map { msg ->
                if (msg.requestId == requestId && msg.receiverId == currentUserId && !msg.isRead) {
                    msg.copy(isRead = true)
                } else msg
            }
        }

        if (!SupabaseConfig.isConfigured) return
        val payload = JSONObject().apply {
            put("is_read", true)
            put("read_at", IsoDateUtil.millisToIso(System.currentTimeMillis()))
        }.toString()
        var res = supabaseClient.patchResult(
            table = SupabaseConfig.Tables.MESSAGES,
            filterQuery = "request_id=eq.$requestId&receiver_id=eq.$currentUserId&is_read=eq.false",
            jsonPayload = payload,
            requireAuth = true
        )
        if (!res.isSuccess && res.statusCode == 400) {
            val minimalIsRead = JSONObject().apply { put("is_read", true) }.toString()
            res = supabaseClient.patchResult(
                table = SupabaseConfig.Tables.MESSAGES,
                filterQuery = "request_id=eq.$requestId&receiver_id=eq.$currentUserId&is_read=eq.false",
                jsonPayload = minimalIsRead,
                requireAuth = true
            )
        }
        if (!res.isSuccess && res.statusCode == 400) {
            val readColPayload = JSONObject().apply { put("read", true) }.toString()
            supabaseClient.patchResult(
                table = SupabaseConfig.Tables.MESSAGES,
                filterQuery = "request_id=eq.$requestId&receiver_id=eq.$currentUserId&read=eq.false",
                jsonPayload = readColPayload,
                requireAuth = true
            )
        }
    }

    override suspend fun sendMessage(message: ChatMessage): Result<Unit> {
        val msgId = if (message.id.isNotBlank()) message.id else UUID.randomUUID().toString()
        if (!inFlightMessageIds.add(msgId)) {
            return Result.success(Unit)
        }
        try {
            val nowMillis = if (message.timestampMillis > 0L) message.timestampMillis else System.currentTimeMillis()
            val pendingMessage = message.copy(
                id = msgId,
                timestampMillis = nowMillis,
                sendStatus = MessageSendStatus.SENDING
            )

            // DEF-03: Persist immediately before network call so process kill never loses draft/pending messages
            upsertLocalMessage(pendingMessage)
            persistMessagesCache(pendingMessage.senderId)

            val payload = JSONObject().apply {
                put("id", msgId)
                put("request_id", pendingMessage.requestId)
                put("sender_id", pendingMessage.senderId)
                put("receiver_id", pendingMessage.receiverId)
                put("sender_name", pendingMessage.senderName)
                put("text", pendingMessage.text)
                put("is_read", false)
                if (pendingMessage.attachmentUrl.isNotBlank()) {
                    put("attachment_url", pendingMessage.attachmentUrl)
                    put("attachment_name", pendingMessage.attachmentName)
                }
            }.toString()

            var res = supabaseClient.postResult(
                table = SupabaseConfig.Tables.MESSAGES,
                jsonPayload = payload,
                upsert = true,
                onConflict = "id",
                requireAuth = true
            )
            if (!res.isSuccess && res.statusCode == 400 && pendingMessage.attachmentUrl.isNotBlank()) {
                val encodedText = buildString {
                    if (pendingMessage.text.isNotBlank()) {
                        append(pendingMessage.text.trim())
                        append("\n")
                    }
                    append("[IMG:${pendingMessage.attachmentUrl}]")
                }
                val fallbackPayload = JSONObject().apply {
                    put("id", msgId)
                    put("request_id", pendingMessage.requestId)
                    put("sender_id", pendingMessage.senderId)
                    put("receiver_id", pendingMessage.receiverId)
                    put("sender_name", pendingMessage.senderName)
                    put("text", encodedText)
                    put("is_read", false)
                }.toString()
                res = supabaseClient.postResult(
                    table = SupabaseConfig.Tables.MESSAGES,
                    jsonPayload = fallbackPayload,
                    upsert = true,
                    onConflict = "id",
                    requireAuth = true
                )
            }
            if (!res.isSuccess) {
                val failedMessage = pendingMessage.copy(sendStatus = MessageSendStatus.FAILED)
                upsertLocalMessage(failedMessage)
                // DEF-03: Persist FAILED state durably to disk so retry survives process kill
                persistMessagesCache(failedMessage.senderId)
                return Result.failure(IllegalStateException(res.errorMessage ?: "Send message failed"))
            }

            val sentMessage = pendingMessage.copy(sendStatus = MessageSendStatus.SENT)
            upsertLocalMessage(sentMessage)
            persistMessagesCache(sentMessage.senderId)

            if (sentMessage.receiverId.isNotBlank()) {
                val notifBody = sentMessage.text.takeIf { it.isNotBlank() }?.take(120)
                    ?: NotificationTemplateHelper.photoAttachmentSummary(activeLanguageCode())
                val notifPayload = JSONObject().apply {
                    put("id", UUID.randomUUID().toString())
                    put("user_id", sentMessage.receiverId)
                    put("title", sentMessage.senderName)
                    put("body", notifBody)
                    put("type", "message")
                    put("request_id", sentMessage.requestId)
                    put("read", false)
                }.toString()
                supabaseClient.postResult(SupabaseConfig.Tables.NOTIFICATIONS, notifPayload, requireAuth = true)
            }

            return Result.success(Unit)
        } finally {
            inFlightMessageIds.remove(msgId)
        }
    }

    override suspend fun retryFailedMessage(requestId: String, messageId: String): Result<Unit> {
        val target = chatMessagesState.value[requestId]?.firstOrNull { it.id == messageId }
            ?: allUserMessagesState.value.firstOrNull { it.id == messageId }
            ?: return Result.failure(IllegalStateException("message_not_found"))
        return sendMessage(target)
    }

    override suspend fun flushPendingMessages(currentUserId: String): Int {
        if (!SupabaseConfig.isConfigured || currentUserId.isBlank()) return 0
        val cached = offlineCache.loadMessages(currentUserId)
        if (allUserMessagesState.value.isEmpty() && cached.isNotEmpty()) {
            allUserMessagesState.value = cached
        }
        val toRetry = (allUserMessagesState.value + cached)
            .filter { it.senderId == currentUserId && it.sendStatus != MessageSendStatus.SENT }
            .distinctBy { it.id }
            .sortedBy { it.timestampMillis }
        var sentCount = 0
        for (msg in toRetry) {
            if (sendMessage(msg).isSuccess) sentCount++
        }
        return sentCount
    }

    private fun persistMessagesCache(fallbackUserId: String) {
        val uid = activeCacheUserId?.takeIf { it.isNotBlank() } ?: fallbackUserId
        if (uid.isNotBlank()) {
            offlineCache.saveMessages(uid, allUserMessagesState.value)
        }
    }

    private fun upsertLocalMessage(msg: ChatMessage) {
        val currentList = chatMessagesState.value[msg.requestId] ?: emptyList()
        val updatedThread = if (currentList.any { it.id == msg.id }) {
            currentList.map { if (it.id == msg.id) msg else it }
        } else {
            (currentList + msg).sortedBy { it.timestampMillis }
        }
        chatMessagesState.value = chatMessagesState.value.toMutableMap().apply {
            put(msg.requestId, updatedThread)
        }

        val currentAll = allUserMessagesState.value
        allUserMessagesState.value = if (currentAll.any { it.id == msg.id }) {
            currentAll.map { if (it.id == msg.id) msg else it }
        } else {
            listOf(msg) + currentAll
        }
    }

    override suspend fun createSupportTicket(ticket: SupportTicket): Result<Unit> {
        val ticketId = if (ticket.id.isNotBlank()) ticket.id else UUID.randomUUID().toString()
        val encodedMessage = SupportTicketHelper.encodeTicketMessage(
            body = ticket.message,
            photoUrl = ticket.photoUrl,
            replies = ticket.replies
        )
        val toSave = ticket.copy(
            id = ticketId,
            message = ticket.message.trim(),
            pendingSync = false
        )

        val payload = JSONObject().apply {
            put("id", ticketId)
            put("user_id", toSave.userId)
            put("name", toSave.userName)
            put("email", toSave.userEmail)
            put("subject", toSave.subject)
            put("message", encodedMessage)
            put("status", toSave.status)
        }.toString()

        val res = supabaseClient.postResult(SupabaseConfig.Tables.SUPPORT_TICKETS, payload, requireAuth = true)
        return if (res.isSuccess) {
            val updated = listOf(toSave) + ticketsState.value.filterNot { it.id == ticketId }
            ticketsState.value = updated
            if (toSave.userId.isNotBlank()) {
                offlineCache.saveSupportTickets(toSave.userId, updated.filterNot { it.pendingSync })
            }
            Result.success(Unit)
        } else {
            val isOfflineOrNetwork = res.errorCode == "network" || res.statusCode <= 0
            if (isOfflineOrNetwork && toSave.userId.isNotBlank()) {
                val queued = toSave.copy(pendingSync = true)
                val currentPending = offlineCache.loadPendingSupportTickets(toSave.userId)
                offlineCache.savePendingSupportTickets(
                    toSave.userId,
                    listOf(queued) + currentPending.filterNot { it.id == ticketId }
                )
                ticketsState.value = listOf(queued) + ticketsState.value.filterNot { it.id == ticketId }
                Result.failure(IllegalStateException("queued_offline"))
            } else {
                val ref = ErrorReporter.reportAsync(
                    kind = "support_ticket",
                    errorCode = "ERR_TICKET_CREATE_${res.statusCode}",
                    message = res.errorMessage ?: "ticket_create_failed",
                    screen = "support",
                    userId = toSave.userId
                )
                Result.failure(IllegalStateException("ERR_TICKET_FAILED:$ref"))
            }
        }
    }

    override fun observeSupportTickets(): Flow<List<SupportTicket>> = ticketsState.asStateFlow()

    override fun observeSupportLoading(): Flow<Boolean> = supportLoadingState.asStateFlow()

    override fun observeSupportLoadError(): Flow<Boolean> = supportLoadErrorState.asStateFlow()

    override suspend fun refreshSupportTickets(userId: String, role: String) {
        if (userId.isBlank()) return
        supportLoadingState.value = true
        supportLoadErrorState.value = false
        val pending = offlineCache.loadPendingSupportTickets(userId)
        val cached = offlineCache.loadSupportTickets(userId)
        if (ticketsState.value.isEmpty() && (pending.isNotEmpty() || cached.isNotEmpty())) {
            ticketsState.value = pending + cached.filterNot { c -> pending.any { p -> p.id == c.id } }
        }
        try {
            val query = if (role == "admin") {
                "select=*&order=created_at.desc&limit=100"
            } else {
                "user_id=eq.$userId&select=*&order=created_at.desc&limit=100"
            }
            val res = supabaseClient.getResult(
                table = SupabaseConfig.Tables.SUPPORT_TICKETS,
                queryParams = query,
                requireAuth = true
            )
            if (res.isSuccess && !res.body.isNullOrBlank()) {
                val remote = parseTicketsJson(res.body)
                if (role != "admin") {
                    offlineCache.saveSupportTickets(userId, remote)
                }
                ticketsState.value = pending + remote.filterNot { r -> pending.any { p -> p.id == r.id } }
            } else {
                supportLoadErrorState.value = true
            }
        } catch (e: Exception) {
            Log.w("OfiYaRepo", "refreshSupportTickets error: ${e.message}")
            supportLoadErrorState.value = true
        } finally {
            supportLoadingState.value = false
        }
    }

    override suspend fun replyToSupportTicket(ticketId: String, reply: SupportTicketReply): Result<Unit> {
        val current = ticketsState.value.firstOrNull { it.id == ticketId }
            ?: return Result.failure(IllegalStateException("ticket_not_found"))
        val cleanBody = reply.body.trim()
        if (cleanBody.isBlank()) return Result.failure(IllegalArgumentException("empty_reply"))
        val finalReply = reply.copy(
            id = reply.id.ifBlank { UUID.randomUUID().toString() },
            body = cleanBody,
            createdAtMillis = System.currentTimeMillis()
        )
        val updatedReplies = current.replies + finalReply
        val nextStatus = if (finalReply.authorRole == "admin" && current.status == "open") "in_review" else current.status
        val encodedMessage = SupportTicketHelper.encodeTicketMessage(
            body = current.message,
            photoUrl = current.photoUrl,
            replies = updatedReplies
        )
        val payload = JSONObject().apply {
            put("message", encodedMessage)
            put("status", nextStatus)
        }.toString()
        val res = supabaseClient.patchResult(
            table = SupabaseConfig.Tables.SUPPORT_TICKETS,
            filterQuery = "id=eq.$ticketId",
            jsonPayload = payload,
            requireAuth = true
        )
        return if (res.isSuccess) {
            val updatedList = ticketsState.value.map {
                if (it.id == ticketId) it.copy(replies = updatedReplies, status = nextStatus) else it
            }
            ticketsState.value = updatedList
            activeCacheUserId?.let { uid ->
                offlineCache.saveSupportTickets(uid, updatedList.filterNot { it.pendingSync })
            }
            Result.success(Unit)
        } else {
            Result.failure(IllegalStateException(res.errorMessage ?: "Ticket reply failed"))
        }
    }

    override suspend fun retryPendingSupportTickets(userId: String): Int {
        if (userId.isBlank()) return 0
        val pending = offlineCache.loadPendingSupportTickets(userId)
        if (pending.isEmpty()) return 0
        val stillPending = mutableListOf<SupportTicket>()
        var syncedCount = 0
        for (ticket in pending) {
            val encodedMessage = SupportTicketHelper.encodeTicketMessage(
                body = ticket.message,
                photoUrl = ticket.photoUrl,
                replies = ticket.replies
            )
            val payload = JSONObject().apply {
                put("id", ticket.id)
                put("user_id", ticket.userId)
                put("name", ticket.userName)
                put("email", ticket.userEmail)
                put("subject", ticket.subject)
                put("message", encodedMessage)
                put("status", ticket.status)
            }.toString()
            val res = supabaseClient.postResult(SupabaseConfig.Tables.SUPPORT_TICKETS, payload, requireAuth = true)
            if (res.isSuccess) {
                syncedCount++
            } else {
                stillPending += ticket
            }
        }
        offlineCache.savePendingSupportTickets(userId, stillPending)
        val syncedIds = pending.filterNot { p -> stillPending.any { it.id == p.id } }.map { it.id }.toSet()
        if (syncedIds.isNotEmpty()) {
            val updated = ticketsState.value.map { t ->
                if (t.id in syncedIds) t.copy(pendingSync = false) else t
            }
            ticketsState.value = updated
            offlineCache.saveSupportTickets(userId, updated.filterNot { it.pendingSync })
        }
        return syncedCount
    }

    override suspend fun resolveSupportTicket(ticketId: String): Result<Unit> {
        val payload = JSONObject().apply { put("status", "resolved") }.toString()
        val res = supabaseClient.patchResult(SupabaseConfig.Tables.SUPPORT_TICKETS, "id=eq.$ticketId", payload, requireAuth = true)
        return if (res.isSuccess) {
            ticketsState.value = ticketsState.value.map {
                if (it.id == ticketId) it.copy(status = "resolved") else it
            }
            activeCacheUserId?.let { uid ->
                offlineCache.saveSupportTickets(uid, ticketsState.value.filterNot { it.pendingSync })
            }
            Result.success(Unit)
        } else {
            Result.failure(IllegalStateException(res.errorMessage ?: "Ticket resolve failed"))
        }
    }

    override fun observeModerationReports(): Flow<List<ModerationReport>> = reportsState.asStateFlow()

    override suspend fun resolveModerationReport(reportId: String): Result<Unit> {
        val payload = JSONObject().apply { put("status", "resolved") }.toString()
        val res = supabaseClient.patchResult(
            table = SupabaseConfig.Tables.REPORTS,
            filterQuery = "id=eq.$reportId",
            jsonPayload = payload,
            requireAuth = true
        )
        return if (res.isSuccess) {
            reportsState.value = reportsState.value.map {
                if (it.id == reportId) it.copy(status = "resolved") else it
            }
            Result.success(Unit)
        } else {
            Result.failure(IllegalStateException(res.errorMessage ?: "Report resolve failed"))
        }
    }

    override fun observeUsers(): Flow<List<UserAccount>> = usersState.asStateFlow()

    override suspend fun updateCraftsmanVerification(craftsmanId: String, verified: Boolean): Result<Unit> {
        val payload = JSONObject().apply { put("is_verified", verified) }.toString()
        val res = supabaseClient.patchResult(SupabaseConfig.Tables.PROFESSIONALS, "id=eq.$craftsmanId", payload, requireAuth = true)
        return if (res.isSuccess) {
            craftsmenState.value = craftsmenState.value.map {
                if (it.id == craftsmanId) it.copy(verified = verified) else it
            }
            Result.success(Unit)
        } else {
            val ref = ErrorReporter.reportAsync(
                kind = "admin_action",
                errorCode = "ERR_VERIFY_PRO_${res.statusCode}",
                message = res.errorMessage ?: "verify_failed",
                screen = "admin"
            )
            Result.failure(IllegalStateException("ERR_UPDATE_FAILED:$ref"))
        }
    }

    override suspend fun updateCraftsmanIban(craftsmanId: String, iban: String): Result<Unit> {
        val normalizedIban = iban.trim().uppercase().replace(" ", "").replace("-", "")
        val payload = JSONObject().apply { put("iban", normalizedIban) }.toString()
        val res = supabaseClient.patchResult(SupabaseConfig.Tables.PROFESSIONALS, "id=eq.$craftsmanId", payload, requireAuth = true)
        return if (res.isSuccess) {
            craftsmenState.value = craftsmenState.value.map {
                if (it.id == craftsmanId) it.copy(iban = normalizedIban) else it
            }
            Result.success(Unit)
        } else {
            val ref = ErrorReporter.reportAsync(
                kind = "repo_error",
                errorCode = "ERR_IBAN_SAVE_${res.statusCode}",
                message = res.errorMessage ?: "iban_save_failed",
                screen = "subscription"
            )
            Result.failure(IllegalStateException("ERR_UPDATE_FAILED:$ref"))
        }
    }

    override suspend fun cancelSubscription(craftsmanId: String): Result<Unit> {
        val subPayload = JSONObject().apply {
            put("status", "cancelled")
            put("has_active_subscription", false)
            put("trial_used", true)
        }.toString()
        val res = supabaseClient.patchResult(
            SupabaseConfig.Tables.SUBSCRIPTIONS,
            "craftsman_id=eq.$craftsmanId",
            subPayload,
            requireAuth = true
        )
        if (!res.isSuccess) {
            val ref = ErrorReporter.reportAsync(
                kind = "subscription",
                errorCode = "ERR_SUB_CANCEL_${res.statusCode}",
                message = res.errorMessage ?: "sub_cancel_failed",
                screen = "subscription"
            )
            return Result.failure(IllegalStateException("ERR_UPDATE_FAILED:$ref"))
        }

        craftsmenState.value = craftsmenState.value.map {
            if (it.id == craftsmanId) {
                it.copy(
                    subscriptionStatus = "cancelled",
                    hasActiveSubscription = false,
                    trialUsed = true
                )
            } else it
        }
        return Result.success(Unit)
    }

    override suspend fun activatePaidSubscription(craftsmanId: String): Result<Unit> {
        // Security & Spain-market rule (v1.14.0): NO one-tap free Pro activation.
        // Submitting requests admin confirmation ("pending") with zero real money movement and blank IBAN.
        val subPayload = JSONObject().apply {
            put("craftsman_id", craftsmanId)
            put("status", "pending")
            put("plan_price_eur", 3.0)
            put("has_active_subscription", false)
            put("trial_used", true)
        }.toString()
        val res = supabaseClient.postResult(
            table = SupabaseConfig.Tables.SUBSCRIPTIONS,
            jsonPayload = subPayload,
            upsert = true,
            onConflict = "craftsman_id",
            requireAuth = true
        )
        if (!res.isSuccess) {
            val ref = ErrorReporter.reportAsync(
                kind = "subscription",
                errorCode = "ERR_SUB_REQUEST_${res.statusCode}",
                message = res.errorMessage ?: "sub_request_failed",
                screen = "subscription"
            )
            return Result.failure(IllegalStateException("ERR_UPDATE_FAILED:$ref"))
        }

        craftsmenState.value = craftsmenState.value.map {
            if (it.id == craftsmanId) {
                it.copy(
                    subscriptionStatus = "pending",
                    hasActiveSubscription = false,
                    trialUsed = true
                )
            } else it
        }
        return Result.success(Unit)
    }

    override fun observeFavourites(): Flow<Set<String>> = favouritesState.asStateFlow()

    override suspend fun toggleFavourite(craftsmanId: String, userId: String): Result<Unit> {
        if (userId.isBlank()) return Result.failure(IllegalStateException("auth_required"))
        val current = favouritesState.value.toMutableSet()
        val adding = !current.contains(craftsmanId)

        return if (adding) {
            val payload = JSONObject().apply {
                put("user_id", userId)
                put("craftsman_id", craftsmanId)
            }.toString()
            val res = supabaseClient.postResult(
                table = SupabaseConfig.Tables.FAVOURITES,
                jsonPayload = payload,
                upsert = true,
                onConflict = "user_id,craftsman_id",
                requireAuth = true
            )
            if (res.isSuccess) {
                current.add(craftsmanId)
                favouritesState.value = current
                Result.success(Unit)
            } else {
                Result.failure(IllegalStateException(res.errorMessage ?: "Favourite add failed"))
            }
        } else {
            val res = supabaseClient.deleteResult(
                table = SupabaseConfig.Tables.FAVOURITES,
                filterQuery = "user_id=eq.$userId&craftsman_id=eq.$craftsmanId",
                requireAuth = true
            )
            if (res.isSuccess) {
                current.remove(craftsmanId)
                favouritesState.value = current
                Result.success(Unit)
            } else {
                Result.failure(IllegalStateException(res.errorMessage ?: "Favourite remove failed"))
            }
        }
    }

    override suspend fun markNotificationRead(userId: String, notificationId: String): Result<Unit> {
        NotificationCenter.markAsRead(notificationId)
        if (userId.isBlank() || notificationId.isBlank()) return Result.success(Unit)
        val payloadRead = JSONObject().apply { put("read", true) }.toString()
        var res = supabaseClient.patchResult(
            table = SupabaseConfig.Tables.NOTIFICATIONS,
            filterQuery = "id=eq.$notificationId&user_id=eq.$userId",
            jsonPayload = payloadRead,
            requireAuth = true
        )
        if (!res.isSuccess && res.statusCode == 400) {
            val payloadIsRead = JSONObject().apply { put("is_read", true) }.toString()
            res = supabaseClient.patchResult(
                table = SupabaseConfig.Tables.NOTIFICATIONS,
                filterQuery = "id=eq.$notificationId&user_id=eq.$userId",
                jsonPayload = payloadIsRead,
                requireAuth = true
            )
        }
        return if (res.isSuccess) Result.success(Unit)
        else Result.failure(IllegalStateException(res.errorMessage ?: "Notification update failed"))
    }

    override suspend fun markAllNotificationsRead(userId: String): Result<Unit> {
        NotificationCenter.markAllAsRead()
        if (userId.isBlank()) return Result.success(Unit)
        val payloadRead = JSONObject().apply { put("read", true) }.toString()
        var res = supabaseClient.patchResult(
            table = SupabaseConfig.Tables.NOTIFICATIONS,
            filterQuery = "user_id=eq.$userId&read=eq.false",
            jsonPayload = payloadRead,
            requireAuth = true
        )
        if (!res.isSuccess && res.statusCode == 400) {
            val payloadIsRead = JSONObject().apply { put("is_read", true) }.toString()
            res = supabaseClient.patchResult(
                table = SupabaseConfig.Tables.NOTIFICATIONS,
                filterQuery = "user_id=eq.$userId&is_read=eq.false",
                jsonPayload = payloadIsRead,
                requireAuth = true
            )
        }
        return if (res.isSuccess) Result.success(Unit)
        else Result.failure(IllegalStateException(res.errorMessage ?: "Notification update failed"))
    }

    override suspend fun saveFcmTokenToProfile(
        userId: String,
        token: String,
        localeCode: String
    ): Result<Unit> {
        val cleanToken = token.trim()
        if (cleanToken.isBlank() || cleanToken == "null") return Result.success(Unit)
        if (userId.isBlank()) {
            // Strict auth.uid() RLS on device_tokens prevents guest writes; defer cleanly until login.
            prefsStore.saveTokenSyncStatus("guest_pending", "guest_session")
            NotificationCenter.updateBackendSyncState("guest_pending", detail = "guest_session")
            return Result.success(Unit)
        }

        val cleanLocale = NotificationTemplateHelper.normalizeLang(localeCode)
        val nowIso = IsoDateUtil.millisToIso(System.currentTimeMillis())
        NotificationCenter.updateBackendSyncState("syncing")
        prefsStore.saveTokenSyncStatus("syncing")

        val fullPayload = buildDeviceTokenUpsertJson(
            userId = userId,
            fcmToken = cleanToken,
            locale = cleanLocale,
            appVersion = BuildConfig.VERSION_NAME,
            deviceModel = Build.MODEL.orEmpty().take(80),
            deviceManufacturer = Build.MANUFACTURER.orEmpty().take(60),
            nowIso = nowIso
        )

        var deviceRes = supabaseClient.postResult(
            table = SupabaseConfig.Tables.DEVICE_TOKENS,
            jsonPayload = fullPayload,
            upsert = true,
            onConflict = DEVICE_TOKENS_CONFLICT_COLUMN,
            requireAuth = true
        )

        // Retry transient failures with short backoff
        var attempt = 1
        while (!deviceRes.isSuccess && (deviceRes.statusCode <= 0 || deviceRes.statusCode == 429 || deviceRes.statusCode >= 500) && attempt < 3) {
            delay(attempt * 500L)
            deviceRes = supabaseClient.postResult(
                table = SupabaseConfig.Tables.DEVICE_TOKENS,
                jsonPayload = fullPayload,
                upsert = true,
                onConflict = DEVICE_TOKENS_CONFLICT_COLUMN,
                requireAuth = true
            )
            attempt++
        }

        // Graceful fallback if optional v1.16.0 columns (device_model/locale/is_active) are not yet migrated
        if (!deviceRes.isSuccess && deviceRes.statusCode == 400) {
            val minimalPayload = buildMinimalDeviceTokenUpsertJson(
                userId = userId,
                fcmToken = cleanToken,
                nowIso = nowIso
            )
            deviceRes = supabaseClient.postResult(
                table = SupabaseConfig.Tables.DEVICE_TOKENS,
                jsonPayload = minimalPayload,
                upsert = true,
                onConflict = DEVICE_TOKENS_CONFLICT_COLUMN,
                requireAuth = true
            )
        }

        // Verify-after-write via GET so UI never reports false-synced
        var verified = false
        if (deviceRes.isSuccess) {
            val encodedToken = java.net.URLEncoder.encode(cleanToken, "UTF-8")
            val verifyRes = supabaseClient.getResult(
                table = SupabaseConfig.Tables.DEVICE_TOKENS,
                queryParams = "user_id=eq.$userId&fcm_token=eq.$encodedToken&select=id,fcm_token,updated_at&limit=1",
                requireAuth = true
            )
            verified = verifyRes.isSuccess && !verifyRes.body.isNullOrBlank() &&
                runCatching { JSONArray(verifyRes.body).length() > 0 }.getOrDefault(false)
        }

        // Best-effort profile mirror (fcm_token + optional language)
        val profilePayload = JSONObject().apply {
            put("fcm_token", cleanToken)
            put("language", cleanLocale)
        }.toString()
        var profileRes = supabaseClient.patchResult(
            SupabaseConfig.Tables.PROFILES,
            "id=eq.$userId",
            profilePayload,
            requireAuth = true
        )
        if (!profileRes.isSuccess && profileRes.statusCode == 400) {
            val fallbackProfile = JSONObject().apply { put("fcm_token", cleanToken) }.toString()
            profileRes = supabaseClient.patchResult(
                SupabaseConfig.Tables.PROFILES,
                "id=eq.$userId",
                fallbackProfile,
                requireAuth = true
            )
        }

        return if (deviceRes.isSuccess && verified) {
            val syncedAt = System.currentTimeMillis()
            prefsStore.saveTokenSyncStatus("synced", detail = "verified", syncedAtMillis = syncedAt)
            NotificationCenter.updateBackendSyncState("synced", detail = "verified", syncedAtMillis = syncedAt)
            Result.success(Unit)
        } else if (deviceRes.isSuccess || profileRes.isSuccess) {
            val syncedAt = System.currentTimeMillis()
            val detail = if (deviceRes.isSuccess) "upsert_ok" else "profile_only_http_${deviceRes.statusCode}"
            prefsStore.saveTokenSyncStatus("synced", detail = detail, syncedAtMillis = syncedAt)
            NotificationCenter.updateBackendSyncState("synced", detail = detail, syncedAtMillis = syncedAt)
            Result.success(Unit)
        } else {
            val code = "HTTP_${deviceRes.statusCode.takeIf { it > 0 } ?: profileRes.statusCode}"
            val rawDetail = listOfNotNull(
                deviceRes.errorCode?.takeIf { it.isNotBlank() },
                deviceRes.errorMessage?.takeIf { it.isNotBlank() } ?: profileRes.errorMessage
            ).joinToString(": ").ifBlank { "device_tokens sync failed" }
            val safeDetail = rawDetail.replace(cleanToken, NotificationCenter.maskTokenForDisplay(cleanToken)).take(160)
            prefsStore.saveTokenSyncStatus("failed", detail = "$code $safeDetail")
            NotificationCenter.updateBackendSyncState("failed", errorCode = code, detail = safeDetail)
            ErrorReporter.reportAsync(
                kind = "fcm_sync",
                errorCode = "ERR_FCM_SYNC_$code",
                exceptionType = "PostgrestHttp",
                message = safeDetail,
                screen = "notifications",
                userId = userId
            )
            Result.failure(IllegalStateException("$code: $safeDetail"))
        }
    }

    override suspend fun unregisterFcmToken(userId: String, token: String): Result<Unit> {
        if (userId.isBlank()) return Result.success(Unit)
        val clearProfile = JSONObject().apply { put("fcm_token", "") }.toString()
        val profileRes = supabaseClient.patchResult(
            SupabaseConfig.Tables.PROFILES,
            "id=eq.$userId",
            clearProfile,
            requireAuth = true
        )
        val cleanToken = token.trim()
        val deleteDeviceOk = if (cleanToken.isNotBlank()) {
            supabaseClient.deleteResult(
                table = SupabaseConfig.Tables.DEVICE_TOKENS,
                filterQuery = "user_id=eq.$userId&fcm_token=eq.${java.net.URLEncoder.encode(cleanToken, "UTF-8")}",
                requireAuth = true
            ).isSuccess
        } else true
        prefsStore.saveTokenSyncStatus("idle", detail = "")
        NotificationCenter.updateBackendSyncState("idle", detail = "")
        return if (profileRes.isSuccess || deleteDeviceOk) {
            Result.success(Unit)
        } else {
            Result.failure(IllegalStateException("FCM unregister failed"))
        }
    }

    override suspend fun syncDeviceLocale(userId: String, token: String, localeCode: String): Result<Unit> {
        if (userId.isBlank()) return Result.success(Unit)
        val cleanLocale = NotificationTemplateHelper.normalizeLang(localeCode)
        val profileRes = supabaseClient.patchResult(
            table = SupabaseConfig.Tables.PROFILES,
            filterQuery = "id=eq.$userId",
            jsonPayload = JSONObject().put("language", cleanLocale).toString(),
            requireAuth = true
        )
        val cleanToken = token.trim()
        return if (cleanToken.isNotBlank()) {
            saveFcmTokenToProfile(userId, cleanToken, cleanLocale)
        } else if (profileRes.isSuccess || profileRes.statusCode == 400) {
            Result.success(Unit)
        } else {
            Result.failure(IllegalStateException("HTTP_${profileRes.statusCode}"))
        }
    }

    override suspend fun sendTestPushViaEdgeFunction(
        userId: String,
        token: String,
        languageCode: String
    ): Result<String> {
        if (userId.isBlank()) return Result.failure(IllegalStateException("auth_required"))
        val lang = NotificationTemplateHelper.normalizeLang(languageCode)
        val title = NotificationTemplateHelper.testNotificationTitle(lang)
        val body = NotificationTemplateHelper.testNotificationBody(lang)
        val payload = JSONObject().apply {
            put("userId", userId)
            if (token.isNotBlank()) put("token", token.trim())
            put("type", "system")
            put("language", lang)
            put("isTest", true)
            put("title", title)
            put("body", body)
        }.toString()
        val res = supabaseClient.invokeEdgeFunctionResult(
            functionName = CANONICAL_PUSH_FUNCTION,
            jsonPayload = payload,
            requireAuth = true
        )
        return if (res.isSuccess) {
            val sentCount = runCatching { JSONObject(res.body.orEmpty()).optInt("sent", 0) }.getOrDefault(0)
            val reason = runCatching { JSONObject(res.body.orEmpty()).optString("reason", "") }.getOrDefault("")
            Result.success("HTTP_${res.statusCode}:sent=$sentCount${if (reason.isNotBlank()) "($reason)" else ""}")
        } else {
            Result.failure(IllegalStateException("HTTP_${res.statusCode}: ${res.errorMessage ?: res.errorCode ?: "edge_error"}"))
        }
    }

    override suspend fun pollUnreadNotifications(userId: String, userRole: String): List<OfiYaNotification> {
        return NotificationPollJobService.pollUnreadNotificationsOnce(
            context = context,
            supabaseClient = supabaseClient,
            userId = userId,
            userRole = userRole
        )
    }

    override suspend fun checkAppUpdate(currentVersionCode: Int): AppVersionInfo? {
        return when (val res = checkAppUpdateDetailed(currentVersionCode)) {
            is AppUpdateFetchResult.Found -> res.info
            else -> null
        }
    }

    override suspend fun checkAppUpdateDetailed(currentVersionCode: Int): AppUpdateFetchResult {
        if (!SupabaseConfig.isConfigured) return AppUpdateFetchResult.Error
        // Live app_versions table columns: version_code, version_name, apk_url, force_update, apk_sha256, apk_size.
        // Do NOT filter by platform=eq.android (column does not exist on live table).
        val res = supabaseClient.getResult(
            table = SupabaseConfig.Tables.APP_VERSIONS,
            queryParams = "order=version_code.desc&limit=5&select=*",
            requireAuth = false
        )
        if (!res.isSuccess) {
            return if (res.errorCode == "network" || res.statusCode <= 0) {
                AppUpdateFetchResult.Offline
            } else {
                ErrorReporter.reportAsync(
                    kind = "update_check",
                    errorCode = "ERR_UPDATE_CHECK_${res.statusCode}",
                    message = res.errorMessage ?: "app_versions query failed",
                    screen = "update"
                )
                AppUpdateFetchResult.Error
            }
        }
        if (res.body.isNullOrBlank()) return AppUpdateFetchResult.UpToDate
        return try {
            val arr = JSONArray(res.body)
            var best: AppVersionInfo? = null
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val remoteCode = obj.optInt("version_code", 0)
                val downloadUrl = obj.optNonNullString("apk_url")
                    .ifBlank { obj.optNonNullString("download_url") }
                    .trim()
                val candidate = UpdateManager.buildUpdateCandidate(
                    currentVersionCode = currentVersionCode,
                    remoteVersionCode = remoteCode,
                    remoteVersionName = obj.optNonNullString("version_name", "$remoteCode.0").ifBlank { "$remoteCode.0" },
                    downloadUrl = downloadUrl,
                    releaseNotesEs = obj.optNonNullString("release_notes_es").ifBlank { obj.optNonNullString("release_notes") },
                    releaseNotesCa = obj.optNonNullString("release_notes_ca"),
                    releaseNotesEn = obj.optNonNullString("release_notes_en").ifBlank { obj.optNonNullString("release_notes") },
                    isMandatory = obj.optBoolean("force_update", obj.optBoolean("is_mandatory", false)),
                    releaseNotesFr = obj.optNonNullString("release_notes_fr").ifBlank { obj.optNonNullString("release_notes") },
                    apkSha256 = obj.optNonNullString("apk_sha256").ifBlank { obj.optNonNullString("sha256") },
                    apkSizeBytes = obj.optLong("apk_size", 0L)
                )
                if (candidate != null && (best == null || candidate.versionCode > best.versionCode)) {
                    best = candidate
                }
            }
            if (best != null) AppUpdateFetchResult.Found(best) else AppUpdateFetchResult.UpToDate
        } catch (e: Exception) {
            Log.w("OfiYaRepo", "checkAppUpdate parse error: ${e.message}")
            AppUpdateFetchResult.Error
        }
    }

    private fun parseCraftsmenJson(json: String): List<Craftsman> {
        val arr = JSONArray(json)
        val result = mutableListOf<Craftsman>()
        val now = System.currentTimeMillis()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val portfolioArr = obj.optJSONArray("portfolio_urls") ?: obj.optJSONArray("portfolio_images")
            val portfolio = mutableListOf<String>()
            if (portfolioArr != null) {
                for (j in 0 until portfolioArr.length()) {
                    val url = portfolioArr.optString(j)
                    if (url.isNotBlank() && url != "null") portfolio.add(url)
                }
            }

            val tradeIdsArr = obj.optJSONArray("trade_ids")
            val firstTrade = if (tradeIdsArr != null && tradeIdsArr.length() > 0) {
                tradeIdsArr.optString(0).takeIf { it.isNotBlank() && it != "null" }.orEmpty()
            } else ""

            val trialStart = IsoDateUtil.parseIsoToMillis(obj.optNonNullString("trial_started_at"))
            val periodEndIso = obj.optNonNullString("trial_ends_at")
                .ifBlank { obj.optNonNullString("current_period_end") }
                .ifBlank { obj.optNonNullString("subscription_ends_at") }
            val trialEnd = IsoDateUtil.parseIsoToMillis(periodEndIso)
            val rawStatus = obj.optNonNullString("subscription_status", "trial").ifBlank { "trial" }
            val effectiveDaysLeft = if (trialEnd > now) {
                ceil((trialEnd - now).toDouble() / (24.0 * 60.0 * 60.0 * 1000.0)).toInt()
            } else 0
            val resolvedStatus = if ((rawStatus == "trial" || rawStatus == "active" || rawStatus == "paid") && trialEnd > 0L && now > trialEnd) {
                "expired"
            } else {
                rawStatus
            }
            val resolvedActive = obj.optBoolean("has_active_subscription", true) &&
                (resolvedStatus == "active" || resolvedStatus == "paid" || resolvedStatus == "trial")

            val craftsmanId = obj.optNonNullString("id")
            val rawExactLat = if (obj.has("latitude") && !obj.isNull("latitude")) obj.optDouble("latitude", Double.NaN) else Double.NaN
            val rawExactLng = if (obj.has("longitude") && !obj.isNull("longitude")) obj.optDouble("longitude", Double.NaN) else Double.NaN
            val rawApproxLat = if (obj.has("approx_lat") && !obj.isNull("approx_lat")) obj.optDouble("approx_lat", Double.NaN) else Double.NaN
            val rawApproxLng = if (obj.has("approx_lng") && !obj.isNull("approx_lng")) obj.optDouble("approx_lng", Double.NaN) else Double.NaN

            val baseLat = when {
                rawApproxLat.isFinite() -> rawApproxLat
                rawExactLat.isFinite() -> rawExactLat
                else -> 40.4168
            }
            val baseLng = when {
                rawApproxLng.isFinite() -> rawApproxLng
                rawExactLng.isFinite() -> rawExactLng
                else -> -3.7038
            }
            // DEF-10: Guarantee displayed pin coords differ from exact coords by 550m-950m
            val needsFuzz = (!rawApproxLat.isFinite() || !rawApproxLng.isFinite()) ||
                (rawExactLat.isFinite() && rawExactLng.isFinite() && rawApproxLat == rawExactLat && rawApproxLng == rawExactLng)
            val safePoint = if (needsFuzz) {
                OfiYaV115Features.fuzzCoordinates(baseLat, baseLng, craftsmanId.ifBlank { obj.optNonNullString("full_name") })
            } else {
                OfiYaV115Features.GeoPoint(baseLat, baseLng)
            }
            val lat = safePoint.latitude
            val lng = safePoint.longitude
            val rate = when {
                obj.has("hourly_rate") && !obj.isNull("hourly_rate") -> obj.optDouble("hourly_rate", 35.0)
                obj.has("hourly_rate_eur") && !obj.isNull("hourly_rate_eur") -> obj.optDouble("hourly_rate_eur", 35.0)
                else -> obj.optDouble("price_per_hour", 35.0)
            }
            val revCount = when {
                obj.has("reviews_count") && !obj.isNull("reviews_count") -> obj.optInt("reviews_count", 0)
                obj.has("rating_count") && !obj.isNull("rating_count") -> obj.optInt("rating_count", 0)
                else -> obj.optInt("review_count", 0)
            }
            val verifiedFlag = when {
                obj.has("is_verified") && !obj.isNull("is_verified") -> obj.optBoolean("is_verified", false)
                else -> obj.optBoolean("verified", false)
            }
            val avail = obj.optNonNullString("availability").ifBlank {
                if (obj.has("is_available") && !obj.isNull("is_available") && !obj.optBoolean("is_available", true)) {
                    "busy"
                } else "available"
            }

            result.add(
                Craftsman(
                    id = obj.optNonNullString("id"),
                    userId = obj.optNonNullString("user_id").ifBlank { obj.optNonNullString("id") },
                    name = obj.optNonNullString("full_name").ifBlank { obj.optNonNullString("name") },
                    craft = obj.optNonNullString("craft").ifBlank { firstTrade }.ifBlank { "plumber" },
                    bio = obj.optNonNullString("bio").ifBlank { obj.optNonNullString("bio_es") },
                    city = obj.optNonNullString("city", "Madrid").ifBlank { "Madrid" },
                    province = obj.optNonNullString("province", "Madrid").ifBlank { "Madrid" },
                    postalCode = obj.optNonNullString("postal_code", "28001").ifBlank { "28001" },
                    address = obj.optNonNullString("service_area")
                        .ifBlank { obj.optNonNullString("approx_area_label") }
                        .ifBlank { obj.optNonNullString("address") },
                    latitude = if (lat.isFinite()) lat else 40.4168,
                    longitude = if (lng.isFinite()) lng else -3.7038,
                    rating = obj.optDouble("rating", obj.optDouble("rating_avg", 5.0)).takeIf { it.isFinite() } ?: 5.0,
                    reviewCount = revCount,
                    pricePerHour = rate.takeIf { it.isFinite() } ?: 35.0,
                    verified = verifiedFlag,
                    availability = avail,
                    yearsExperience = obj.optInt("years_experience", obj.optInt("experience_years", 1)),
                    phone = obj.optNonNullString("phone").ifBlank { obj.optNonNullString("business_phone") },
                    portfolioImages = portfolio,
                    serviceRadiusKm = obj.optDouble("service_radius_km", 35.0).takeIf { it.isFinite() } ?: 35.0,
                    hasActiveSubscription = resolvedActive,
                    subscriptionStatus = resolvedStatus,
                    trialStartedAtMillis = trialStart,
                    trialEndsAtMillis = trialEnd,
                    trialUsed = obj.optBoolean("trial_used", true),
                    trialDaysRemaining = effectiveDaysLeft,
                    iban = obj.optNonNullString("iban", "")
                )
            )
        }
        return result
    }

    private fun parseRequestsJson(json: String): List<ServiceRequest> {
        val arr = JSONArray(json)
        val result = mutableListOf<ServiceRequest>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            result.add(
                ServiceRequest(
                    id = obj.optString("id"),
                    clientId = obj.optString("client_id"),
                    clientName = obj.optString("client_name"),
                    clientPhone = obj.optString("client_phone"),
                    craftsmanId = obj.optString("craftsman_id"),
                    craftsmanName = obj.optString("craftsman_name"),
                    craft = obj.optString("craft", "plumber"),
                    title = obj.optString("title"),
                    description = obj.optString("description"),
                    city = obj.optString("city", "Madrid"),
                    postalCode = obj.optString("postal_code", "28001"),
                    address = obj.optString("address"),
                    preferredDate = obj.optString("preferred_date"),
                    preferredTime = obj.optString("preferred_time"),
                    urgency = obj.optString("urgency", "normal"),
                    status = obj.optString("status", "pending"),
                    completionCode = "",
                    estimatedPrice = obj.optDouble("estimated_price", 60.0),
                    createdAtMillis = IsoDateUtil.parseIsoToMillis(obj.optString("created_at"))
                )
            )
        }
        return result
    }

    private fun parseReviewsJson(json: String): List<Review> {
        val arr = JSONArray(json)
        val result = mutableListOf<Review>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            result.add(
                Review(
                    id = obj.optString("id"),
                    requestId = obj.optString("request_id"),
                    craftsmanId = obj.optString("craftsman_id"),
                    clientId = obj.optString("client_id"),
                    clientName = obj.optString("client_name"),
                    rating = obj.optInt("rating", 5),
                    comment = obj.optString("comment"),
                    craft = obj.optString("craft"),
                    createdAtMillis = IsoDateUtil.parseIsoToMillis(obj.optString("created_at"))
                )
            )
        }
        return result
    }

    private fun parseMessagesJson(json: String, fallbackReqId: String): List<ChatMessage> =
        parseMessagesJsonInternal(json, fallbackReqId)

    companion object {
        const val DEVICE_TOKENS_CONFLICT_COLUMN = "fcm_token"
        const val CANONICAL_PUSH_FUNCTION = "send-fcm-push"

        fun buildDeviceTokenUpsertJson(
            userId: String,
            fcmToken: String,
            locale: String,
            appVersion: String,
            deviceModel: String,
            deviceManufacturer: String,
            nowIso: String
        ): String = JSONObject().apply {
            put("user_id", userId.trim())
            put("fcm_token", fcmToken.trim())
            put("platform", "android")
            put("device_model", deviceModel.trim().take(80))
            put("device_manufacturer", deviceManufacturer.trim().take(60))
            put("app_version", appVersion.trim())
            put("locale", NotificationTemplateHelper.normalizeLang(locale))
            put("is_active", true)
            put("last_seen_at", nowIso)
            put("updated_at", nowIso)
        }.toString()

        fun buildMinimalDeviceTokenUpsertJson(
            userId: String,
            fcmToken: String,
            nowIso: String
        ): String = JSONObject().apply {
            put("user_id", userId.trim())
            put("fcm_token", fcmToken.trim())
            put("platform", "android")
            put("updated_at", nowIso)
        }.toString()

        fun isCompletionCodeValid(expectedCode: String, enteredCode: String): Boolean {
            val expected = expectedCode.trim()
            val entered = enteredCode.trim()
            return expected.isNotEmpty() && entered.isNotEmpty() && expected == entered
        }

        private fun JSONObject.optNonNullString(key: String, fallback: String = ""): String {
            if (!has(key) || isNull(key)) return fallback
            val value = optString(key, fallback)
            return if (value == "null") fallback else value
        }

        private val INLINE_IMG_REGEX = Regex("\\[IMG:(https?://[^\\]\\s]+)]")

        internal fun extractAttachmentFromText(rawText: String, explicitUrl: String): Pair<String, String> {
            if (explicitUrl.isNotBlank()) {
                val cleaned = rawText.replace(INLINE_IMG_REGEX, "").trim()
                return cleaned to explicitUrl.trim()
            }
            val match = INLINE_IMG_REGEX.find(rawText)
            return if (match != null) {
                val extractedUrl = match.groupValues[1].trim()
                val cleanedText = rawText.replace(INLINE_IMG_REGEX, "").trim()
                cleanedText to extractedUrl
            } else {
                rawText to ""
            }
        }

        internal fun parseMessagesJsonInternal(json: String, fallbackReqId: String): List<ChatMessage> {
            val arr = JSONArray(json)
            val result = mutableListOf<ChatMessage>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val reqId = obj.optNonNullString("request_id")
                    .ifBlank { obj.optNonNullString("job_request_id") }
                    .ifBlank { fallbackReqId }
                val rawText = obj.optNonNullString("text")
                    .ifBlank { obj.optNonNullString("body") }
                    .ifBlank { obj.optNonNullString("message") }
                val explicitUrl = obj.optNonNullString("attachment_url")
                    .ifBlank { obj.optNonNullString("image_url") }
                val (cleanText, finalUrl) = extractAttachmentFromText(rawText, explicitUrl)
                val attachmentName = obj.optNonNullString("attachment_name")
                val readFlag = if (obj.has("is_read") && !obj.isNull("is_read")) {
                    obj.optBoolean("is_read", false)
                } else {
                    obj.optBoolean("read", false)
                }
                result.add(
                    ChatMessage(
                        id = obj.optNonNullString("id"),
                        requestId = reqId,
                        senderId = obj.optNonNullString("sender_id"),
                        receiverId = obj.optNonNullString("receiver_id"),
                        senderName = obj.optNonNullString("sender_name"),
                        text = cleanText,
                        attachmentUrl = finalUrl,
                        attachmentName = attachmentName,
                        timestampMillis = IsoDateUtil.parseIsoToMillis(obj.optNonNullString("created_at")),
                        isRead = readFlag,
                        sendStatus = MessageSendStatus.SENT
                    )
                )
            }
            return result
        }

        internal fun parseNotificationsJsonInternal(json: String): List<OfiYaNotification> {
            val arr = JSONArray(json)
            val result = mutableListOf<OfiYaNotification>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val body = obj.optNonNullString("body").ifBlank { obj.optNonNullString("message") }
                val readFlag = if (obj.has("read") && !obj.isNull("read")) {
                    obj.optBoolean("read", false)
                } else {
                    obj.optBoolean("is_read", false)
                }
                result.add(
                    OfiYaNotification(
                        id = obj.optNonNullString("id"),
                        userId = obj.optNonNullString("user_id"),
                        title = obj.optNonNullString("title"),
                        body = body,
                        type = obj.optNonNullString("type", "system").ifBlank { "system" },
                        requestId = obj.optNonNullString("request_id").ifBlank { obj.optNonNullString("job_request_id") },
                        read = readFlag,
                        timestampMillis = IsoDateUtil.parseIsoToMillis(obj.optNonNullString("created_at"))
                    )
                )
            }
            return result
        }

        fun buildConversationsList(
            currentUserId: String,
            messages: List<ChatMessage>,
            requests: List<ServiceRequest>,
            craftsmen: List<Craftsman>
        ): List<ChatConversation> {
            val groupedByReq = messages.groupBy { it.requestId }
            val reqMap = requests.associateBy { it.id }
            val craftsmanMap = craftsmen.associateBy { it.id }
            val craftsmanByUserMap = craftsmen.associateBy { it.userId }

            val allReqIds = (groupedByReq.keys + reqMap.keys).filter { it.isNotBlank() }.distinct()
            return allReqIds.mapNotNull { reqId ->
                val threadMsgs = groupedByReq[reqId].orEmpty().sortedByDescending { it.timestampMillis }
                val latest = threadMsgs.firstOrNull()
                val req = reqMap[reqId]

                if (latest == null && req == null) return@mapNotNull null

                val peerId = when {
                    req != null -> if (req.clientId == currentUserId) req.craftsmanId else req.clientId
                    latest != null -> if (latest.senderId == currentUserId) latest.receiverId else latest.senderId
                    else -> ""
                }
                val directCraftsmanId = if (reqId.startsWith("direct_")) {
                    reqId.removePrefix("direct_").substringBefore("_")
                } else {
                    ""
                }
                val craftsman = craftsmanMap[peerId]
                    ?: craftsmanByUserMap[peerId]
                    ?: craftsmanMap[directCraftsmanId]

                val peerNameFromMsgs = threadMsgs.firstOrNull {
                    it.senderId != currentUserId && it.senderName.isNotBlank()
                }?.senderName

                val peerName = when {
                    req != null -> if (req.clientId == currentUserId) req.craftsmanName else req.clientName
                    !peerNameFromMsgs.isNullOrBlank() -> peerNameFromMsgs
                    craftsman != null -> craftsman.name
                    else -> "OfiYa"
                }

                val peerPhone = when {
                    req != null -> if (req.clientId == currentUserId) (craftsman?.phone ?: "") else req.clientPhone
                    craftsman != null -> craftsman.phone
                    else -> ""
                }

                val unreadCount = threadMsgs.count {
                    it.receiverId == currentUserId &&
                        !it.isRead &&
                        it.sendStatus == MessageSendStatus.SENT
                }

                ChatConversation(
                    requestId = reqId,
                    peerId = peerId.ifBlank { craftsman?.userId?.ifBlank { craftsman.id }.orEmpty() },
                    peerName = peerName.ifBlank { "OfiYa" },
                    peerPhone = peerPhone,
                    craft = req?.craft ?: craftsman?.craft ?: "plumber",
                    lastMessage = latest?.let { msg ->
                        msg.text.ifBlank { if (msg.attachmentUrl.isNotBlank()) "📷" else "" }
                    } ?: req?.title.orEmpty(),
                    lastTimestampMillis = latest?.timestampMillis ?: req?.createdAtMillis ?: 0L,
                    unreadCount = unreadCount,
                    requestTitle = req?.title.orEmpty(),
                    requestStatus = req?.status.orEmpty()
                )
            }.sortedByDescending { it.lastTimestampMillis }
        }
    }

    private fun parseNotificationsJson(json: String): List<OfiYaNotification> =
        parseNotificationsJsonInternal(json)

    private fun parseReportsJson(json: String): List<ModerationReport> {
        val arr = JSONArray(json)
        val result = mutableListOf<ModerationReport>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            result.add(
                ModerationReport(
                    id = obj.optNonNullString("id"),
                    reporterName = obj.optNonNullString("reporter_name").ifBlank { obj.optNonNullString("reporter_id") },
                    targetName = obj.optNonNullString("target_name").ifBlank { obj.optNonNullString("target_type") },
                    reason = obj.optNonNullString("reason"),
                    details = obj.optNonNullString("details").ifBlank { obj.optNonNullString("description") },
                    status = obj.optNonNullString("status", "open").ifBlank { "open" },
                    createdAtMillis = IsoDateUtil.parseIsoToMillis(obj.optNonNullString("created_at"))
                )
            )
        }
        return result
    }

    private fun parseProfilesJson(json: String): List<UserAccount> {
        val arr = JSONArray(json)
        val result = mutableListOf<UserAccount>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val notifEnabled = if (obj.has("notifications_opt_out") && !obj.isNull("notifications_opt_out")) {
                !obj.optBoolean("notifications_opt_out", false)
            } else {
                obj.optBoolean("notifications_enabled", true)
            }
            result.add(
                UserAccount(
                    id = obj.optNonNullString("id"),
                    email = obj.optNonNullString("email"),
                    displayName = obj.optNonNullString("full_name").ifBlank { obj.optNonNullString("display_name") },
                    role = obj.optNonNullString("role", "client").ifBlank { "client" },
                    photoUrl = obj.optNonNullString("avatar_url").ifBlank { obj.optNonNullString("photo_url") },
                    phoneNumber = obj.optNonNullString("phone_number"),
                    city = obj.optNonNullString("city", "Madrid").ifBlank { "Madrid" },
                    postalCode = obj.optNonNullString("postal_code", "28001").ifBlank { "28001" },
                    fcmToken = obj.optNonNullString("fcm_token"),
                    notificationsEnabled = notifEnabled,
                    createdAtMillis = IsoDateUtil.parseIsoToMillis(obj.optNonNullString("created_at"))
                )
            )
        }
        return result
    }

    private fun parseTicketsJson(json: String): List<SupportTicket> {
        val arr = JSONArray(json)
        val result = mutableListOf<SupportTicket>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val decoded = SupportTicketHelper.decodeTicketMessage(obj.optNonNullString("message"))
            val adminReply = obj.optNonNullString("admin_reply")
            val combinedReplies = if (adminReply.isNotBlank() && decoded.replies.none { it.body == adminReply }) {
                decoded.replies + SupportTicketReply(
                    id = "admin_${obj.optNonNullString("id")}",
                    authorName = NotificationTemplateHelper.supportTeamAuthorName(activeLanguageCode()),
                    authorRole = "admin",
                    body = adminReply,
                    createdAtMillis = IsoDateUtil.parseIsoToMillis(obj.optNonNullString("updated_at"))
                )
            } else {
                decoded.replies
            }
            result.add(
                SupportTicket(
                    id = obj.optNonNullString("id"),
                    userId = obj.optNonNullString("user_id"),
                    userName = obj.optNonNullString("name").ifBlank { obj.optNonNullString("user_name") },
                    userEmail = obj.optNonNullString("email").ifBlank { obj.optNonNullString("user_email") },
                    subject = obj.optNonNullString("subject"),
                    category = obj.optNonNullString("category", "technical").ifBlank { "technical" },
                    message = decoded.body,
                    status = obj.optNonNullString("status", "open").ifBlank { "open" },
                    photoUrl = decoded.photoUrl,
                    replies = combinedReplies,
                    pendingSync = false,
                    createdAtMillis = IsoDateUtil.parseIsoToMillis(obj.optNonNullString("created_at"))
                )
            )
        }
        return result
    }
}
