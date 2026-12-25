package com.example.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Bundle
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialCustomException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import com.example.auth.GoogleAuthHelper.GoogleAuthNextStep
import com.example.auth.GoogleAuthHelper.GoogleCredentialFailureKind
import com.example.auth.GoogleAuthHelper.OAuthCallbackResult
import com.example.data.SpainData
import com.example.localization.AppLanguage
import com.example.localization.resolveAppLanguage
import com.example.model.UserAccount
import com.example.notifications.NotificationCenter
import com.example.supabase.SupabaseClient
import com.example.supabase.SupabaseConfig
import com.example.supabase.SupabaseHttpResult
import com.example.v5.ErrorReporter
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

enum class AuthErrorKey {
    NONE,
    INVALID_CREDENTIALS,
    INVALID_EMAIL,
    EMAIL_TAKEN,
    MISSING_FIELDS,
    WEAK_PASSWORD,
    GOOGLE_UNAVAILABLE,
    GOOGLE_NO_ACCOUNT,
    GOOGLE_CLIENT_ID_MISSING,
    GOOGLE_PROVIDER_DISABLED,
    GOOGLE_DEVELOPER_ERROR,
    GOOGLE_CANCELLED,
    GOOGLE_NONCE_MISMATCH,
    TIMEOUT,
    SUPABASE_NOT_CONFIGURED,
    CHECK_EMAIL_CONFIRMATION,
    NETWORK,
    UNKNOWN
}

sealed class GoogleSignInOutcome {
    data class Success(val user: UserAccount) : GoogleSignInOutcome()
    data object FallbackToBrowser : GoogleSignInOutcome()
    data object CancelledByCaller : GoogleSignInOutcome()
    data class Failed(val errorKey: AuthErrorKey) : GoogleSignInOutcome()
}

class SessionTokenStore(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("ofiya_prefs", Context.MODE_PRIVATE)

    @Volatile
    var accessToken: String? = prefs.getString(KEY_ACCESS_TOKEN, null)
        private set

    @Volatile
    var refreshToken: String? = prefs.getString(KEY_REFRESH_TOKEN, null)
        private set

    @Volatile
    var expiresAtEpochSec: Long = prefs.getLong(KEY_EXPIRES_AT, 0L)
        private set

    @Volatile
    var userId: String? = prefs.getString(KEY_USER_ID, null)
        private set

    var hasSeenOnboarding: Boolean
        get() = prefs.getBoolean(KEY_ONBOARDING, false)
        set(value) {
            prefs.edit().putBoolean(KEY_ONBOARDING, value).apply()
        }

    init {
        runLanguageMigrationV114()
    }

    private fun runLanguageMigrationV114() {
        val done = prefs.getBoolean(KEY_LANG_MIGRATION_V114_DONE, false)
        if (done) return
        val saved = prefs.getString(KEY_LANGUAGE, null)
        val migrated = GoogleAuthHelper.migrateLanguageV114(saved, migrationAlreadyDone = false)
        prefs.edit()
            .apply {
                if (migrated != null && migrated != saved) {
                    putString(KEY_LANGUAGE, migrated)
                }
            }
            .putBoolean(KEY_LANG_MIGRATION_V114_DONE, true)
            .apply()
    }

    fun getSavedLanguageCode(): String? = prefs.getString(KEY_LANGUAGE, null)

    fun hasSavedLanguage(): Boolean = !getSavedLanguageCode().isNullOrBlank()

    var reducedMotionEnabled: Boolean
        get() = prefs.getBoolean(KEY_REDUCED_MOTION, false)
        set(value) {
            prefs.edit().putBoolean(KEY_REDUCED_MOTION, value).apply()
        }

    var languageCode: String
        get() = resolveAppLanguage(getSavedLanguageCode()).code
        set(value) {
            prefs.edit().putString(KEY_LANGUAGE, value).putBoolean(KEY_LANG_MIGRATION_V114_DONE, true).apply()
        }

    fun saveSession(accessToken: String, refreshToken: String, expiresAtEpochSec: Long, userId: String) {
        this.accessToken = accessToken
        this.refreshToken = refreshToken
        this.expiresAtEpochSec = expiresAtEpochSec
        this.userId = userId
        prefs.edit()
            .putString(KEY_ACCESS_TOKEN, accessToken)
            .putString(KEY_REFRESH_TOKEN, refreshToken)
            .putLong(KEY_EXPIRES_AT, expiresAtEpochSec)
            .putString(KEY_USER_ID, userId)
            .apply()
    }

    fun saveCachedUser(user: UserAccount) {
        val json = JSONObject().apply {
            put("id", user.id)
            put("email", user.email)
            put("display_name", user.displayName)
            put("role", user.role)
            put("photo_url", user.photoUrl)
            put("phone_number", user.phoneNumber)
            put("city", user.city)
            put("postal_code", user.postalCode)
            put("fcm_token", user.fcmToken)
            put("notifications_enabled", user.notificationsEnabled)
            put("created_at_millis", user.createdAtMillis)
        }.toString()
        prefs.edit().putString(KEY_CACHED_USER, json).apply()
    }

    fun loadCachedUser(): UserAccount? {
        val raw = prefs.getString(KEY_CACHED_USER, null) ?: return null
        return try {
            val obj = JSONObject(raw)
            val uid = obj.optString("id").takeIf { it != "null" }.orEmpty()
            if (uid.isBlank()) return null
            fun JSONObject.optClean(key: String, default: String = ""): String {
                if (!has(key) || isNull(key)) return default
                val v = optString(key, default)
                return if (v == "null") default else v
            }
            UserAccount(
                id = uid,
                email = obj.optClean("email"),
                displayName = obj.optClean("display_name"),
                role = obj.optClean("role", "client"),
                photoUrl = obj.optClean("photo_url"),
                phoneNumber = obj.optClean("phone_number"),
                city = obj.optClean("city", "Madrid"),
                postalCode = obj.optClean("postal_code", "28001"),
                fcmToken = obj.optClean("fcm_token"),
                notificationsEnabled = obj.optBoolean("notifications_enabled", true),
                createdAtMillis = obj.optLong("created_at_millis", System.currentTimeMillis())
            )
        } catch (_: Exception) {
            null
        }
    }

    fun clearSession() {
        accessToken = null
        refreshToken = null
        expiresAtEpochSec = 0L
        userId = null
        prefs.edit()
            .remove(KEY_ACCESS_TOKEN)
            .remove(KEY_REFRESH_TOKEN)
            .remove(KEY_EXPIRES_AT)
            .remove(KEY_USER_ID)
            .remove(KEY_CACHED_USER)
            .apply()
    }

    fun hasCompletedRoleChoice(userId: String): Boolean {
        return prefs.getBoolean("role_choice_completed_$userId", false)
    }

    fun setRoleChoiceCompleted(userId: String, completed: Boolean) {
        prefs.edit().putBoolean("role_choice_completed_$userId", completed).apply()
    }

    data class PendingOAuth(
        val codeVerifier: String,
        val role: String
    )

    fun savePendingOAuth(codeVerifier: String, role: String) {
        // Persist synchronously so process death while browser Custom Tab is open never drops PKCE verifier.
        prefs.edit()
            .putString(KEY_PENDING_OAUTH_VERIFIER, codeVerifier)
            .remove(KEY_PENDING_OAUTH_STATE)
            .putString(KEY_PENDING_OAUTH_ROLE, if (role == "craftsman") "craftsman" else "client")
            .commit()
    }

    fun peekPendingOAuth(): PendingOAuth? {
        val verifier = prefs.getString(KEY_PENDING_OAUTH_VERIFIER, null).orEmpty()
        val role = prefs.getString(KEY_PENDING_OAUTH_ROLE, "client") ?: "client"
        if (verifier.isBlank()) return null
        return PendingOAuth(
            codeVerifier = verifier,
            role = if (role == "craftsman") "craftsman" else "client"
        )
    }

    fun clearPendingOAuth() {
        prefs.edit()
            .remove(KEY_PENDING_OAUTH_VERIFIER)
            .remove(KEY_PENDING_OAUTH_STATE)
            .remove(KEY_PENDING_OAUTH_ROLE)
            .commit()
    }

    fun shouldProcessOAuthUriOnce(rawUri: String?): Boolean {
        val lastHash = prefs.getString(KEY_LAST_OAUTH_URI_HASH, null)
        val (shouldProcess, newHash) = GoogleAuthHelper.checkAndHashOAuthUri(rawUri, lastHash)
        if (!shouldProcess) return false
        if (!newHash.isNullOrBlank()) {
            prefs.edit().putString(KEY_LAST_OAUTH_URI_HASH, newHash).commit()
        }
        return true
    }

    companion object {
        private const val KEY_ACCESS_TOKEN = "access_token"
        private const val KEY_REFRESH_TOKEN = "refresh_token"
        private const val KEY_EXPIRES_AT = "expires_at_epoch_sec"
        private const val KEY_USER_ID = "user_id"
        private const val KEY_ONBOARDING = "has_seen_onboarding"
        private const val KEY_LANGUAGE = "language_code"
        private const val KEY_LANG_MIGRATION_V114_DONE = "lang_migration_v114_done"
        private const val KEY_CACHED_USER = "cached_user_json"
        private const val KEY_PENDING_OAUTH_VERIFIER = "pending_oauth_code_verifier"
        private const val KEY_PENDING_OAUTH_STATE = "pending_oauth_state"
        private const val KEY_PENDING_OAUTH_ROLE = "pending_oauth_role"
        private const val KEY_LAST_OAUTH_URI_HASH = "last_oauth_uri_hash"
        private const val KEY_REDUCED_MOTION = "reduced_motion_enabled"
    }
}

class AuthManager(
    private val context: Context,
    private val tokenStore: SessionTokenStore,
    private val supabaseClient: SupabaseClient
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val refreshMutex = Mutex()
    private val credentialManager: CredentialManager by lazy { CredentialManager.create(context) }

    private val _currentUser = MutableStateFlow<UserAccount?>(tokenStore.loadCachedUser())
    val currentUser: StateFlow<UserAccount?> = _currentUser.asStateFlow()

    private val _currentLanguage = MutableStateFlow(
        resolveAppLanguage(tokenStore.getSavedLanguageCode())
    )
    val currentLanguage: StateFlow<AppLanguage> = _currentLanguage.asStateFlow()

    private val _hasSeenOnboarding = MutableStateFlow(tokenStore.hasSeenOnboarding)
    val hasSeenOnboarding: StateFlow<Boolean> = _hasSeenOnboarding.asStateFlow()

    private val _reducedMotionEnabled = MutableStateFlow(tokenStore.reducedMotionEnabled)
    val reducedMotionEnabled: StateFlow<Boolean> = _reducedMotionEnabled.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _authError = MutableStateFlow(AuthErrorKey.NONE)
    val authError: StateFlow<AuthErrorKey> = _authError.asStateFlow()

    private val _authErrorDetail = MutableStateFlow<String?>(null)
    val authErrorDetail: StateFlow<String?> = _authErrorDetail.asStateFlow()

    private val _authInfoNeedsEmailCheck = MutableStateFlow(false)
    val authInfoNeedsEmailCheck: StateFlow<Boolean> = _authInfoNeedsEmailCheck.asStateFlow()

    fun clearAuthFeedback() {
        _authError.value = AuthErrorKey.NONE
        _authErrorDetail.value = null
        _authInfoNeedsEmailCheck.value = false
    }

    fun setAuthErrorDetail(key: AuthErrorKey, detail: String?) {
        // Technical details are strictly for internal Logcat & scrubbed ErrorReporter — never exposed in UI.
        if (!detail.isNullOrBlank()) {
            val scrubbed = GoogleAuthHelper.scrubSensitiveTokens(detail).take(240)
            Log.w("AuthManager", "Auth error [$key]: $scrubbed")
            if (key != AuthErrorKey.GOOGLE_CANCELLED && key != AuthErrorKey.MISSING_FIELDS &&
                key != AuthErrorKey.INVALID_EMAIL && key != AuthErrorKey.WEAK_PASSWORD
            ) {
                ErrorReporter.reportAsync(
                    kind = "auth_error",
                    errorCode = "ERR_AUTH_${key.name}",
                    exceptionType = key.name,
                    message = scrubbed,
                    screen = "auth",
                    userId = _currentUser.value?.id,
                    role = _currentUser.value?.role
                )
            }
        }
        _authError.value = key
        _authErrorDetail.value = null
    }

    fun isGooglePlayServicesAvailable(): Boolean = runCatching {
        GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(context) == ConnectionResult.SUCCESS
    }.getOrDefault(false)

    fun completeOnboarding() {
        tokenStore.hasSeenOnboarding = true
        _hasSeenOnboarding.value = true
    }

    fun hasSavedLanguage(): Boolean = tokenStore.hasSavedLanguage()

    fun setLanguage(language: AppLanguage) {
        tokenStore.languageCode = language.code
        _currentLanguage.value = language
    }

    fun setReducedMotion(enabled: Boolean) {
        tokenStore.reducedMotionEnabled = enabled
        _reducedMotionEnabled.value = enabled
    }

    suspend fun restoreSession(): UserAccount? {
        val access = tokenStore.accessToken
        val refresh = tokenStore.refreshToken
        if (access.isNullOrBlank() && refresh.isNullOrBlank()) {
            _currentUser.value = null
            return null
        }

        val nowSec = System.currentTimeMillis() / 1000L
        if (access.isNullOrBlank() || nowSec >= tokenStore.expiresAtEpochSec - 30L) {
            val refreshed = refreshSessionIfNeeded()
            if (!refreshed && tokenStore.loadCachedUser() == null) {
                return null
            }
        }

        val uid = tokenStore.userId ?: return tokenStore.loadCachedUser()
        val fetched = fetchAuthoritativeProfile(uid)
        if (fetched != null) {
            tokenStore.saveCachedUser(fetched)
            _currentUser.value = fetched
            return fetched
        }
        return _currentUser.value
    }

    suspend fun refreshSessionIfNeeded(forceRefresh: Boolean = false): Boolean = refreshMutex.withLock {
        val access = tokenStore.accessToken
        val nowSec = System.currentTimeMillis() / 1000L
        if (!forceRefresh && !access.isNullOrBlank() && nowSec < tokenStore.expiresAtEpochSec - 20L) {
            return@withLock true
        }
        val refresh = tokenStore.refreshToken ?: return@withLock false
        val res = supabaseClient.authRefreshSession(refresh)
        if (res.isSuccess && !res.body.isNullOrBlank()) {
            val parsed = parseAuthSession(res.body)
            if (parsed != null) {
                tokenStore.saveSession(parsed.accessToken, parsed.refreshToken, parsed.expiresAtSec, parsed.userId)
                return@withLock true
            }
        }
        if (res.statusCode == 400 || res.statusCode == 401 || res.statusCode == 403) {
            tokenStore.clearSession()
            _currentUser.value = null
        }
        false
    }

    suspend fun signInWithEmail(email: String, password: String): Result<UserAccount> {
        clearAuthFeedback()
        if (email.isBlank() || password.isBlank()) {
            _authError.value = AuthErrorKey.MISSING_FIELDS
            return Result.failure(IllegalArgumentException("missing_fields"))
        }
        if (!isValidEmail(email)) {
            _authError.value = AuthErrorKey.INVALID_EMAIL
            return Result.failure(IllegalArgumentException("invalid_email"))
        }
        if (!SupabaseConfig.isConfigured) {
            _authError.value = AuthErrorKey.SUPABASE_NOT_CONFIGURED
            return Result.failure(IllegalStateException("supabase_not_configured"))
        }

        _isLoading.value = true
        return try {
            val res = withTimeoutOrNull(AUTH_TIMEOUT_MS) {
                supabaseClient.authSignInWithPassword(email, password)
            } ?: run {
                setAuthErrorDetail(AuthErrorKey.TIMEOUT, "Timeout [email_login]: >35s")
                return Result.failure(IllegalStateException("timeout"))
            }
            handleAuthHttpResponse(
                res = res,
                fallbackRole = "client",
                fallbackName = email.substringBefore("@"),
                fallbackEmail = email.trim(),
                fallbackPhone = "",
                fallbackCity = "Madrid",
                fallbackPostalCode = "28001",
                craft = "plumber",
                hourlyRate = 35.0
            )
        } catch (ce: CancellationException) {
            setAuthErrorDetail(AuthErrorKey.GOOGLE_CANCELLED, "Cancelled")
            throw ce
        } finally {
            _isLoading.value = false
        }
    }

    suspend fun signUpWithEmail(
        role: String,
        fullName: String,
        email: String,
        password: String,
        phone: String,
        city: String,
        postalCode: String,
        craft: String = "plumber",
        hourlyRate: Double = 35.0
    ): Result<UserAccount> {
        clearAuthFeedback()
        if (fullName.isBlank() || email.isBlank() || password.isBlank()) {
            _authError.value = AuthErrorKey.MISSING_FIELDS
            return Result.failure(IllegalArgumentException("missing_fields"))
        }
        if (!isValidEmail(email)) {
            _authError.value = AuthErrorKey.INVALID_EMAIL
            return Result.failure(IllegalArgumentException("invalid_email"))
        }
        if (password.length < 6) {
            _authError.value = AuthErrorKey.WEAK_PASSWORD
            return Result.failure(IllegalArgumentException("weak_password"))
        }
        if (!SupabaseConfig.isConfigured) {
            _authError.value = AuthErrorKey.SUPABASE_NOT_CONFIGURED
            return Result.failure(IllegalStateException("supabase_not_configured"))
        }

        // Users can only register as "client" or "craftsman" — never "admin".
        val safeRole = if (role == "craftsman") "craftsman" else "client"
        val cleanCity = city.ifBlank { "Madrid" }
        val cleanCp = postalCode.ifBlank { "28001" }

        _isLoading.value = true
        return try {
            val metadata = JSONObject().apply {
                put("display_name", fullName.trim())
                put("role", safeRole)
                put("city", cleanCity)
                put("postal_code", cleanCp)
                put("phone_number", phone.trim())
                if (safeRole == "craftsman") {
                    put("craft", craft)
                    val safeRate = hourlyRate.takeIf { it.isFinite() && it >= 0.0 } ?: 35.0
                    put("price_per_hour", safeRate)
                }
            }
            val res = supabaseClient.authSignUp(email, password, metadata)
            if (!res.isSuccess) {
                val mapped = mapSupabaseError(res)
                _authError.value = mapped
                return Result.failure(IllegalStateException(mapped.name))
            }

            val body = res.body.orEmpty()
            val session = parseAuthSession(body)
            if (session == null) {
                // Email confirmation enabled on Supabase project: inform user cleanly
                _authInfoNeedsEmailCheck.value = true
                return Result.failure(IllegalStateException("check_email_confirmation"))
            }

            handleParsedSession(
                session = session,
                fallbackRole = safeRole,
                fallbackName = fullName.trim(),
                fallbackEmail = email.trim(),
                fallbackPhone = phone.trim(),
                fallbackCity = cleanCity,
                fallbackPostalCode = cleanCp,
                craft = craft,
                hourlyRate = hourlyRate
            )
        } finally {
            _isLoading.value = false
        }
    }

    suspend fun signInWithGoogle(
        activity: Activity,
        role: String = "client",
        clearStateFirst: Boolean = false,
        allowBrowserFallback: Boolean = true
    ): GoogleSignInOutcome {
        clearAuthFeedback()
        if (!SupabaseConfig.isConfigured) {
            setAuthErrorDetail(AuthErrorKey.SUPABASE_NOT_CONFIGURED, "Supabase anon key missing")
            return GoogleSignInOutcome.Failed(AuthErrorKey.SUPABASE_NOT_CONFIGURED)
        }

        // Check Play Services first (e.g., Huawei / stripped ROMs): skip straight to browser OAuth.
        if (GoogleAuthHelper.decideInitialGoogleStep(isGooglePlayServicesAvailable()) ==
            GoogleAuthNextStep.LAUNCH_BROWSER_OAUTH
        ) {
            Log.i("AuthManager", "Google Play Services unavailable; routing directly to browser OAuth.")
            return if (allowBrowserFallback) {
                clearAuthFeedback()
                GoogleSignInOutcome.FallbackToBrowser
            } else {
                setAuthErrorDetail(AuthErrorKey.GOOGLE_UNAVAILABLE, "Play Services unavailable and fallback disabled")
                GoogleSignInOutcome.Failed(AuthErrorKey.GOOGLE_UNAVAILABLE)
            }
        }

        val serverClientId = SupabaseConfig.resolveGoogleWebClientId(context).trim()
        if (!GoogleAuthHelper.isValidGoogleWebClientId(serverClientId)) {
            Log.w("AuthManager", "Invalid GOOGLE_WEB_CLIENT_ID format; checking browser fallback.")
            return if (allowBrowserFallback) {
                clearAuthFeedback()
                GoogleSignInOutcome.FallbackToBrowser
            } else {
                setAuthErrorDetail(AuthErrorKey.GOOGLE_CLIENT_ID_MISSING, "Invalid GOOGLE_WEB_CLIENT_ID format")
                GoogleSignInOutcome.Failed(AuthErrorKey.GOOGLE_CLIENT_ID_MISSING)
            }
        }

        val safeRole = if (role == "craftsman") "craftsman" else "client"
        _isLoading.value = true
        return try {
            if (clearStateFirst) {
                runCatching {
                    credentialManager.clearCredentialState(ClearCredentialStateRequest())
                }.onFailure { err ->
                    Log.w("AuthManager", "clearCredentialState before retry failed: ${err.javaClass.simpleName}: ${err.message}")
                }
            }

            // Supabase has Skip nonce checks = OFF:
            // Credential Manager gets the SHA-256 hex digest; Supabase id_token grant gets the RAW nonce.
            val noncePair = GoogleAuthHelper.generateNoncePair()
            Log.i("AuthManager", "Starting Google Credential Manager sign-in (client=${serverClientId.take(18)}...)")

            val result = withTimeoutOrNull(AUTH_TIMEOUT_MS) {
                try {
                    val googleIdOption = GetGoogleIdOption.Builder()
                        .setFilterByAuthorizedAccounts(false)
                        .setAutoSelectEnabled(false)
                        .setServerClientId(serverClientId)
                        .setNonce(noncePair.hashedNonce)
                        .build()
                    val req = GetCredentialRequest.Builder()
                        .addCredentialOption(googleIdOption)
                        .build()
                    credentialManager.getCredential(activity, req)
                } catch (primaryErr: Exception) {
                    if (primaryErr is CancellationException) throw primaryErr
                    val shouldFallbackToSignInOption =
                        primaryErr is NoCredentialException ||
                            primaryErr is GetCredentialUnsupportedException ||
                            primaryErr is GetCredentialCustomException
                    if (!shouldFallbackToSignInOption) throw primaryErr
                    Log.w(
                        "AuthManager",
                        "Primary GetGoogleIdOption failed (${primaryErr.javaClass.simpleName}: ${primaryErr.message}); retrying with GetSignInWithGoogleOption"
                    )
                    val signInButtonOption = GetSignInWithGoogleOption.Builder(serverClientId)
                        .setNonce(noncePair.hashedNonce)
                        .build()
                    val fallbackReq = GetCredentialRequest.Builder()
                        .addCredentialOption(signInButtonOption)
                        .build()
                    credentialManager.getCredential(activity, fallbackReq)
                }
            } ?: run {
                Log.w("AuthManager", "Timeout [credential_manager]: >35s")
                return if (GoogleAuthHelper.decideAfterCredentialResult(
                        succeeded = false,
                        failureKind = GoogleCredentialFailureKind.OTHER_ERROR,
                        alreadyUsedBrowserFallback = !allowBrowserFallback
                    ) == GoogleAuthNextStep.LAUNCH_BROWSER_OAUTH
                ) {
                    clearAuthFeedback()
                    GoogleSignInOutcome.FallbackToBrowser
                } else {
                    setAuthErrorDetail(AuthErrorKey.TIMEOUT, "Timeout [credential_manager]: >35s")
                    GoogleSignInOutcome.Failed(AuthErrorKey.TIMEOUT)
                }
            }

            val idToken = try {
                GoogleIdTokenCredential.createFrom(result.credential.data).idToken
            } catch (parseErr: Exception) {
                Log.w("AuthManager", "GoogleIdTokenCredential.createFrom fallback: ${parseErr.javaClass.simpleName}: ${parseErr.message}")
                result.credential.data.getString("com.google.android.libraries.identity.googleid.BUNDLE_KEY_ID_TOKEN")
                    ?: result.credential.data.getString("id_token")
                    ?: ""
            }

            if (idToken.isBlank() || !GoogleAuthHelper.isValidJwtShape(idToken)) {
                Log.w("AuthManager", "Google returned empty or malformed JWT id_token (type=${result.credential.type})")
                return if (GoogleAuthHelper.decideAfterCredentialResult(
                        succeeded = false,
                        failureKind = GoogleCredentialFailureKind.OTHER_ERROR,
                        alreadyUsedBrowserFallback = !allowBrowserFallback
                    ) == GoogleAuthNextStep.LAUNCH_BROWSER_OAUTH
                ) {
                    clearAuthFeedback()
                    GoogleSignInOutcome.FallbackToBrowser
                } else {
                    setAuthErrorDetail(AuthErrorKey.GOOGLE_UNAVAILABLE, "Google returned invalid JWT id_token")
                    GoogleSignInOutcome.Failed(AuthErrorKey.GOOGLE_UNAVAILABLE)
                }
            }

            val res = withTimeoutOrNull(AUTH_TIMEOUT_MS) {
                supabaseClient.authSignInWithGoogleIdToken(idToken, rawNonce = noncePair.rawNonce)
            } ?: run {
                setAuthErrorDetail(AuthErrorKey.TIMEOUT, "Timeout [supabase_google_exchange]: >35s")
                return GoogleSignInOutcome.Failed(AuthErrorKey.TIMEOUT)
            }
            val authResult = handleAuthHttpResponse(
                res = res,
                fallbackRole = safeRole,
                fallbackName = "Usuario OfiYa",
                fallbackEmail = "",
                fallbackPhone = "",
                fallbackCity = "Madrid",
                fallbackPostalCode = "28001",
                craft = "plumber",
                hourlyRate = 35.0
            )
            val user = authResult.getOrNull()
            if (authResult.isSuccess && user != null) {
                GoogleSignInOutcome.Success(user)
            } else {
                val mappedKey = _authError.value
                val shouldBrowserRetry = allowBrowserFallback &&
                    (mappedKey == AuthErrorKey.GOOGLE_NONCE_MISMATCH ||
                        mappedKey == AuthErrorKey.GOOGLE_DEVELOPER_ERROR)
                if (shouldBrowserRetry) {
                    Log.i("AuthManager", "ID token exchange hit $mappedKey; falling back to browser PKCE OAuth.")
                    clearAuthFeedback()
                    GoogleSignInOutcome.FallbackToBrowser
                } else {
                    GoogleSignInOutcome.Failed(mappedKey)
                }
            }
        } catch (ce: CancellationException) {
            Log.i("AuthManager", "Google sign-in coroutine cancelled by caller")
            throw ce
        } catch (e: GetCredentialCancellationException) {
            handleCredentialManagerFailure(
                exception = e,
                exceptionType = e.type,
                fallbackErrorKey = AuthErrorKey.GOOGLE_CANCELLED,
                allowBrowserFallback = allowBrowserFallback
            )
        } catch (e: NoCredentialException) {
            handleCredentialManagerFailure(
                exception = e,
                exceptionType = e.type,
                fallbackErrorKey = AuthErrorKey.GOOGLE_NO_ACCOUNT,
                allowBrowserFallback = allowBrowserFallback
            )
        } catch (e: GoogleIdTokenParsingException) {
            handleCredentialManagerFailure(
                exception = e,
                exceptionType = "parse_error",
                fallbackErrorKey = AuthErrorKey.GOOGLE_UNAVAILABLE,
                allowBrowserFallback = allowBrowserFallback
            )
        } catch (e: GetCredentialException) {
            val rawMsg = e.message.orEmpty()
            val key = if (GoogleAuthHelper.isDeveloperConsoleMisconfig(rawMsg) ||
                GoogleAuthHelper.isDeveloperConsoleMisconfig(e.type)
            ) {
                AuthErrorKey.GOOGLE_DEVELOPER_ERROR
            } else {
                AuthErrorKey.GOOGLE_UNAVAILABLE
            }
            handleCredentialManagerFailure(
                exception = e,
                exceptionType = e.type,
                fallbackErrorKey = key,
                allowBrowserFallback = allowBrowserFallback
            )
        } catch (e: Exception) {
            val rawMsg = e.message.orEmpty()
            val key = if (GoogleAuthHelper.isDeveloperConsoleMisconfig(rawMsg)) {
                AuthErrorKey.GOOGLE_DEVELOPER_ERROR
            } else {
                AuthErrorKey.GOOGLE_UNAVAILABLE
            }
            handleCredentialManagerFailure(
                exception = e,
                exceptionType = null,
                fallbackErrorKey = key,
                allowBrowserFallback = allowBrowserFallback
            )
        } finally {
            _isLoading.value = false
        }
    }

    private fun handleCredentialManagerFailure(
        exception: Exception,
        exceptionType: String?,
        fallbackErrorKey: AuthErrorKey,
        allowBrowserFallback: Boolean
    ): GoogleSignInOutcome {
        val detail = GoogleAuthHelper.formatDetailedAuthError(
            exceptionType = exception.javaClass.simpleName,
            errorCode = exceptionType,
            detail = exception.message
        )
        val kind = GoogleAuthHelper.classifyCredentialException(
            exceptionClassName = exception.javaClass.simpleName,
            exceptionType = exceptionType,
            message = exception.message
        )
        val next = GoogleAuthHelper.decideAfterCredentialResult(
            succeeded = false,
            failureKind = kind,
            alreadyUsedBrowserFallback = !allowBrowserFallback
        )
        return if (next == GoogleAuthNextStep.LAUNCH_BROWSER_OAUTH) {
            Log.i("AuthManager", "Credential Manager $kind ($detail); auto-falling back to browser OAuth.")
            clearAuthFeedback()
            GoogleSignInOutcome.FallbackToBrowser
        } else {
            setAuthErrorDetail(fallbackErrorKey, detail)
            GoogleSignInOutcome.Failed(fallbackErrorKey)
        }
    }

    /**
     * Builds a Custom Tabs / browser Intent targeting Supabase GoTrue Google OAuth
     * with PKCE (S256), redirecting back to `ofiya://auth`.
     * Custom `state` is intentionally omitted because Supabase does not echo it back.
     */
    fun buildGoogleBrowserOAuthIntent(role: String = "client"): Intent? {
        if (!SupabaseConfig.isConfigured) {
            setAuthErrorDetail(AuthErrorKey.SUPABASE_NOT_CONFIGURED, "Supabase anon key missing")
            return null
        }
        val safeRole = if (role == "craftsman") "craftsman" else "client"
        val pkce = GoogleAuthHelper.generatePkcePair()
        tokenStore.savePendingOAuth(
            codeVerifier = pkce.codeVerifier,
            role = safeRole
        )
        val authUrl = GoogleAuthHelper.buildSupabaseGoogleAuthorizeUrl(
            supabaseUrl = SupabaseConfig.SUPABASE_URL,
            redirectTo = GoogleAuthHelper.OAUTH_REDIRECT_URI,
            codeChallenge = pkce.codeChallenge
        )
        Log.i("AuthManager", "Launching browser Google OAuth fallback (redirect=${GoogleAuthHelper.OAUTH_REDIRECT_URI})")
        return Intent(Intent.ACTION_VIEW, Uri.parse(authUrl)).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
            putExtras(Bundle().apply {
                putBinder("android.support.customtabs.extra.SESSION", null)
                putInt("android.support.customtabs.extra.TOOLBAR_COLOR", AndroidColor.parseColor("#18181B"))
                putInt("android.support.customtabs.extra.TITLE_VISIBILITY", 1)
            })
        }
    }

    /**
     * Processes an incoming `ofiya://auth` redirect URI from browser OAuth (PKCE `?code=...` only).
     * Dedupes repeated URI deliveries and preserves the pending PKCE verifier until validation completes.
     * Returns null when the URI is ignored or already handled.
     */
    suspend fun handleOAuthRedirectUri(rawUri: String?): Result<UserAccount>? {
        val parsed = GoogleAuthHelper.parseOAuthCallbackUri(rawUri)
        if (parsed is OAuthCallbackResult.Ignored) return null
        if (!tokenStore.shouldProcessOAuthUriOnce(rawUri)) {
            Log.i("AuthManager", "Skipping duplicate OAuth redirect delivery.")
            return null
        }

        clearAuthFeedback()
        val pending = tokenStore.peekPendingOAuth()
        val role = pending?.role ?: "client"

        return when (parsed) {
            is OAuthCallbackResult.Ignored -> null
            is OAuthCallbackResult.Error -> {
                tokenStore.clearPendingOAuth()
                val desc = parsed.errorDescription ?: parsed.error
                val detail = GoogleAuthHelper.formatDetailedAuthError(
                    exceptionType = "OAuth",
                    errorCode = parsed.errorCode ?: parsed.error,
                    detail = desc
                )
                Log.w("AuthManager", "OAuth callback returned error: $detail")
                val lower = desc.lowercase(Locale.ROOT)
                val key = when {
                    parsed.error.equals("access_denied", ignoreCase = true) -> AuthErrorKey.GOOGLE_CANCELLED
                    lower.contains("provider is not enabled") || lower.contains("unsupported provider") ->
                        AuthErrorKey.GOOGLE_PROVIDER_DISABLED
                    lower.contains("nonce") -> AuthErrorKey.GOOGLE_NONCE_MISMATCH
                    GoogleAuthHelper.isDeveloperConsoleMisconfig(lower) -> AuthErrorKey.GOOGLE_DEVELOPER_ERROR
                    else -> AuthErrorKey.GOOGLE_UNAVAILABLE
                }
                setAuthErrorDetail(key, detail)
                Result.failure(IllegalStateException(key.name))
            }

            is OAuthCallbackResult.AuthorizationCode -> {
                val verifier = pending?.codeVerifier.orEmpty()
                if (verifier.isBlank()) {
                    setAuthErrorDetail(
                        AuthErrorKey.GOOGLE_UNAVAILABLE,
                        "OAuth [missing_pkce_verifier]: Please retry browser sign-in"
                    )
                    return Result.failure(IllegalStateException("missing_pkce_verifier"))
                }
                _isLoading.value = true
                try {
                    val res = withTimeoutOrNull(AUTH_TIMEOUT_MS) {
                        supabaseClient.authExchangeCodeForSession(parsed.code, verifier)
                    } ?: run {
                        setAuthErrorDetail(AuthErrorKey.TIMEOUT, "Timeout [oauth_code_exchange]: >35s")
                        return Result.failure(IllegalStateException("timeout"))
                    }
                    tokenStore.clearPendingOAuth()
                    handleAuthHttpResponse(
                        res = res,
                        fallbackRole = role,
                        fallbackName = "Usuario OfiYa",
                        fallbackEmail = "",
                        fallbackPhone = "",
                        fallbackCity = "Madrid",
                        fallbackPostalCode = "28001",
                        craft = "plumber",
                        hourlyRate = 35.0
                    )
                } finally {
                    _isLoading.value = false
                }
            }

            is OAuthCallbackResult.ImplicitSession -> {
                tokenStore.clearPendingOAuth()
                setAuthErrorDetail(AuthErrorKey.GOOGLE_UNAVAILABLE, "OAuth [implicit_flow_rejected]: PKCE required")
                Result.failure(IllegalStateException("implicit_flow_rejected"))
            }
        }
    }

    private suspend fun handleAuthHttpResponse(
        res: SupabaseHttpResult,
        fallbackRole: String,
        fallbackName: String,
        fallbackEmail: String,
        fallbackPhone: String,
        fallbackCity: String,
        fallbackPostalCode: String,
        craft: String,
        hourlyRate: Double
    ): Result<UserAccount> {
        if (!res.isSuccess || res.body.isNullOrBlank()) {
            val mapped = mapSupabaseError(res)
            val detail = GoogleAuthHelper.formatDetailedAuthError(
                exceptionType = "Supabase",
                errorCode = "HTTP ${res.statusCode}${if (!res.errorCode.isNullOrBlank()) "/${res.errorCode}" else ""}",
                detail = res.errorMessage
            )
            Log.w("AuthManager", "Auth HTTP failure mapped=$mapped detail=$detail")
            setAuthErrorDetail(mapped, detail)
            return Result.failure(IllegalStateException(mapped.name))
        }
        val session = parseAuthSession(res.body)
        if (session == null) {
            setAuthErrorDetail(AuthErrorKey.UNKNOWN, "Supabase [invalid_auth_payload]: Empty session or user id")
            return Result.failure(IllegalStateException("invalid_auth_payload"))
        }
        return handleParsedSession(
            session = session,
            fallbackRole = fallbackRole,
            fallbackName = session.displayName.ifBlank { fallbackName },
            fallbackEmail = session.email.ifBlank { fallbackEmail },
            fallbackPhone = session.phone.ifBlank { fallbackPhone },
            fallbackCity = session.city.ifBlank { fallbackCity },
            fallbackPostalCode = session.postalCode.ifBlank { fallbackPostalCode },
            craft = session.craft.ifBlank { craft },
            hourlyRate = session.hourlyRate ?: hourlyRate
        )
    }

    private suspend fun handleParsedSession(
        session: ParsedAuthSession,
        fallbackRole: String,
        fallbackName: String,
        fallbackEmail: String,
        fallbackPhone: String,
        fallbackCity: String,
        fallbackPostalCode: String,
        craft: String,
        hourlyRate: Double
    ): Result<UserAccount> {
        tokenStore.saveSession(
            accessToken = session.accessToken,
            refreshToken = session.refreshToken,
            expiresAtEpochSec = session.expiresAtSec,
            userId = session.userId
        )

        // 1. Always try reading authoritative profile from Supabase `profiles` table first
        var profile = fetchAuthoritativeProfile(session.userId)

        // 2. If user has no row in `profiles` yet (fresh signup / first Google login), create non-admin profile
        if (profile == null) {
            val allowedNewRole = if (fallbackRole == "craftsman" || session.metadataRole == "craftsman") {
                "craftsman"
            } else {
                "client"
            }
            val token = NotificationCenter.fcmToken.value
            val profilePayload = JSONObject().apply {
                put("id", session.userId)
                put("email", fallbackEmail)
                put("full_name", fallbackName)
                put("role", allowedNewRole)
                put("city", fallbackCity)
                put("preferred_language", tokenStore.languageCode)
                put("notifications_opt_out", false)
                if (session.photoUrl.isNotBlank()) put("avatar_url", session.photoUrl)
            }.toString()
            supabaseClient.postResult(
                table = SupabaseConfig.Tables.PROFILES,
                jsonPayload = profilePayload,
                upsert = true,
                onConflict = "id",
                requireAuth = true
            )

            if (allowedNewRole == "craftsman") {
                ensureCraftsmanAndTrialRows(
                    uid = session.userId,
                    name = fallbackName,
                    craft = craft,
                    hourlyRate = hourlyRate,
                    city = fallbackCity,
                    postalCode = fallbackPostalCode,
                    phone = fallbackPhone
                )
            }

            // Re-fetch from server so authoritative server role is used
            profile = fetchAuthoritativeProfile(session.userId) ?: UserAccount(
                id = session.userId,
                email = fallbackEmail,
                displayName = fallbackName,
                role = allowedNewRole,
                photoUrl = session.photoUrl,
                city = fallbackCity,
                postalCode = fallbackPostalCode,
                phoneNumber = fallbackPhone,
                fcmToken = token
            )
        } else {
            // Sync Google photo/full_name if missing on existing profile
            if ((profile.photoUrl.isBlank() && session.photoUrl.isNotBlank()) ||
                (profile.displayName.isBlank() && fallbackName.isNotBlank())
            ) {
                val syncPayload = JSONObject().apply {
                    if (profile.photoUrl.isBlank() && session.photoUrl.isNotBlank()) {
                        put("avatar_url", session.photoUrl)
                    }
                    if (profile.displayName.isBlank() && fallbackName.isNotBlank()) {
                        put("full_name", fallbackName)
                    }
                }.toString()
                supabaseClient.patchResult(
                    table = SupabaseConfig.Tables.PROFILES,
                    filterQuery = "id=eq.${session.userId}",
                    jsonPayload = syncPayload,
                    requireAuth = true
                )
                profile = profile.copy(
                    photoUrl = profile.photoUrl.ifBlank { session.photoUrl },
                    displayName = profile.displayName.ifBlank { fallbackName }
                )
            }

            if (profile.role == "craftsman") {
                // Ensure craftsman row exists if profile role is craftsman
                ensureCraftsmanRowIfMissing(
                    uid = session.userId,
                    name = profile.displayName,
                    craft = craft,
                    hourlyRate = hourlyRate,
                    city = profile.city,
                    postalCode = profile.postalCode,
                    phone = profile.phoneNumber
                )
            }
        }

        tokenStore.saveCachedUser(profile)
        _currentUser.value = profile
        return Result.success(profile)
    }

    private suspend fun fetchAuthoritativeProfile(uid: String): UserAccount? {
        val res = supabaseClient.getResult(
            table = SupabaseConfig.Tables.PROFILES,
            queryParams = "id=eq.$uid&select=*",
            requireAuth = true
        )
        if (!res.isSuccess || res.body.isNullOrBlank()) return null
        return try {
            val arr = JSONArray(res.body)
            val obj = arr.optJSONObject(0) ?: return null
            val roleFromDb = obj.optCleanString("role", "client")
            val safeRole = when (roleFromDb) {
                "admin", "craftsman", "client" -> roleFromDb
                else -> "client"
            }
            val emailVal = obj.optCleanString("email")
            val fullName = obj.optCleanString("full_name")
                .ifBlank { obj.optCleanString("display_name") }
                .ifBlank { emailVal.substringBefore("@") }
            val avatar = obj.optCleanString("avatar_url")
                .ifBlank { obj.optCleanString("photo_url") }
            val notifEnabled = if (obj.has("notifications_opt_out") && !obj.isNull("notifications_opt_out")) {
                !obj.optBoolean("notifications_opt_out", false)
            } else {
                obj.optBoolean("notifications_enabled", true)
            }
            var phone = obj.optCleanString("phone_number")
            if (safeRole == "craftsman" && phone.isBlank()) {
                val proRes = supabaseClient.getResult(
                    table = SupabaseConfig.Tables.PROFESSIONALS,
                    queryParams = "id=eq.$uid&select=business_phone",
                    requireAuth = true
                )
                if (proRes.isSuccess && !proRes.body.isNullOrBlank()) {
                    val proObj = runCatching { JSONArray(proRes.body).optJSONObject(0) }.getOrNull()
                    phone = proObj?.optCleanString("business_phone").orEmpty()
                }
            }
            UserAccount(
                id = obj.optCleanString("id", uid),
                email = emailVal,
                displayName = fullName,
                role = safeRole,
                photoUrl = avatar,
                phoneNumber = phone,
                city = obj.optCleanString("city", "Madrid").ifBlank { "Madrid" },
                postalCode = obj.optCleanString("postal_code", "28001").ifBlank { "28001" },
                fcmToken = obj.optCleanString("fcm_token"),
                notificationsEnabled = notifEnabled,
                createdAtMillis = IsoDateUtil.parseIsoToMillis(obj.optCleanString("created_at"))
            )
        } catch (_: Exception) {
            null
        }
    }

    private suspend fun ensureCraftsmanRowIfMissing(
        uid: String,
        name: String,
        craft: String,
        hourlyRate: Double,
        city: String,
        postalCode: String,
        phone: String
    ) {
        val existing = supabaseClient.getResult(
            table = SupabaseConfig.Tables.PROFESSIONALS,
            queryParams = "id=eq.$uid&select=id",
            requireAuth = true
        )
        if (existing.isSuccess && !existing.body.isNullOrBlank()) {
            val arr = JSONArray(existing.body)
            if (arr.length() > 0) return
        }
        ensureCraftsmanAndTrialRows(uid, name, craft, hourlyRate, city, postalCode, phone)
    }

    private suspend fun ensureCraftsmanAndTrialRows(
        uid: String,
        name: String,
        craft: String,
        hourlyRate: Double,
        city: String,
        postalCode: String,
        phone: String
    ) {
        val cityInfo = SpainData.findCityOrMadrid(city)
        val nowMillis = System.currentTimeMillis()
        val trialEndMillis = nowMillis + 14L * 24L * 60L * 60L * 1000L
        val nowIso = IsoDateUtil.millisToIso(nowMillis)
        val endIso = IsoDateUtil.millisToIso(trialEndMillis)

        val normalizedPhone = SpainData.normalizeSpanishPhoneInput(phone)
        val proPayload = JSONObject().apply {
            put("id", uid)
            put("bio_es", "$name — ${cityInfo.name}")
            put("city", cityInfo.name)
            put("approx_area_label", cityInfo.name)
            put("approx_lat", cityInfo.latitude)
            put("approx_lng", cityInfo.longitude)
            put("hourly_rate_eur", hourlyRate)
            put("business_phone", normalizedPhone)
            put("is_available", true)
            put("availability", "available")
            put("service_radius_km", 35)
            put("iban", "") // Always empty by default (no real money)
        }.toString()
        val proRes = supabaseClient.postResult(
            table = SupabaseConfig.Tables.PROFESSIONALS,
            jsonPayload = proPayload,
            upsert = true,
            onConflict = "id",
            requireAuth = true
        )
        if (!proRes.isSuccess) {
            ErrorReporter.reportAsync(
                kind = "schema_write",
                errorCode = "ERR_PRO_UPSERT_${proRes.statusCode}",
                exceptionType = "SupabaseHttp",
                message = proRes.errorMessage ?: "Failed to upsert professionals row",
                screen = "auth",
                userId = uid,
                role = "craftsman"
            )
        }

        // Create one-time 14-day trial subscription record
        val existingSub = supabaseClient.getResult(
            table = SupabaseConfig.Tables.SUBSCRIPTIONS,
            queryParams = "craftsman_id=eq.$uid&select=craftsman_id",
            requireAuth = true
        )
        val hasSubRow = existingSub.isSuccess && !existingSub.body.isNullOrBlank() && JSONArray(existingSub.body).length() > 0
        if (!hasSubRow) {
            val subPayload = JSONObject().apply {
                put("craftsman_id", uid)
                put("status", "trial")
                put("plan_price_eur", 3.0)
                put("trial_days", 14)
                put("trial_used", true)
                put("trial_started_at", nowIso)
                put("trial_ends_at", endIso)
                put("has_active_subscription", true)
            }.toString()
            supabaseClient.postResult(
                table = SupabaseConfig.Tables.SUBSCRIPTIONS,
                jsonPayload = subPayload,
                upsert = true,
                onConflict = "craftsman_id",
                requireAuth = true
            )
        }
    }

    fun updateFcmToken(token: String) {
        val user = _currentUser.value ?: return
        val updated = user.copy(fcmToken = token)
        _currentUser.value = updated
        tokenStore.saveCachedUser(updated)
    }

    fun toggleNotifications(enabled: Boolean) {
        val user = _currentUser.value ?: return
        val updated = user.copy(notificationsEnabled = enabled)
        _currentUser.value = updated
        tokenStore.saveCachedUser(updated)
        scope.launch {
            val payload = JSONObject().apply { put("notifications_opt_out", !enabled) }.toString()
            supabaseClient.patchResult(SupabaseConfig.Tables.PROFILES, "id=eq.${user.id}", payload, requireAuth = true)
        }
    }

    suspend fun updateUserRole(newRole: String): Result<Unit> {
        val user = _currentUser.value ?: return Result.failure(IllegalStateException("No signed in user"))
        val safeRole = if (newRole == "craftsman") "craftsman" else "client"
        if (user.role == "admin") {
            return Result.failure(IllegalStateException("role_locked_admin"))
        }
        val previousUser = user

        return try {
            val payload = JSONObject().apply { put("role", safeRole) }.toString()
            val res = supabaseClient.patchResult(
                table = SupabaseConfig.Tables.PROFILES,
                filterQuery = "id=eq.${user.id}",
                jsonPayload = payload,
                requireAuth = true
            )
            if (!res.isSuccess) {
                // Keep authoritative previous role untouched on server failure
                _currentUser.value = previousUser
                tokenStore.saveCachedUser(previousUser)
                return Result.failure(IllegalStateException(res.errorMessage ?: "role_update_failed"))
            }

            // Verify persisted server role before committing locally
            val authoritative = fetchAuthoritativeProfile(user.id)
            if (authoritative != null && authoritative.role != safeRole) {
                _currentUser.value = authoritative
                tokenStore.saveCachedUser(authoritative)
                return Result.failure(IllegalStateException("role_update_rejected"))
            }

            val updated = authoritative ?: user.copy(role = safeRole)
            _currentUser.value = updated
            tokenStore.saveCachedUser(updated)
            tokenStore.setRoleChoiceCompleted(user.id, true)

            if (safeRole == "craftsman") {
                ensureCraftsmanAndTrialRows(
                    uid = user.id,
                    name = updated.displayName.ifBlank { "Profesional OfiYa" },
                    craft = "plumber",
                    hourlyRate = 35.0,
                    city = updated.city,
                    postalCode = updated.postalCode,
                    phone = updated.phoneNumber
                )
            }
            Result.success(Unit)
        } catch (e: Exception) {
            _currentUser.value = previousUser
            tokenStore.saveCachedUser(previousUser)
            Result.failure(e)
        }
    }

    fun updateUserProfile(displayName: String, city: String, postalCode: String, phone: String) {
        val user = _currentUser.value ?: return
        val normalizedPhone = if (phone.isBlank()) "" else SpainData.normalizeSpanishPhoneInput(phone)
        val updated = user.copy(
            displayName = displayName.trim().ifBlank { user.displayName },
            city = city.trim().ifBlank { user.city },
            postalCode = postalCode.trim().ifBlank { user.postalCode },
            phoneNumber = normalizedPhone
        )
        _currentUser.value = updated
        tokenStore.saveCachedUser(updated)
        scope.launch {
            val profilePayload = JSONObject().apply {
                put("full_name", updated.displayName)
                put("city", updated.city)
            }.toString()
            val profRes = supabaseClient.patchResult(
                SupabaseConfig.Tables.PROFILES,
                "id=eq.${user.id}",
                profilePayload,
                requireAuth = true
            )
            if (!profRes.isSuccess) {
                ErrorReporter.reportAsync(
                    kind = "profile_update",
                    errorCode = "ERR_PROFILE_PATCH_${profRes.statusCode}",
                    message = profRes.errorMessage ?: "Profile patch failed",
                    screen = "settings",
                    userId = user.id,
                    role = user.role
                )
            }
            if (user.role == "craftsman") {
                val proPayload = JSONObject().apply {
                    put("business_phone", updated.phoneNumber)
                    put("city", updated.city)
                }.toString()
                val proRes = supabaseClient.patchResult(
                    SupabaseConfig.Tables.PROFESSIONALS,
                    "id=eq.${user.id}",
                    proPayload,
                    requireAuth = true
                )
                if (!proRes.isSuccess) {
                    ErrorReporter.reportAsync(
                        kind = "profile_update",
                        errorCode = "ERR_PRO_PHONE_PATCH_${proRes.statusCode}",
                        message = proRes.errorMessage ?: "Professional phone patch failed",
                        screen = "settings",
                        userId = user.id,
                        role = user.role
                    )
                }
            }
        }
    }

    fun signOut() {
        val token = tokenStore.accessToken ?: ""
        tokenStore.clearSession()
        _currentUser.value = null
        _isLoading.value = false
        clearAuthFeedback()
        scope.launch {
            runCatching {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            }
            if (token.isNotBlank()) {
                supabaseClient.authSignOut(token)
            }
        }
    }

    fun signOutAllSessions() {
        val token = tokenStore.accessToken ?: ""
        tokenStore.clearSession()
        _currentUser.value = null
        _isLoading.value = false
        clearAuthFeedback()
        scope.launch {
            runCatching {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            }
            if (token.isNotBlank()) {
                supabaseClient.authSignOutGlobal(token)
            }
        }
    }

    fun resetLoadingState() {
        _isLoading.value = false
    }

    companion object {
        const val AUTH_TIMEOUT_MS = 35_000L
        private val EMAIL_REGEX = Regex("^[A-Za-z0-9._%+\\-]+@[A-Za-z0-9.\\-]+\\.[A-Za-z]{2,}$")

        fun isValidEmail(email: String): Boolean = EMAIL_REGEX.matches(email.trim())

        internal fun JSONObject.optCleanString(key: String, fallback: String = ""): String {
            if (!has(key) || isNull(key)) return fallback
            val value = optString(key, fallback)
            return if (value == "null") fallback else value
        }
    }

    private data class ParsedAuthSession(
        val accessToken: String,
        val refreshToken: String,
        val expiresAtSec: Long,
        val userId: String,
        val email: String,
        val displayName: String,
        val photoUrl: String,
        val metadataRole: String,
        val phone: String,
        val city: String,
        val postalCode: String,
        val craft: String,
        val hourlyRate: Double?
    )

    private fun parseAuthSession(rawJson: String): ParsedAuthSession? {
        return try {
            val root = JSONObject(rawJson)
            val sessionObj = root.optJSONObject("session") ?: root
            val accessToken = sessionObj.optCleanString("access_token")
            val refreshToken = sessionObj.optCleanString("refresh_token")
            val userObj = sessionObj.optJSONObject("user") ?: root.optJSONObject("user")
            val userId = userObj?.optCleanString("id").orEmpty()
            if (accessToken.isBlank() || userId.isBlank()) return null

            val expiresIn = sessionObj.optLong("expires_in", 3600L)
            val expiresAt = sessionObj.optLong("expires_at", (System.currentTimeMillis() / 1000L) + expiresIn)
            val meta = userObj?.optJSONObject("user_metadata")
            ParsedAuthSession(
                accessToken = accessToken,
                refreshToken = refreshToken,
                expiresAtSec = expiresAt,
                userId = userId,
                email = userObj?.optCleanString("email").orEmpty(),
                displayName = meta?.optCleanString("display_name")
                    ?.ifBlank { meta.optCleanString("full_name") }
                    ?.ifBlank { meta.optCleanString("name") }
                    .orEmpty(),
                photoUrl = meta?.optCleanString("avatar_url")
                    ?.ifBlank { meta.optCleanString("picture") }
                    .orEmpty(),
                metadataRole = meta?.optCleanString("role").orEmpty(),
                phone = meta?.optCleanString("phone_number").orEmpty(),
                city = meta?.optCleanString("city").orEmpty(),
                postalCode = meta?.optCleanString("postal_code").orEmpty(),
                craft = meta?.optCleanString("craft").orEmpty(),
                hourlyRate = if (meta != null && meta.has("price_per_hour") && !meta.isNull("price_per_hour")) {
                    meta.optDouble("price_per_hour", 35.0).takeIf { it.isFinite() && it >= 0.0 }
                } else null
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun mapSupabaseError(res: SupabaseHttpResult): AuthErrorKey {
        if (res.errorCode == "not_configured") return AuthErrorKey.SUPABASE_NOT_CONFIGURED
        if (res.errorCode == "network" || res.statusCode <= 0) return AuthErrorKey.NETWORK
        val msg = (res.errorMessage ?: "").lowercase(Locale.ROOT)
        val code = (res.errorCode ?: "").lowercase(Locale.ROOT)
        return when {
            msg.contains("nonce") -> AuthErrorKey.GOOGLE_NONCE_MISMATCH
            msg.contains("provider is not enabled") || msg.contains("unsupported provider") ->
                AuthErrorKey.GOOGLE_PROVIDER_DISABLED
            GoogleAuthHelper.isDeveloperConsoleMisconfig(msg) ->
                AuthErrorKey.GOOGLE_DEVELOPER_ERROR
            code.contains("invalid_credentials") || msg.contains("invalid login") ->
                AuthErrorKey.INVALID_CREDENTIALS
            code.contains("email_not_confirmed") || msg.contains("email not confirmed") ->
                AuthErrorKey.CHECK_EMAIL_CONFIRMATION
            code.contains("user_already_exists") || msg.contains("already registered") ->
                AuthErrorKey.EMAIL_TAKEN
            code.contains("weak_password") || (msg.contains("password") && msg.contains("6")) ->
                AuthErrorKey.WEAK_PASSWORD
            else -> AuthErrorKey.UNKNOWN
        }
    }
}

object IsoDateUtil {
    private val utcTz = TimeZone.getTimeZone("UTC")

    fun millisToIso(millis: Long): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US)
        sdf.timeZone = utcTz
        return sdf.format(Date(millis))
    }

    fun parseIsoToMillis(iso: String?): Long {
        if (iso.isNullOrBlank()) return 0L
        val normalized = iso.trim().substringBefore(".").substringBefore("+").substringBefore("Z")
        val patterns = listOf("yyyy-MM-dd'T'HH:mm:ss", "yyyy-MM-dd HH:mm:ss")
        for (pattern in patterns) {
            try {
                val sdf = SimpleDateFormat(pattern, Locale.US)
                sdf.timeZone = utcTz
                val parsed = sdf.parse(normalized)
                if (parsed != null) return parsed.time
            } catch (_: Exception) {
            }
        }
        return 0L
    }
}

fun Context?.findActivity(): Activity? {
    var ctx = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}
