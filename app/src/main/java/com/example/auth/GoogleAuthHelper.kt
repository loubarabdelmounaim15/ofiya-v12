package com.example.auth

import java.net.URLDecoder
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import java.util.Locale

/**
 * Pure-JVM helpers for Google Sign-In via Credential Manager (nonce hashing),
 * Supabase GoTrue browser OAuth fallback (PKCE + deep link `ofiya://auth`),
 * and safe technical error formatting without leaking tokens.
 */
object GoogleAuthHelper {

    const val EXPECTED_GOOGLE_WEB_CLIENT_ID =
        "737874273671-vpdeg9b64js2hhnik56bb2qpb0d8ilnt.apps.googleusercontent.com"
    const val OAUTH_REDIRECT_SCHEME = "ofiya"
    const val OAUTH_REDIRECT_HOST = "auth"
    const val OAUTH_REDIRECT_URI = "ofiya://auth"

    private val secureRandom = SecureRandom()
    private val JWT_REGEX = Regex("eyJ[A-Za-z0-9_-]{10,}\\.[A-Za-z0-9_-]{10,}\\.[A-Za-z0-9_-]{6,}")
    private val BASE64_URL_PART_REGEX = Regex("^[A-Za-z0-9_-]+={0,2}$")
    private val SECRET_PARAM_REGEX = Regex("(?i)(access_token|refresh_token|id_token|client_secret|apikey)=([^&\\s]+)")
    private val CLIENT_ID_REGEX = Regex("^\\d+-[a-z0-9_-]+\\.apps\\.googleusercontent\\.com$")

    data class GoogleNoncePair(
        val rawNonce: String,
        val hashedNonce: String
    )

    data class PkcePair(
        val codeVerifier: String,
        val codeChallenge: String
    )

    sealed class OAuthCallbackResult {
        data class ImplicitSession(
            val accessToken: String,
            val refreshToken: String,
            val expiresIn: Long,
            val tokenType: String,
            val state: String?
        ) : OAuthCallbackResult()

        data class AuthorizationCode(
            val code: String,
            val state: String?
        ) : OAuthCallbackResult()

        data class Error(
            val error: String,
            val errorCode: String?,
            val errorDescription: String?
        ) : OAuthCallbackResult()

        data object Ignored : OAuthCallbackResult()
    }

    fun generateRawToken(numBytes: Int = 32): String {
        val bytes = ByteArray(numBytes.coerceIn(16, 64))
        secureRandom.nextBytes(bytes)
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    }

    /**
     * Generates a fresh raw nonce + lowercase SHA-256 hex digest.
     * Pass [GoogleNoncePair.hashedNonce] to Credential Manager (`setNonce`),
     * and pass [GoogleNoncePair.rawNonce] to Supabase `POST /auth/v1/token?grant_type=id_token`.
     */
    fun generateNoncePair(): GoogleNoncePair {
        val raw = generateRawToken(32)
        return GoogleNoncePair(rawNonce = raw, hashedNonce = sha256Hex(raw))
    }

    fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun generatePkcePair(): PkcePair {
        val verifier = generateRawToken(32)
        return PkcePair(
            codeVerifier = verifier,
            codeChallenge = computePkceChallenge(verifier)
        )
    }

    fun computePkceChallenge(codeVerifier: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(codeVerifier.toByteArray(Charsets.US_ASCII))
        return Base64.getUrlEncoder().withoutPadding().encodeToString(digest)
    }

    /**
     * Validates that a token has plausible JWT shape (exactly 3 dot-separated non-empty
     * base64url parts whose header and payload decode to JSON objects) before sending to Supabase.
     */
    fun isValidJwtShape(token: String?): Boolean {
        if (token.isNullOrBlank()) return false
        val trimmed = token.trim()
        val parts = trimmed.split(".")
        if (parts.size != 3) return false
        if (parts.any { it.isBlank() || !BASE64_URL_PART_REGEX.matches(it) }) return false
        val header = decodeBase64UrlUtf8(parts[0]) ?: return false
        val payload = decodeBase64UrlUtf8(parts[1]) ?: return false
        val cleanHeader = header.trim()
        val cleanPayload = payload.trim()
        return cleanHeader.startsWith("{") && cleanHeader.endsWith("}") &&
            cleanPayload.startsWith("{") && cleanPayload.endsWith("}")
    }

    private fun decodeBase64UrlUtf8(part: String): String? = runCatching {
        val normalized = part.replace('-', '+').replace('_', '/')
        val padLen = (4 - (normalized.length % 4)) % 4
        val padded = normalized + "=".repeat(padLen)
        val bytes = Base64.getDecoder().decode(padded)
        String(bytes, Charsets.UTF_8)
    }.getOrNull()

    fun isValidGoogleWebClientId(clientId: String?): Boolean {
        val clean = clientId?.trim().orEmpty()
        return clean.isNotBlank() &&
            !clean.startsWith("YOUR_", ignoreCase = true) &&
            CLIENT_ID_REGEX.matches(clean)
    }

    /**
     * Builds the Supabase GoTrue Google PKCE authorize URL.
     * Note: Supabase does NOT echo custom `state` parameters back to `redirect_to`,
     * so we intentionally omit `state` and rely on PKCE S256 (`code_challenge` + `code_verifier`).
     */
    fun buildSupabaseGoogleAuthorizeUrl(
        supabaseUrl: String,
        redirectTo: String = OAUTH_REDIRECT_URI,
        codeChallenge: String? = null
    ): String {
        val base = supabaseUrl.trimEnd('/')
        val params = mutableListOf(
            "provider=google",
            "redirect_to=${urlEncode(redirectTo)}",
            "prompt=select_account"
        )
        if (!codeChallenge.isNullOrBlank()) {
            params += "code_challenge=${urlEncode(codeChallenge)}"
            params += "code_challenge_method=S256"
        }
        return "$base/auth/v1/authorize?${params.joinToString("&")}"
    }

    /**
     * Parses `ofiya://auth` callbacks using PKCE authorization code flow ONLY.
     * Implicit fragment `#access_token` payloads are explicitly rejected for security.
     */
    fun parseOAuthCallbackUri(rawUri: String?): OAuthCallbackResult {
        if (rawUri.isNullOrBlank()) return OAuthCallbackResult.Ignored
        val trimmed = rawUri.trim()
        val schemeSep = trimmed.indexOf("://")
        if (schemeSep <= 0) return OAuthCallbackResult.Ignored

        val scheme = trimmed.substring(0, schemeSep).lowercase(Locale.ROOT)
        if (scheme != OAUTH_REDIRECT_SCHEME) return OAuthCallbackResult.Ignored

        val afterScheme = trimmed.substring(schemeSep + 3)
        val authority = afterScheme
            .substringBefore("/")
            .substringBefore("?")
            .substringBefore("#")
            .lowercase(Locale.ROOT)
        if (authority != OAUTH_REDIRECT_HOST) return OAuthCallbackResult.Ignored

        val beforeFragment = afterScheme.substringBefore("#")
        val fragmentPart = if (afterScheme.contains("#")) afterScheme.substringAfter("#") else ""
        val queryPart = if (beforeFragment.contains("?")) beforeFragment.substringAfter("?") else ""

        val mergedParams = linkedMapOf<String, String>()
        parseQueryParams(queryPart).forEach { (k, v) -> mergedParams[k] = v }
        parseQueryParams(fragmentPart).forEach { (k, v) -> mergedParams[k] = v }

        val err = mergedParams["error"]?.trim().orEmpty()
        val errCode = mergedParams["error_code"]?.trim()?.ifBlank { null }
        val errDesc = mergedParams["error_description"]?.trim()?.ifBlank { null }
        if (err.isNotBlank() || errDesc != null) {
            return OAuthCallbackResult.Error(
                error = err.ifBlank { "oauth_error" },
                errorCode = errCode,
                errorDescription = errDesc?.let { scrubSensitiveTokens(it) }
            )
        }

        val code = mergedParams["code"]?.trim().orEmpty()
        if (code.isNotBlank()) {
            return OAuthCallbackResult.AuthorizationCode(
                code = code,
                state = null
            )
        }

        val accessToken = mergedParams["access_token"]?.trim().orEmpty()
        if (accessToken.isNotBlank()) {
            // Security hardening (v1.14.0): implicit #access_token flow is no longer accepted.
            return OAuthCallbackResult.Error(
                error = "implicit_flow_rejected",
                errorCode = "implicit_flow_rejected",
                errorDescription = "Implicit token redirect rejected; PKCE authorization code required."
            )
        }

        return OAuthCallbackResult.Ignored
    }

    /**
     * One-time v1.14.0 language migration: if the user had saved "en" prior to this upgrade
     * (from older versions whose UI defaulted to English), reset once to Spanish ("es").
     * Manual choices made after migration are preserved.
     */
    fun migrateLanguageV114(savedCode: String?, migrationAlreadyDone: Boolean): String? {
        if (migrationAlreadyDone) return savedCode
        return if (savedCode.equals("en", ignoreCase = true)) "es" else savedCode
    }

    /**
     * Returns whether an OAuth redirect URI should be processed (deduping identical re-deliveries)
     * along with the SHA-256 hash to persist without storing raw authorization codes.
     */
    fun checkAndHashOAuthUri(rawUri: String?, lastHandledHash: String?): Pair<Boolean, String?> {
        if (rawUri.isNullOrBlank()) return false to lastHandledHash
        val hash = sha256Hex(rawUri.trim())
        if (!lastHandledHash.isNullOrBlank() && lastHandledHash.equals(hash, ignoreCase = true)) {
            return false to lastHandledHash
        }
        return true to hash
    }

    fun isDeveloperConsoleMisconfig(message: String?): Boolean {
        val m = message?.lowercase(Locale.ROOT).orEmpty()
        return m.contains("developer console") ||
            m.contains("developer_error") ||
            m.contains("10:") ||
            m.contains("28444") ||
            m.contains("sha-1") ||
            m.contains("sha1") ||
            m.contains("not set up correctly") ||
            m.contains("reauth") ||
            m.contains("provider configuration")
    }

    fun formatDetailedAuthError(
        exceptionType: String? = null,
        errorCode: String? = null,
        detail: String? = null
    ): String {
        val cleanType = exceptionType?.trim().orEmpty()
        val cleanCode = errorCode?.trim().orEmpty()
        val cleanDetail = detail?.let { scrubSensitiveTokens(it).replace("\n", " ").trim().take(240) }.orEmpty()
        return buildString {
            if (cleanType.isNotBlank()) append(cleanType)
            if (cleanCode.isNotBlank()) {
                if (isNotEmpty()) append(" ")
                append("[").append(cleanCode).append("]")
            }
            if (cleanDetail.isNotBlank()) {
                if (isNotEmpty()) append(": ")
                append(cleanDetail)
            }
        }
    }

    fun scrubSensitiveTokens(raw: String): String {
        return raw
            .replace(JWT_REGEX, "[redacted_jwt]")
            .replace(SECRET_PARAM_REGEX) { match -> "${match.groupValues[1]}=[redacted]" }
    }

    fun isValidStateMatch(expectedState: String?, receivedState: String?): Boolean {
        if (expectedState.isNullOrBlank()) return true
        if (receivedState.isNullOrBlank()) return false
        return MessageDigest.isEqual(
            expectedState.toByteArray(Charsets.UTF_8),
            receivedState.toByteArray(Charsets.UTF_8)
        )
    }

    enum class GoogleCredentialFailureKind {
        CANCELLATION,
        NO_CREDENTIAL,
        PLAY_SERVICES_UNAVAILABLE,
        DEVELOPER_MISCONFIG,
        OTHER_ERROR
    }

    enum class GoogleAuthNextStep {
        DONE,
        USE_CREDENTIAL_MANAGER,
        LAUNCH_BROWSER_OAUTH,
        SHOW_ERROR
    }

    fun decideInitialGoogleStep(isPlayServicesAvailable: Boolean): GoogleAuthNextStep {
        return if (isPlayServicesAvailable) {
            GoogleAuthNextStep.USE_CREDENTIAL_MANAGER
        } else {
            GoogleAuthNextStep.LAUNCH_BROWSER_OAUTH
        }
    }

    fun decideAfterCredentialResult(
        succeeded: Boolean,
        failureKind: GoogleCredentialFailureKind?,
        alreadyUsedBrowserFallback: Boolean
    ): GoogleAuthNextStep {
        if (succeeded) return GoogleAuthNextStep.DONE
        if (alreadyUsedBrowserFallback) return GoogleAuthNextStep.SHOW_ERROR
        return if (failureKind != null) {
            GoogleAuthNextStep.LAUNCH_BROWSER_OAUTH
        } else {
            GoogleAuthNextStep.SHOW_ERROR
        }
    }

    fun decideAfterBrowserOAuthResult(succeeded: Boolean): GoogleAuthNextStep {
        return if (succeeded) GoogleAuthNextStep.DONE else GoogleAuthNextStep.SHOW_ERROR
    }

    fun classifyCredentialException(
        exceptionClassName: String?,
        exceptionType: String?,
        message: String?
    ): GoogleCredentialFailureKind {
        val combined = listOfNotNull(exceptionClassName, exceptionType, message)
            .joinToString(" ")
            .lowercase(Locale.ROOT)
        return when {
            combined.contains("cancellationexception") ||
                combined.contains("type_user_canceled") ||
                combined.contains("user_canceled") ||
                combined.contains("cancelled") ||
                combined.contains("canceled") -> GoogleCredentialFailureKind.CANCELLATION
            combined.contains("nocredentialexception") ||
                combined.contains("type_no_credential") ||
                combined.contains("no credential") -> GoogleCredentialFailureKind.NO_CREDENTIAL
            combined.contains("play services") ||
                combined.contains("service_missing") ||
                combined.contains("service_version_update_required") ||
                combined.contains("service_disabled") ||
                combined.contains("service_invalid") ||
                combined.contains("gms") -> GoogleCredentialFailureKind.PLAY_SERVICES_UNAVAILABLE
            isDeveloperConsoleMisconfig(combined) -> GoogleCredentialFailureKind.DEVELOPER_MISCONFIG
            else -> GoogleCredentialFailureKind.OTHER_ERROR
        }
    }

    private val TECHNICAL_JARGON_TOKENS = listOf(
        "exception",
        "type_user_canceled",
        "android.credentials",
        "bad_config",
        "sha-1",
        "sha1",
        "oauth",
        "nonce",
        "supabase",
        "stacktrace",
        "technical detail",
        "detalle técnico",
        "http 4",
        "http 5"
    )

    fun containsTechnicalJargon(userMessage: String): Boolean {
        val lower = userMessage.lowercase(Locale.ROOT)
        return TECHNICAL_JARGON_TOKENS.any { lower.contains(it) }
    }

    private fun parseQueryParams(raw: String): Map<String, String> {
        if (raw.isBlank()) return emptyMap()
        val out = linkedMapOf<String, String>()
        raw.split("&").forEach { pair ->
            if (pair.isBlank()) return@forEach
            val eqIdx = pair.indexOf('=')
            if (eqIdx <= 0) return@forEach
            val key = urlDecode(pair.substring(0, eqIdx)).trim().lowercase(Locale.ROOT)
            val value = urlDecode(pair.substring(eqIdx + 1))
            if (key.isNotBlank()) out[key] = value
        }
        return out
    }

    private fun urlEncode(value: String): String =
        URLEncoder.encode(value, Charsets.UTF_8.name())

    private fun urlDecode(value: String): String =
        runCatching { URLDecoder.decode(value, Charsets.UTF_8.name()) }.getOrDefault(value)
}
