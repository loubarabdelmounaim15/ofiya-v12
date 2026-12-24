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
        "737874273671-vpdeg9b6jv5ehb0tujhq3u1g9n5a1l0t.apps.googleusercontent.com"
    const val OAUTH_REDIRECT_SCHEME = "ofiya"
    const val OAUTH_REDIRECT_HOST = "auth"
    const val OAUTH_REDIRECT_URI = "ofiya://auth"

    private val secureRandom = SecureRandom()
    private val JWT_REGEX = Regex("eyJ[A-Za-z0-9_-]{10,}\\.[A-Za-z0-9_-]{10,}\\.[A-Za-z0-9_-]{6,}")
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

    fun isValidGoogleWebClientId(clientId: String?): Boolean {
        val clean = clientId?.trim().orEmpty()
        return clean.isNotBlank() &&
            !clean.startsWith("YOUR_", ignoreCase = true) &&
            CLIENT_ID_REGEX.matches(clean)
    }

    fun buildSupabaseGoogleAuthorizeUrl(
        supabaseUrl: String,
        redirectTo: String = OAUTH_REDIRECT_URI,
        codeChallenge: String? = null,
        state: String? = null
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
        if (!state.isNullOrBlank()) {
            params += "state=${urlEncode(state)}"
        }
        return "$base/auth/v1/authorize?${params.joinToString("&")}"
    }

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
        // Parse query first, then fragment (Supabase implicit flow uses fragment).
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

        val accessToken = mergedParams["access_token"]?.trim().orEmpty()
        if (accessToken.isNotBlank()) {
            val refreshToken = mergedParams["refresh_token"]?.trim().orEmpty()
            val expiresIn = mergedParams["expires_in"]?.toLongOrNull()?.coerceAtLeast(60L) ?: 3600L
            val tokenType = mergedParams["token_type"]?.trim().orEmpty().ifBlank { "bearer" }
            return OAuthCallbackResult.ImplicitSession(
                accessToken = accessToken,
                refreshToken = refreshToken,
                expiresIn = expiresIn,
                tokenType = tokenType,
                state = mergedParams["state"]?.trim()?.ifBlank { null }
            )
        }

        val code = mergedParams["code"]?.trim().orEmpty()
        if (code.isNotBlank()) {
            return OAuthCallbackResult.AuthorizationCode(
                code = code,
                state = mergedParams["state"]?.trim()?.ifBlank { null }
            )
        }

        return OAuthCallbackResult.Ignored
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
