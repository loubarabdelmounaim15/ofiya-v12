package com.example

import android.app.Activity
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.example.auth.AuthErrorKey
import com.example.auth.AuthManager
import com.example.auth.GoogleSignInOutcome
import com.example.auth.SessionTokenStore
import com.example.data.AppUpdateFetchResult
import com.example.data.OfiYaRepository
import com.example.data.SupabaseOfiYaRepository
import com.example.data.SupabaseV23Client
import com.example.data.V23Result
import com.example.localization.AppLanguage
import com.example.model.AdminAppVersionEntry
import com.example.model.AdminSubscriptionEntry
import com.example.model.AppVersionInfo
import com.example.model.ChatMessage
import com.example.model.Review
import com.example.model.ServiceRequest
import com.example.model.SupportTicket
import com.example.model.SupportTicketReply
import com.example.model.UserAccount
import com.example.notifications.NotificationCategory
import com.example.notifications.NotificationCenter
import com.example.notifications.NotificationDestination
import com.example.notifications.NotificationPollJobService
import com.example.notifications.NotificationPolicyEngine
import com.example.notifications.NotificationPreferences
import com.example.notifications.NotificationPreferencesStore
import com.example.notifications.NotificationTemplateHelper
import com.example.notifications.OfiYaNotification
import com.example.notifications.OfiYaNotificationTypes
import com.example.notifications.PushDeepLink
import com.example.supabase.SupabaseClient
import com.example.supabase.SupabaseConfig
import com.example.supabase.SupabaseRealtimeClient
import com.example.update.ApkUpdateState
import com.example.update.ManualUpdateCheckStatus
import com.example.update.UpdateManager
import com.example.v5.ChatAttachmentHelper
import com.example.v5.ErrorReporter
import com.example.v5.OfiYaV116LandingHelper
import com.example.v5.PreparedPhotoAttachment
import android.net.Uri
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed class NavRoute {
    object Splash : NavRoute()
    object LanguagePicker : NavRoute()
    object Onboarding : NavRoute()
    object Auth : NavRoute()
    object Main : NavRoute()
    data class CraftsmanDetail(val craftsmanId: String) : NavRoute()
    data class NewBooking(val craftsmanId: String) : NavRoute()
    data class Chat(
        val reqId: String,
        val title: String,
        val phone: String,
        val peerId: String
    ) : NavRoute()
    object CraftsmanSubscription : NavRoute()
    object Notifications : NavRoute()
    object Favourites : NavRoute()
    object Conversations : NavRoute()
    object TradesDirectory : NavRoute()
    object CustomerV23Hub : NavRoute()
    data class ProV23Hub(val initialTab: String = "diary") : NavRoute()
    object AdminV23Queues : NavRoute()
}

class OfiYaViewModel(
    application: Application,
    private val savedStateHandle: SavedStateHandle
) : AndroidViewModel(application) {

    private val tokenStore = SessionTokenStore(application)
    private var refreshCallback: (suspend (force: Boolean) -> Boolean)? = null
    private val supabaseClient = SupabaseClient(
        accessTokenProvider = { tokenStore.accessToken },
        onUnauthorizedRefresh = { force -> refreshCallback?.invoke(force) ?: false }
    )
    val authManager: AuthManager = AuthManager(application, tokenStore, supabaseClient).also { mgr ->
        refreshCallback = { force -> mgr.refreshSessionIfNeeded(force) }
    }
    val repository: OfiYaRepository = SupabaseOfiYaRepository(application, supabaseClient)
    val v23Client: SupabaseV23Client = SupabaseV23Client(supabaseClient)

    val updateManager: UpdateManager = UpdateManager(application)

    private val realtimeClient = SupabaseRealtimeClient(
        accessTokenProvider = { tokenStore.accessToken },
        onMessagesChanged = { changedReqId ->
            val route = _currentRoute.value
            if (route is NavRoute.Chat && (changedReqId == null || changedReqId == route.reqId)) {
                repository.loadChatMessages(route.reqId)
            }
            currentUser.value?.id?.let { uid ->
                repository.refreshConversations(uid)
            }
        }
    )

    val isRealtimeConnected: StateFlow<Boolean> = realtimeClient.isConnected
    val downloadState: StateFlow<ApkUpdateState> = updateManager.downloadState

    val currentUser: StateFlow<UserAccount?> = authManager.currentUser
    val currentLanguage: StateFlow<AppLanguage> = authManager.currentLanguage
    val hasSeenOnboarding: StateFlow<Boolean> = authManager.hasSeenOnboarding
    val reducedMotionEnabled: StateFlow<Boolean> = authManager.reducedMotionEnabled
    val authLoading: StateFlow<Boolean> = authManager.isLoading
    val authError: StateFlow<AuthErrorKey> = authManager.authError
    val authErrorDetail: StateFlow<String?> = authManager.authErrorDetail
    val authInfoNeedsEmailCheck: StateFlow<Boolean> = authManager.authInfoNeedsEmailCheck

    val isCatalogLoading: StateFlow<Boolean> = repository.isLoading
    val hasCatalogError: StateFlow<Boolean> = repository.hasLoadError
    val isShowingCachedData: StateFlow<Boolean> = repository.isShowingCachedData
    val lastSyncMillis: StateFlow<Long> = repository.lastSyncMillis

    private val _selectedTab = MutableStateFlow(savedStateHandle.get<Int>(KEY_SELECTED_TAB) ?: 0)
    val selectedTab: StateFlow<Int> = _selectedTab.asStateFlow()

    private val _currentRoute = MutableStateFlow(restoreSavedRoute())
    val currentRoute: StateFlow<NavRoute> = _currentRoute.asStateFlow()

    private val _appUpdateInfo = MutableStateFlow<AppVersionInfo?>(null)
    val appUpdateInfo: StateFlow<AppVersionInfo?> = _appUpdateInfo.asStateFlow()

    private val _updateDismissed = MutableStateFlow(false)
    val updateDismissed: StateFlow<Boolean> = _updateDismissed.asStateFlow()

    private val _manualUpdateCheckStatus = MutableStateFlow(ManualUpdateCheckStatus.IDLE)
    val manualUpdateCheckStatus: StateFlow<ManualUpdateCheckStatus> = _manualUpdateCheckStatus.asStateFlow()

    private val _actionErrorKey = MutableStateFlow<String?>(null)
    val actionErrorKey: StateFlow<String?> = _actionErrorKey.asStateFlow()

    private val _pendingTradeSearch = MutableStateFlow<String?>(null)
    val pendingTradeSearch: StateFlow<String?> = _pendingTradeSearch.asStateFlow()

    private val _isGuestMode = MutableStateFlow(false)
    val isGuestMode: StateFlow<Boolean> = _isGuestMode.asStateFlow()

    private val _landingBaseUrl = MutableStateFlow(OfiYaV116LandingHelper.DEFAULT_PLACEHOLDER_URL)
    val landingBaseUrl: StateFlow<String> = _landingBaseUrl.asStateFlow()

    private val _landingSaving = MutableStateFlow(false)
    val landingSaving: StateFlow<Boolean> = _landingSaving.asStateFlow()

    private val notifPrefsStore = NotificationPreferencesStore(application)
    private val _notificationPrefs = MutableStateFlow(notifPrefsStore.load())
    val notificationPrefs: StateFlow<NotificationPreferences> = _notificationPrefs.asStateFlow()

    private val _testPushFeedback = MutableStateFlow<String?>(null)
    val testPushFeedback: StateFlow<String?> = _testPushFeedback.asStateFlow()

    private var chatPollingJob: Job? = null
    private var activeAuthJob: Job? = null
    @Volatile
    private var googleBrowserFallbackUsedForAttempt = false
    private var lastSyncedUserId: String? = null
    private var lastSyncedFcmToken: String? = null
    private var lastUpdateCheckMs: Long = 0L
    private var lastNotificationPollMs: Long = 0L
    private val routeBackStack = ArrayDeque<NavRoute>()
    private val globalExceptionHandler = ErrorReporter.createCoroutineExceptionHandler(
        screen = "viewmodel",
        onUnhandled = { _ -> _actionErrorKey.value = "network" }
    )

    init {
        ErrorReporter.init(application)
        val savedSyncStatus = notifPrefsStore.getLastTokenSyncStatus()
        if (savedSyncStatus != "idle") {
            NotificationCenter.updateBackendSyncState(
                syncState = savedSyncStatus,
                detail = notifPrefsStore.getLastTokenSyncDetail(),
                syncedAtMillis = notifPrefsStore.getLastTokenSyncMillis().takeIf { it > 0L }
            )
        }
        NotificationCenter.initFcm(application)
        val initialRoute = _currentRoute.value
        if (initialRoute is NavRoute.Chat) {
            startChatPolling(initialRoute.reqId)
        }
        viewModelScope.launch(globalExceptionHandler) {
            // Check Supabase app_versions immediately pre-login without waiting for Remote Config
            launch { checkForUpdates(manual = false) }
            launch { repository.refreshPublicCatalog() }
            launch {
                runCatching { ErrorReporter.uploadPendingErrors(supabaseClient) }
            }
            launch {
                val restored = authManager.restoreSession()
                if (restored != null && _currentRoute.value is NavRoute.Auth) {
                    navigateTo(NavRoute.Main, clearBackStack = true)
                } else if (restored == null && isAuthenticatedRoute(_currentRoute.value)) {
                    navigateTo(NavRoute.Auth, clearBackStack = true)
                }
            }
        }

        // Watch authenticated user changes & automatically load/clear workspace data + Realtime socket
        viewModelScope.launch(globalExceptionHandler) {
            currentUser.collect { user ->
                if (user != null) {
                    realtimeClient.connect()
                    NotificationPollJobService.scheduleIfNeeded(getApplication())
                    if (lastSyncedUserId != user.id) {
                        lastSyncedUserId = user.id
                        repository.refreshPublicCatalog()
                        repository.refreshUserWorkspace(user.id, user.role)
                        pollNotificationsNow(force = true)
                        val activeToken = NotificationCenter.fcmToken.value
                        if (activeToken.isNotBlank()) {
                            syncFcmTokenIfNeeded(activeToken)
                        }
                        launch {
                            runCatching {
                                ErrorReporter.uploadPendingErrors(supabaseClient, user.id, user.role)
                            }
                        }
                    }
                } else {
                    lastSyncedUserId = null
                    realtimeClient.disconnect()
                    NotificationPollJobService.cancel(getApplication())
                    repository.clearUserWorkspaceData()
                    val activeToken = NotificationCenter.fcmToken.value
                    if (activeToken.isNotBlank()) {
                        syncFcmTokenIfNeeded(activeToken)
                    }
                }
            }
        }
    }

    fun checkUpdatesManually() {
        viewModelScope.launch(globalExceptionHandler) {
            checkForUpdates(manual = true)
        }
    }

    fun checkForUpdatesOnResume() {
        val now = System.currentTimeMillis()
        // Throttle automatic ON_RESUME checks to once every 5 minutes
        if (now - lastUpdateCheckMs < 5L * 60L * 1000L) return
        viewModelScope.launch(globalExceptionHandler) {
            checkForUpdates(manual = false)
        }
    }

    private suspend fun checkForUpdates(manual: Boolean) {
        lastUpdateCheckMs = System.currentTimeMillis()
        if (manual) {
            _manualUpdateCheckStatus.value = ManualUpdateCheckStatus.CHECKING
        }
        try {
            // 1. Primary source: Supabase app_versions checked directly pre-login (never waits on Remote Config).
            val sbResult = runCatching {
                repository.checkAppUpdateDetailed(BuildConfig.VERSION_CODE)
            }.getOrDefault(AppUpdateFetchResult.Offline)

            val sbCandidate = (sbResult as? AppUpdateFetchResult.Found)?.info
            if (sbCandidate != null) {
                val snoozed = updateManager.isSnoozed(sbCandidate.versionCode)
                _appUpdateInfo.value = sbCandidate
                _updateDismissed.value = !UpdateManager.shouldShowUpdateDialog(sbCandidate, snoozed, manual)
                if (manual) {
                    _manualUpdateCheckStatus.value = ManualUpdateCheckStatus.UPDATE_FOUND
                }
                return
            }

            // 2. Secondary fallback: Firebase Remote Config (optional if Supabase returned UpToDate/Error).
            val rcCandidate = if (sbResult !is AppUpdateFetchResult.Offline) {
                runCatching {
                    updateManager.fetchRemoteConfigCandidate(
                        currentVersionCode = BuildConfig.VERSION_CODE,
                        forceRefresh = manual
                    )
                }.getOrNull()
            } else null

            val best = UpdateManager.pickBestUpdateCandidate(
                currentVersionCode = BuildConfig.VERSION_CODE,
                remoteConfigCandidate = rcCandidate,
                supabaseCandidate = sbCandidate
            )
            if (best != null) {
                val snoozed = updateManager.isSnoozed(best.versionCode)
                _appUpdateInfo.value = best
                _updateDismissed.value = !UpdateManager.shouldShowUpdateDialog(best, snoozed, manual)
                if (manual) {
                    _manualUpdateCheckStatus.value = ManualUpdateCheckStatus.UPDATE_FOUND
                }
            } else if (manual) {
                _manualUpdateCheckStatus.value = when (sbResult) {
                    is AppUpdateFetchResult.Offline -> ManualUpdateCheckStatus.OFFLINE
                    is AppUpdateFetchResult.Error -> ManualUpdateCheckStatus.ERROR
                    else -> ManualUpdateCheckStatus.UP_TO_DATE
                }
            }
        } catch (_: Exception) {
            if (manual) {
                _manualUpdateCheckStatus.value = ManualUpdateCheckStatus.OFFLINE
            }
        }
    }

    fun downloadAndInstallUpdate() {
        val info = _appUpdateInfo.value ?: return
        viewModelScope.launch(globalExceptionHandler) {
            updateManager.downloadAndInstallApk(info.downloadUrl, info.apkSha256)
        }
    }

    fun cancelUpdateDownload() {
        updateManager.cancelDownload()
    }

    fun retryInstallIfPermitted() {
        val fallbackUrl = _appUpdateInfo.value?.downloadUrl.orEmpty()
        when (val state = updateManager.downloadState.value) {
            is ApkUpdateState.NeedsInstallPermission -> {
                updateManager.launchInstallerForFile(state.apkFile, fallbackUrl)
            }
            is ApkUpdateState.ReadyToInstall -> {
                updateManager.launchInstallerForFile(state.apkFile, fallbackUrl)
            }
            else -> Unit
        }
    }

    fun openInstallUnknownAppsSettings() {
        updateManager.openInstallUnknownAppsSettings()
    }

    fun dismissOptionalUpdate() {
        val info = _appUpdateInfo.value
        if (info != null && !info.isMandatory) {
            updateManager.snoozeOptionalUpdate(info.versionCode)
            _updateDismissed.value = true
            updateManager.resetDownloadState()
        }
    }

    fun clearActionError() {
        _actionErrorKey.value = null
    }

    fun openTradeSearch(query: String) {
        _pendingTradeSearch.value = query.trim().ifBlank { null }
        selectTab(0)
        navigateTo(NavRoute.Main)
    }

    fun consumePendingTradeSearch() {
        _pendingTradeSearch.value = null
    }

    private fun isAuthenticatedRoute(route: NavRoute): Boolean =
        route !is NavRoute.Splash &&
            route !is NavRoute.LanguagePicker &&
            route !is NavRoute.Onboarding &&
            route !is NavRoute.Auth

    fun navigateTo(route: NavRoute, clearBackStack: Boolean = false) {
        val current = _currentRoute.value
        if (clearBackStack || route is NavRoute.Main || route is NavRoute.Auth || route is NavRoute.Splash) {
            routeBackStack.clear()
        } else if (current != route && isAuthenticatedRoute(current)) {
            if (routeBackStack.lastOrNull() != current) {
                routeBackStack.addLast(current)
                while (routeBackStack.size > 16) routeBackStack.removeFirst()
            }
        }
        _currentRoute.value = route
        persistRoute(route)
        if (route is NavRoute.Chat) {
            startChatPolling(route.reqId)
        } else {
            stopChatPolling()
        }
    }

    fun navigateBack() {
        val prev = if (routeBackStack.isNotEmpty()) routeBackStack.removeLast() else NavRoute.Main
        _currentRoute.value = prev
        persistRoute(prev)
        if (prev is NavRoute.Chat) {
            startChatPolling(prev.reqId)
        } else {
            stopChatPolling()
        }
    }

    fun selectTab(index: Int) {
        _selectedTab.value = index
        savedStateHandle[KEY_SELECTED_TAB] = index
    }

    fun onSplashFinished() {
        // Avoid overriding restored route after rotation if user already left Splash
        if (_currentRoute.value !is NavRoute.Splash) return
        val next = when {
            currentUser.value != null -> NavRoute.Main
            !authManager.hasSavedLanguage() -> NavRoute.LanguagePicker
            !hasSeenOnboarding.value -> NavRoute.Onboarding
            else -> NavRoute.Auth
        }
        navigateTo(next)
    }

    fun completeLanguagePicker(language: AppLanguage) {
        setLanguage(language)
        val next = when {
            currentUser.value != null -> NavRoute.Main
            !hasSeenOnboarding.value -> NavRoute.Onboarding
            else -> NavRoute.Auth
        }
        navigateTo(next, clearBackStack = true)
    }

    fun setLanguage(language: AppLanguage) {
        authManager.setLanguage(language)
        val user = currentUser.value
        val activeToken = NotificationCenter.fcmToken.value
        if (user != null) {
            viewModelScope.launch(globalExceptionHandler) {
                repository.syncDeviceLocale(user.id, activeToken, language.code)
            }
        }
    }

    fun setReducedMotion(enabled: Boolean) {
        authManager.setReducedMotion(enabled)
    }

    fun loadLandingBaseUrl() {
        viewModelScope.launch(globalExceptionHandler) {
            when (val res = v23Client.fetchLandingBaseUrl()) {
                is V23Result.Ok -> {
                    _landingBaseUrl.value = res.data.ifBlank { OfiYaV116LandingHelper.DEFAULT_PLACEHOLDER_URL }
                }
                is V23Result.Err -> Unit
            }
        }
    }

    fun saveLandingBaseUrl(rawUrl: String, onDone: (Result<String>) -> Unit = {}) {
        val normalized = OfiYaV116LandingHelper.normalizeBaseUrl(rawUrl)
        if (!OfiYaV116LandingHelper.isValidLandingBaseUrl(normalized)) {
            onDone(Result.failure(IllegalArgumentException("invalid_landing_url")))
            return
        }
        viewModelScope.launch(globalExceptionHandler) {
            _landingSaving.value = true
            try {
                when (val res = v23Client.saveLandingBaseUrl(normalized, currentUser.value?.id)) {
                    is V23Result.Ok -> {
                        _landingBaseUrl.value = normalized
                        onDone(Result.success(normalized))
                    }
                    is V23Result.Err -> {
                        onDone(Result.failure(IllegalStateException(res.message)))
                    }
                }
            } finally {
                _landingSaving.value = false
            }
        }
    }

    fun onOnboardingFinished() {
        authManager.completeOnboarding()
        navigateTo(if (currentUser.value != null || _isGuestMode.value) NavRoute.Main else NavRoute.Auth)
    }

    fun enterGuestMode() {
        _isGuestMode.value = true
        selectTab(0)
        navigateTo(NavRoute.Main, clearBackStack = true)
    }

    fun exitGuestModeToAuth() {
        _isGuestMode.value = false
        navigateTo(NavRoute.Auth)
    }

    fun signInWithEmail(email: String, password: String) {
        viewModelScope.launch {
            val res = authManager.signInWithEmail(email, password)
            if (res.isSuccess) {
                _isGuestMode.value = false
                val user = res.getOrNull()
                val tab = if (user?.role == "craftsman" || user?.role == "admin") 3 else 0
                selectTab(tab)
                navigateTo(NavRoute.Main)
            }
        }
    }

    fun signUpWithEmail(
        role: String,
        fullName: String,
        email: String,
        password: String,
        phone: String,
        city: String,
        postalCode: String,
        craft: String,
        hourlyRate: Double
    ) {
        viewModelScope.launch {
            val res = authManager.signUpWithEmail(
                role = role,
                fullName = fullName,
                email = email,
                password = password,
                phone = phone,
                city = city,
                postalCode = postalCode,
                craft = craft,
                hourlyRate = hourlyRate
            )
            if (res.isSuccess) {
                val user = res.getOrNull()
                val tab = if (user?.role == "craftsman") 3 else 0
                selectTab(tab)
                navigateTo(NavRoute.Main)
            }
        }
    }

    fun signInWithGoogle(activity: Activity, role: String, clearStateFirst: Boolean = false) {
        if (activeAuthJob?.isActive == true) return
        googleBrowserFallbackUsedForAttempt = false
        activeAuthJob = viewModelScope.launch {
            when (val outcome = authManager.signInWithGoogle(
                activity = activity,
                role = role,
                clearStateFirst = clearStateFirst,
                allowBrowserFallback = true
            )) {
                is GoogleSignInOutcome.Success -> {
                    googleBrowserFallbackUsedForAttempt = false
                    val tab = if (outcome.user.role == "craftsman" || outcome.user.role == "admin") 3 else 0
                    selectTab(tab)
                    navigateTo(NavRoute.Main, clearBackStack = true)
                }
                GoogleSignInOutcome.FallbackToBrowser -> {
                    if (!googleBrowserFallbackUsedForAttempt) {
                        googleBrowserFallbackUsedForAttempt = true
                        launchGoogleBrowserOAuth(activity, role)
                    } else {
                        authManager.setAuthErrorDetail(
                            AuthErrorKey.GOOGLE_UNAVAILABLE,
                            "Browser fallback already attempted for this sign-in"
                        )
                    }
                }
                GoogleSignInOutcome.CancelledByCaller -> Unit
                is GoogleSignInOutcome.Failed -> Unit
            }
        }
    }

    fun cancelActiveAuth() {
        activeAuthJob?.cancel()
        activeAuthJob = null
        googleBrowserFallbackUsedForAttempt = false
        authManager.resetLoadingState()
        authManager.clearAuthFeedback()
    }

    fun launchGoogleBrowserOAuth(activity: Activity, role: String): Boolean {
        authManager.clearAuthFeedback()
        val intent = authManager.buildGoogleBrowserOAuthIntent(role) ?: return false
        return try {
            activity.startActivity(intent)
            true
        } catch (e: Exception) {
            // Fallback to plain ACTION_VIEW without Custom Tabs extras if launcher rejects bundle
            try {
                val fallbackIntent = android.content.Intent(
                    android.content.Intent.ACTION_VIEW,
                    intent.data
                ).addCategory(android.content.Intent.CATEGORY_BROWSABLE)
                activity.startActivity(fallbackIntent)
                true
            } catch (e2: Exception) {
                authManager.setAuthErrorDetail(
                    AuthErrorKey.GOOGLE_UNAVAILABLE,
                    "No browser available for OAuth fallback: ${e2.javaClass.simpleName}: ${e2.message}"
                )
                false
            }
        }
    }

    fun handleOAuthCallbackUri(rawUri: String?) {
        if (rawUri.isNullOrBlank()) return
        googleBrowserFallbackUsedForAttempt = false
        activeAuthJob?.cancel()
        activeAuthJob = viewModelScope.launch {
            val res = authManager.handleOAuthRedirectUri(rawUri) ?: return@launch
            if (res.isSuccess) {
                val user = res.getOrNull()
                val tab = if (user?.role == "craftsman" || user?.role == "admin") 3 else 0
                selectTab(tab)
                navigateTo(NavRoute.Main, clearBackStack = true)
            } else {
                navigateTo(NavRoute.Auth)
            }
        }
    }

    fun signOut() {
        val uid = currentUser.value?.id.orEmpty()
        val activeFcm = NotificationCenter.fcmToken.value.ifBlank { currentUser.value?.fcmToken.orEmpty() }
        activeAuthJob?.cancel()
        activeAuthJob = null
        stopChatPolling()
        realtimeClient.disconnect()
        lastSyncedUserId = null
        lastSyncedFcmToken = null
        viewModelScope.launch {
            if (uid.isNotBlank()) {
                runCatching { repository.unregisterFcmToken(uid, activeFcm) }
            }
            NotificationCenter.deleteTokenOnLogout(getApplication())
            authManager.signOut()
        }
        _isGuestMode.value = false
        _actionErrorKey.value = null
        _pendingTradeSearch.value = null
        selectTab(0)
        navigateTo(NavRoute.Auth, clearBackStack = true)
    }

    fun signOutAllSessions() {
        val uid = currentUser.value?.id.orEmpty()
        val activeFcm = NotificationCenter.fcmToken.value.ifBlank { currentUser.value?.fcmToken.orEmpty() }
        activeAuthJob?.cancel()
        activeAuthJob = null
        stopChatPolling()
        realtimeClient.disconnect()
        lastSyncedUserId = null
        lastSyncedFcmToken = null
        viewModelScope.launch {
            if (uid.isNotBlank()) {
                runCatching { repository.unregisterFcmToken(uid, activeFcm) }
            }
            NotificationCenter.deleteTokenOnLogout(getApplication())
            authManager.signOutAllSessions()
        }
        _isGuestMode.value = false
        _actionErrorKey.value = null
        _pendingTradeSearch.value = null
        selectTab(0)
        navigateTo(NavRoute.Auth, clearBackStack = true)
    }

    fun refreshAll() {
        viewModelScope.launch {
            repository.refreshPublicCatalog()
            currentUser.value?.let { user ->
                repository.refreshUserWorkspace(user.id, user.role)
            }
        }
    }

    fun syncFcmTokenIfNeeded(token: String) {
        val clean = token.trim()
        if (clean.isBlank() || clean == "null") return
        val user = currentUser.value
        val langCode = currentLanguage.value.code
        if (user == null) {
            viewModelScope.launch(globalExceptionHandler) {
                repository.saveFcmTokenToProfile("", clean, langCode)
            }
            return
        }
        val tokenKey = "${user.id}:$clean:$langCode"
        if (lastSyncedFcmToken == tokenKey) return
        lastSyncedFcmToken = tokenKey
        viewModelScope.launch {
            val res = repository.saveFcmTokenToProfile(user.id, clean, langCode)
            if (res.isSuccess) {
                authManager.updateFcmToken(clean)
            } else {
                // Allow retry on next trigger if backend sync failed
                if (lastSyncedFcmToken == tokenKey) lastSyncedFcmToken = null
            }
        }
    }

    fun retryFcmTokenFetch() {
        lastSyncedFcmToken = null
        NotificationCenter.initFcm(getApplication(), forceRefresh = true)
        val current = NotificationCenter.fcmToken.value
        if (current.isNotBlank()) {
            syncFcmTokenIfNeeded(current)
        }
    }

    fun updateUserRole(newRole: String) {
        viewModelScope.launch {
            authManager.updateUserRole(newRole)
        }
    }

    fun updateNotificationPreferences(newPrefs: NotificationPreferences) {
        notifPrefsStore.save(newPrefs)
        _notificationPrefs.value = newPrefs
        val user = currentUser.value ?: return
        authManager.toggleNotifications(newPrefs.globalEnabled)
        viewModelScope.launch(globalExceptionHandler) {
            val payload = org.json.JSONObject()
                .put("notifications_opt_out", !newPrefs.globalEnabled)
                .put("notification_prefs", org.json.JSONObject(notifPrefsStore.toOptOutPayloadJson()))
                .toString()
            val res = supabaseClient.patchResult(
                table = SupabaseConfig.Tables.PROFILES,
                filterQuery = "id=eq.${user.id}",
                jsonPayload = payload,
                requireAuth = true
            )
            if (!res.isSuccess && res.statusCode == 400) {
                supabaseClient.patchResult(
                    table = SupabaseConfig.Tables.PROFILES,
                    filterQuery = "id=eq.${user.id}",
                    jsonPayload = org.json.JSONObject().put("notifications_opt_out", !newPrefs.globalEnabled).toString(),
                    requireAuth = true
                )
            }
        }
    }

    fun sendTestNotification() {
        val lang = currentLanguage.value.code
        val title = NotificationTemplateHelper.testNotificationTitle(lang)
        val body = NotificationTemplateHelper.testNotificationBody(lang)
        val localNotif = OfiYaNotification(
            userId = currentUser.value?.id.orEmpty(),
            title = title,
            body = body,
            type = OfiYaNotificationTypes.UPDATE_AVAILABLE,
            category = NotificationCategory.ALERTS.id,
            locale = lang
        )
        NotificationCenter.addNotification(localNotif)
        NotificationCenter.showLocalNotification(
            context = getApplication(),
            title = title,
            message = body,
            channelId = NotificationCenter.CHANNEL_ALERTS,
            type = OfiYaNotificationTypes.SYSTEM
        )

        val user = currentUser.value
        if (user == null) {
            _testPushFeedback.value = "local_only"
            return
        }
        viewModelScope.launch(globalExceptionHandler) {
            _testPushFeedback.value = "sending"
            val edgeRes = repository.sendTestPushViaEdgeFunction(
                userId = user.id,
                token = NotificationCenter.fcmToken.value,
                languageCode = lang
            )
            _testPushFeedback.value = if (edgeRes.isSuccess) {
                "edge_ok|${edgeRes.getOrDefault("ok")}"
            } else {
                "edge_err|${edgeRes.exceptionOrNull()?.message ?: "error"}"
            }
        }
    }

    fun pollNotificationsNow(force: Boolean = false) {
        val user = currentUser.value ?: return
        val now = System.currentTimeMillis()
        if (!force && now - lastNotificationPollMs < 20_000L) return
        lastNotificationPollMs = now
        viewModelScope.launch(globalExceptionHandler) {
            repository.pollUnreadNotifications(user.id, user.role)
        }
    }

    fun handleDeepLink(deepLink: PushDeepLink?) {
        if (deepLink == null || currentUser.value == null) return
        viewModelScope.launch {
            currentUser.value?.let { repository.refreshUserWorkspace(it.id, it.role) }
            val role = currentUser.value?.role ?: "client"
            val dest = NotificationTemplateHelper.resolveDestination(
                type = deepLink.type,
                userRole = role,
                requestId = deepLink.requestId,
                craftsmanId = deepLink.craftsmanId,
                searchQuery = deepLink.searchQuery
            )
            navigateToNotificationDestination(dest, deepLink.senderName, deepLink.senderPhone)
        }
    }

    fun navigateToNotificationDestination(
        dest: NotificationDestination,
        fallbackName: String = "",
        fallbackPhone: String = ""
    ) {
        when (dest.routeKey) {
            "chat" -> {
                if (dest.requestId.isNotBlank()) {
                    navigateTo(
                        NavRoute.Chat(
                            reqId = dest.requestId,
                            title = fallbackName.ifBlank { "OfiYa" },
                            phone = fallbackPhone,
                            peerId = dest.craftsmanId
                        )
                    )
                } else {
                    navigateTo(NavRoute.Conversations)
                }
            }
            "conversations" -> navigateTo(NavRoute.Conversations)
            "requests" -> {
                selectTab(if (dest.tabIndex >= 0) dest.tabIndex else if (currentUser.value?.role == "craftsman") 3 else 2)
                navigateTo(NavRoute.Main)
            }
            "craftsman_detail" -> {
                if (dest.craftsmanId.isNotBlank()) {
                    navigateTo(NavRoute.CraftsmanDetail(dest.craftsmanId))
                } else {
                    selectTab(0)
                    navigateTo(NavRoute.Main)
                }
            }
            "search" -> openTradeSearch(dest.searchQuery)
            "subscription" -> navigateTo(NavRoute.CraftsmanSubscription)
            "support" -> {
                selectTab(4)
                navigateTo(NavRoute.Main)
            }
            "admin" -> {
                if (currentUser.value?.role == "admin") {
                    selectTab(3)
                    navigateTo(NavRoute.Main)
                } else {
                    navigateTo(NavRoute.Notifications)
                }
            }
            "update" -> {
                checkUpdatesManually()
                selectTab(4)
                navigateTo(NavRoute.Main)
            }
            else -> navigateTo(NavRoute.Notifications)
        }
    }

    fun loadCraftsmanReviews(craftsmanId: String) {
        viewModelScope.launch {
            repository.loadReviewsForCraftsman(craftsmanId)
        }
    }

    fun createRequest(request: ServiceRequest) {
        viewModelScope.launch(globalExceptionHandler) {
            val res = repository.createRequest(request)
            if (res.isFailure) {
                _actionErrorKey.value = "network"
            }
        }
    }

    /**
     * Uploads attached booking photos first (failing explicitly if any photo upload fails —
     * never silently dropping photos), then awaits server confirmation from `service_requests`.
     */
    suspend fun submitBookingWithPhotos(
        request: ServiceRequest,
        localPhotoUris: List<String>
    ): Result<String> {
        val uploadedUrls = mutableListOf<String>()
        val appCtx = getApplication<Application>()
        val reqId = request.id.ifBlank { UUID.randomUUID().toString() }
        for (rawUri in localPhotoUris) {
            val uri = runCatching { Uri.parse(rawUri) }.getOrNull() ?: continue
            val preparedRes = withContext(Dispatchers.IO) {
                ChatAttachmentHelper.preparePickedPhoto(appCtx, uri)
            }
            val prepared = preparedRes.getOrNull()
            if (prepared == null || prepared.bytes.isEmpty()) {
                return Result.failure(IllegalStateException("ERR_PHOTO_PREPARE_FAILED"))
            }
            val path = "$reqId/${UUID.randomUUID()}.jpg"
            val upRes = repository.uploadImageAttachment(
                bucket = SupabaseConfig.Buckets.BOOKING_PHOTOS,
                objectPath = path,
                bytes = prepared.bytes,
                mimeType = prepared.mimeType
            )
            if (upRes.isFailure) {
                return Result.failure(upRes.exceptionOrNull() ?: IllegalStateException("ERR_UPLOAD_FAILED"))
            }
            uploadedUrls.add(upRes.getOrThrow())
        }
        return repository.createRequest(request.copy(id = reqId, photoUris = uploadedUrls))
    }

    fun updateRequestStatus(requestId: String, newStatus: String) {
        viewModelScope.launch {
            val res = repository.updateRequestStatus(requestId, newStatus)
            if (res.isFailure) {
                val msg = res.exceptionOrNull()?.message
                _actionErrorKey.value = if (msg == "subscription_required") "subscription_required" else "network"
            }
        }
    }

    suspend fun completeRequestWithCode(requestId: String, enteredCode: String): Result<Unit> {
        // Prefer server-side hashed RPC (pgcrypto, expiry, max 5 attempts); graceful fallback pre-migration.
        val rpcPayload = org.json.JSONObject()
            .put("p_request_id", requestId)
            .put("p_code", enteredCode.trim())
            .toString()
        val rpcRes = supabaseClient.rpcResult("verify_completion_code", rpcPayload, requireAuth = true)
        if (rpcRes.isSuccess && !rpcRes.body.isNullOrBlank()) {
            val ok = runCatching { org.json.JSONObject(rpcRes.body).optBoolean("ok", false) }.getOrDefault(false)
            return if (ok) {
                refreshAll()
                Result.success(Unit)
            } else {
                Result.failure(IllegalArgumentException("code_mismatch"))
            }
        }
        val res = repository.completeRequestWithCode(requestId, enteredCode)
        if (res.isFailure) {
            val msg = res.exceptionOrNull()?.message
            if (msg == "subscription_required") {
                _actionErrorKey.value = "subscription_required"
            }
        }
        return res
    }

    fun addReview(review: Review) {
        viewModelScope.launch {
            val res = repository.addReview(review)
            if (res.isFailure) {
                _actionErrorKey.value = "save_failed"
            }
        }
    }

    fun sendMessage(
        requestId: String,
        receiverId: String,
        text: String,
        attachmentUrl: String = "",
        attachmentName: String = ""
    ) {
        val user = currentUser.value ?: return
        viewModelScope.launch {
            repository.sendMessage(
                ChatMessage(
                    requestId = requestId,
                    senderId = user.id,
                    receiverId = receiverId,
                    senderName = user.displayName,
                    text = text,
                    attachmentUrl = attachmentUrl,
                    attachmentName = attachmentName
                )
            )
        }
    }

    suspend fun uploadChatPhotoAndSend(
        requestId: String,
        receiverId: String,
        caption: String,
        photo: PreparedPhotoAttachment
    ): Result<Unit> {
        val user = currentUser.value ?: return Result.failure(IllegalStateException("not_authenticated"))
        val objectPath = "$requestId/${UUID.randomUUID()}.jpg"
        val uploadRes = repository.uploadImageAttachment(
            bucket = SupabaseConfig.Buckets.CHAT_PHOTOS,
            objectPath = objectPath,
            bytes = photo.bytes,
            mimeType = photo.mimeType
        )
        if (uploadRes.isFailure) {
            return Result.failure(uploadRes.exceptionOrNull() ?: IllegalStateException("upload_failed"))
        }
        val url = uploadRes.getOrThrow()
        return repository.sendMessage(
            ChatMessage(
                requestId = requestId,
                senderId = user.id,
                receiverId = receiverId,
                senderName = user.displayName,
                text = caption,
                attachmentUrl = url,
                attachmentName = photo.fileName
            )
        )
    }

    suspend fun uploadPortfolioPhoto(craftsmanId: String, photo: PreparedPhotoAttachment): Result<Unit> {
        val objectPath = "$craftsmanId/${UUID.randomUUID()}.jpg"
        val uploadRes = repository.uploadImageAttachment(
            bucket = SupabaseConfig.Buckets.PORTFOLIO,
            objectPath = objectPath,
            bytes = photo.bytes,
            mimeType = photo.mimeType
        )
        if (uploadRes.isFailure) {
            return Result.failure(uploadRes.exceptionOrNull() ?: IllegalStateException("upload_failed"))
        }
        val url = uploadRes.getOrThrow()
        val current = repository.getCraftsmanById(craftsmanId)
            ?: return Result.failure(IllegalStateException("craftsman_not_found"))
        val saveRes = repository.updateCraftsmanProfile(
            craftsmanId = craftsmanId,
            bio = current.bio,
            pricePerHour = current.pricePerHour,
            city = current.city,
            postalCode = current.postalCode,
            serviceRadiusKm = current.serviceRadiusKm,
            availability = current.availability,
            newPortfolioUrl = url
        )
        if (saveRes.isFailure) _actionErrorKey.value = "save_failed"
        return saveRes
    }

    fun removePortfolioImage(craftsmanId: String, imageUrl: String) {
        viewModelScope.launch {
            val res = repository.removeCraftsmanPortfolioImage(craftsmanId, imageUrl)
            if (res.isFailure) _actionErrorKey.value = "save_failed"
        }
    }

    fun loadOlderChatMessages(requestId: String) {
        viewModelScope.launch {
            repository.loadOlderMessages(requestId)
        }
    }

    fun retryFailedMessage(requestId: String, messageId: String) {
        viewModelScope.launch {
            repository.retryFailedMessage(requestId, messageId)
        }
    }

    fun markConversationRead(requestId: String) {
        val uid = currentUser.value?.id ?: return
        viewModelScope.launch {
            repository.markConversationMessagesRead(requestId, uid)
        }
    }

    fun toggleFavourite(craftsmanId: String) {
        val uid = currentUser.value?.id ?: return
        viewModelScope.launch {
            repository.toggleFavourite(craftsmanId, uid)
        }
    }

    fun markSingleNotificationRead(notificationId: String) {
        val uid = currentUser.value?.id ?: ""
        viewModelScope.launch {
            repository.markNotificationRead(uid, notificationId)
        }
    }

    fun markAllNotificationsRead() {
        val uid = currentUser.value?.id ?: ""
        viewModelScope.launch {
            repository.markAllNotificationsRead(uid)
        }
    }

    fun updateCraftsmanProfile(
        craftsmanId: String,
        bio: String,
        pricePerHour: Double,
        city: String,
        postalCode: String,
        serviceRadiusKm: Double,
        availability: String,
        newPortfolioUrl: String?
    ) {
        viewModelScope.launch {
            val res = repository.updateCraftsmanProfile(
                craftsmanId, bio, pricePerHour, city, postalCode, serviceRadiusKm, availability, newPortfolioUrl
            )
            if (res.isFailure) _actionErrorKey.value = "save_failed"
        }
    }

    suspend fun saveCraftsmanIban(craftsmanId: String, iban: String): Result<Unit> {
        val res = repository.updateCraftsmanIban(craftsmanId, iban)
        if (res.isFailure) _actionErrorKey.value = "save_failed"
        return res
    }

    fun cancelSubscription(craftsmanId: String) {
        viewModelScope.launch {
            val res = repository.cancelSubscription(craftsmanId)
            if (res.isFailure) _actionErrorKey.value = "save_failed"
        }
    }

    fun activatePaidSubscription(craftsmanId: String) {
        viewModelScope.launch {
            val res = repository.activatePaidSubscription(craftsmanId)
            if (res.isFailure) _actionErrorKey.value = "save_failed"
        }
    }

    fun verifyCraftsman(craftsmanId: String, verified: Boolean) {
        viewModelScope.launch {
            val res = repository.updateCraftsmanVerification(craftsmanId, verified)
            if (res.isFailure) _actionErrorKey.value = "save_failed"
        }
    }

    suspend fun submitSupportTicket(ticket: SupportTicket): Result<Unit> {
        val res = repository.createSupportTicket(ticket)
        if (res.isFailure && res.exceptionOrNull()?.message != "queued_offline") {
            _actionErrorKey.value = "save_failed"
        }
        return res
    }

    fun refreshSupportTickets() {
        val user = currentUser.value ?: return
        viewModelScope.launch {
            repository.refreshSupportTickets(user.id, user.role)
        }
    }

    fun retryPendingSupportTickets() {
        val uid = currentUser.value?.id.orEmpty()
        if (uid.isBlank()) return
        viewModelScope.launch {
            repository.retryPendingSupportTickets(uid)
        }
    }

    suspend fun replyToSupportTicket(ticketId: String, body: String): Result<Unit> {
        val user = currentUser.value ?: return Result.failure(IllegalStateException("not_authenticated"))
        val localizedFallback = when (currentLanguage.value) {
            AppLanguage.CA -> "Usuari"
            AppLanguage.EN -> "User"
            AppLanguage.FR -> "Utilisateur"
            AppLanguage.ES -> "Usuario"
        }
        val reply = SupportTicketReply(
            authorName = user.displayName.ifBlank { user.email.substringBefore("@").ifBlank { localizedFallback } },
            authorRole = if (user.role == "admin") "admin" else "user",
            body = body.trim()
        )
        val res = repository.replyToSupportTicket(ticketId, reply)
        if (res.isFailure) _actionErrorKey.value = "save_failed"
        return res
    }

    suspend fun uploadSupportPhoto(photo: PreparedPhotoAttachment): Result<String> {
        val uid = currentUser.value?.id.orEmpty()
        if (uid.isBlank()) return Result.failure(IllegalStateException("not_authenticated"))
        val objectPath = "$uid/support/${UUID.randomUUID()}.jpg"
        return repository.uploadImageAttachment(
            bucket = SupabaseConfig.Buckets.CHAT_PHOTOS,
            objectPath = objectPath,
            bytes = photo.bytes,
            mimeType = photo.mimeType
        )
    }

    suspend fun submitAccountDeletionRequest(details: String): Result<Unit> {
        val uid = currentUser.value?.id.orEmpty()
        if (uid.isBlank()) return Result.failure(IllegalStateException("not_authenticated"))
        return when (val res = v23Client.submitPrivacyRequest(
            userId = uid,
            requestType = "delete",
            details = details.ifBlank { "RGPD account deletion request" }
        )) {
            is V23Result.Ok -> Result.success(Unit)
            is V23Result.Err -> {
                _actionErrorKey.value = "save_failed"
                Result.failure(IllegalStateException(res.message))
            }
        }
    }

    suspend fun submitDispute(requestId: String, reason: String, details: String): Result<Unit> {
        val uid = currentUser.value?.id.orEmpty()
        if (uid.isBlank()) return Result.failure(IllegalStateException("not_authenticated"))
        return when (val res = v23Client.createDispute(
            requestId = requestId,
            userId = uid,
            reason = reason.trim(),
            details = details.trim()
        )) {
            is V23Result.Ok -> Result.success(Unit)
            is V23Result.Err -> {
                _actionErrorKey.value = "save_failed"
                Result.failure(IllegalStateException(res.message))
            }
        }
    }

    suspend fun fetchOpenDisputesCountForAdmin(): Int {
        return when (val res = v23Client.fetchDisputes()) {
            is V23Result.Ok -> res.data.count { !it.status.equals("resolved", ignoreCase = true) }
            is V23Result.Err -> 0
        }
    }

    suspend fun fetchAdminSubscriptionsForAdmin(): Result<List<AdminSubscriptionEntry>> {
        return when (val res = v23Client.fetchAdminSubscriptions()) {
            is V23Result.Ok -> Result.success(res.data)
            is V23Result.Err -> Result.failure(IllegalStateException("${res.statusCode}:${res.message}"))
        }
    }

    suspend fun updateAdminSubscriptionForAdmin(entry: AdminSubscriptionEntry, newStatus: String): Result<Unit> {
        val actorId = currentUser.value?.id.orEmpty()
        return when (val res = v23Client.updateSubscriptionAdminStatus(entry, newStatus, actorId)) {
            is V23Result.Ok -> {
                refreshAll()
                Result.success(Unit)
            }
            is V23Result.Err -> Result.failure(IllegalStateException("${res.statusCode}:${res.message}"))
        }
    }

    suspend fun fetchAdminAppVersionsForAdmin(): Result<List<AdminAppVersionEntry>> {
        return when (val res = v23Client.fetchAdminAppVersions()) {
            is V23Result.Ok -> Result.success(res.data)
            is V23Result.Err -> Result.failure(IllegalStateException("${res.statusCode}:${res.message}"))
        }
    }

    fun resolveSupportTicket(ticketId: String) {
        viewModelScope.launch {
            val res = repository.resolveSupportTicket(ticketId)
            if (res.isFailure) _actionErrorKey.value = "save_failed"
        }
    }

    fun resolveModerationReport(reportId: String) {
        viewModelScope.launch {
            val res = repository.resolveModerationReport(reportId)
            if (res.isFailure) _actionErrorKey.value = "save_failed"
        }
    }

    private fun startChatPolling(requestId: String) {
        chatPollingJob?.cancel()
        chatPollingJob = viewModelScope.launch {
            while (isActive) {
                repository.loadChatMessages(requestId)
                delay(4000L)
            }
        }
    }

    private fun stopChatPolling() {
        chatPollingJob?.cancel()
        chatPollingJob = null
    }

    private fun persistRoute(route: NavRoute) {
        when (route) {
            is NavRoute.Splash -> savedStateHandle[KEY_ROUTE_TYPE] = "splash"
            is NavRoute.LanguagePicker -> savedStateHandle[KEY_ROUTE_TYPE] = "language_picker"
            is NavRoute.Onboarding -> savedStateHandle[KEY_ROUTE_TYPE] = "onboarding"
            is NavRoute.Auth -> savedStateHandle[KEY_ROUTE_TYPE] = "auth"
            is NavRoute.Main -> savedStateHandle[KEY_ROUTE_TYPE] = "main"
            is NavRoute.CraftsmanDetail -> {
                savedStateHandle[KEY_ROUTE_TYPE] = "detail"
                savedStateHandle[KEY_ARG_ID] = route.craftsmanId
            }
            is NavRoute.NewBooking -> {
                savedStateHandle[KEY_ROUTE_TYPE] = "booking"
                savedStateHandle[KEY_ARG_ID] = route.craftsmanId
            }
            is NavRoute.Chat -> {
                savedStateHandle[KEY_ROUTE_TYPE] = "chat"
                savedStateHandle[KEY_ARG_ID] = route.reqId
                savedStateHandle[KEY_CHAT_TITLE] = route.title
                savedStateHandle[KEY_CHAT_PHONE] = route.phone
                savedStateHandle[KEY_CHAT_PEER] = route.peerId
            }
            is NavRoute.CraftsmanSubscription -> savedStateHandle[KEY_ROUTE_TYPE] = "subscription"
            is NavRoute.Notifications -> savedStateHandle[KEY_ROUTE_TYPE] = "notifications"
            is NavRoute.Favourites -> savedStateHandle[KEY_ROUTE_TYPE] = "favourites"
            is NavRoute.Conversations -> savedStateHandle[KEY_ROUTE_TYPE] = "conversations"
            is NavRoute.TradesDirectory -> savedStateHandle[KEY_ROUTE_TYPE] = "trades_directory"
            is NavRoute.CustomerV23Hub -> savedStateHandle[KEY_ROUTE_TYPE] = "customer_v23_hub"
            is NavRoute.ProV23Hub -> {
                savedStateHandle[KEY_ROUTE_TYPE] = "pro_v23_hub"
                savedStateHandle[KEY_PRO_HUB_TAB] = route.initialTab
            }
            is NavRoute.AdminV23Queues -> savedStateHandle[KEY_ROUTE_TYPE] = "admin_v23_queues"
        }
    }

    private fun restoreSavedRoute(): NavRoute {
        return when (savedStateHandle.get<String>(KEY_ROUTE_TYPE)) {
            "language_picker" -> NavRoute.LanguagePicker
            "onboarding" -> NavRoute.Onboarding
            "auth" -> NavRoute.Auth
            "main" -> NavRoute.Main
            "detail" -> {
                val cid = savedStateHandle.get<String>(KEY_ARG_ID).orEmpty()
                if (cid.isNotBlank()) NavRoute.CraftsmanDetail(cid) else NavRoute.Main
            }
            "booking" -> {
                val cid = savedStateHandle.get<String>(KEY_ARG_ID).orEmpty()
                if (cid.isNotBlank()) NavRoute.NewBooking(cid) else NavRoute.Main
            }
            "chat" -> {
                val reqId = savedStateHandle.get<String>(KEY_ARG_ID).orEmpty()
                if (reqId.isNotBlank()) {
                    NavRoute.Chat(
                        reqId = reqId,
                        title = savedStateHandle.get<String>(KEY_CHAT_TITLE).orEmpty(),
                        phone = savedStateHandle.get<String>(KEY_CHAT_PHONE).orEmpty(),
                        peerId = savedStateHandle.get<String>(KEY_CHAT_PEER).orEmpty()
                    )
                } else NavRoute.Main
            }
            "subscription" -> NavRoute.CraftsmanSubscription
            "notifications" -> NavRoute.Notifications
            "favourites" -> NavRoute.Favourites
            "conversations" -> NavRoute.Conversations
            "trades_directory" -> NavRoute.TradesDirectory
            "customer_v23_hub" -> NavRoute.CustomerV23Hub
            "pro_v23_hub" -> {
                val tab = savedStateHandle.get<String>(KEY_PRO_HUB_TAB)?.ifBlank { "diary" } ?: "diary"
                NavRoute.ProV23Hub(tab)
            }
            "admin_v23_queues" -> NavRoute.AdminV23Queues
            else -> if (tokenStore.loadCachedUser() != null) NavRoute.Main else NavRoute.Splash
        }
    }

    override fun onCleared() {
        stopChatPolling()
        realtimeClient.disconnect()
        super.onCleared()
    }

    companion object {
        private const val KEY_ROUTE_TYPE = "nav_route_type"
        private const val KEY_SELECTED_TAB = "nav_selected_tab"
        private const val KEY_ARG_ID = "nav_arg_id"
        private const val KEY_CHAT_TITLE = "nav_chat_title"
        private const val KEY_CHAT_PHONE = "nav_chat_phone"
        private const val KEY_CHAT_PEER = "nav_chat_peer"
        private const val KEY_PRO_HUB_TAB = "nav_pro_hub_tab"
    }
}
