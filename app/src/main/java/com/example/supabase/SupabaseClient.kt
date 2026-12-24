package com.example.supabase

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

data class SupabaseHttpResult(
    val statusCode: Int,
    val body: String? = null,
    val errorCode: String? = null,
    val errorMessage: String? = null
) {
    val isSuccess: Boolean get() = statusCode in 200..299
}

class SupabaseClient(
    private val accessTokenProvider: () -> String? = { null },
    private val onUnauthorizedRefresh: (suspend (force: Boolean) -> Boolean)? = null,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()
) {
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    private fun userJwtToken(): String? {
        return accessTokenProvider()?.trim()?.takeIf { it.isNotBlank() }
    }

    internal fun buildPostgrestHeaders(
        anonKey: String,
        jwtToken: String?,
        requireAuth: Boolean
    ): Map<String, String> {
        val headers = linkedMapOf("apikey" to anonKey)
        val cleanJwt = jwtToken?.trim()?.takeIf { it.isNotBlank() }
        if (cleanJwt != null) {
            headers["Authorization"] = "Bearer $cleanJwt"
        } else if (!requireAuth && anonKey.count { it == '.' } == 2) {
            // Legacy JWT anon key format supports Bearer anon JWT; sb_publishable_* keys use apikey only.
            headers["Authorization"] = "Bearer $anonKey"
        }
        return headers
    }

    private fun parseError(code: Int, rawBody: String?, fallbackMessage: String): SupabaseHttpResult {
        var errMsg = fallbackMessage
        var errCode: String? = null
        if (!rawBody.isNullOrBlank()) {
            try {
                val obj = JSONObject(rawBody)
                fun JSONObject.optClean(key: String): String {
                    if (!has(key) || isNull(key)) return ""
                    val v = optString(key, "")
                    return if (v == "null") "" else v
                }
                errMsg = obj.optClean("error_description")
                    .ifBlank { obj.optClean("msg") }
                    .ifBlank { obj.optClean("message") }
                    .ifBlank { obj.optClean("error") }
                    .ifBlank { fallbackMessage }
                errCode = obj.optClean("error_code").ifBlank { obj.optClean("code") }.ifBlank { null }
            } catch (_: Exception) {
                errMsg = rawBody
            }
        }
        return SupabaseHttpResult(
            statusCode = code,
            body = rawBody,
            errorCode = errCode,
            errorMessage = errMsg
        )
    }

    // --- Supabase GoTrue Authentication Endpoints ---

    suspend fun authSignUp(email: String, password: String, metadata: JSONObject): SupabaseHttpResult =
        withContext(Dispatchers.IO) {
            if (!SupabaseConfig.isConfigured) {
                return@withContext SupabaseHttpResult(0, errorCode = "not_configured", errorMessage = "Supabase key not configured")
            }
            try {
                val payload = JSONObject().apply {
                    put("email", email.trim())
                    put("password", password)
                    put("data", metadata)
                }.toString()
                val request = Request.Builder()
                    .url("${SupabaseConfig.SUPABASE_URL}/auth/v1/signup")
                    .header("apikey", SupabaseConfig.SUPABASE_ANON_KEY)
                    .header("Content-Type", "application/json")
                    .post(payload.toRequestBody(jsonMedia))
                    .build()

                client.newCall(request).execute().use { response ->
                    val body = response.body?.string()
                    if (response.isSuccessful) {
                        SupabaseHttpResult(response.code, body = body)
                    } else {
                        parseError(response.code, body, response.message)
                    }
                }
            } catch (e: Exception) {
                Log.e("SupabaseClient", "authSignUp failed: ${e.message}", e)
                SupabaseHttpResult(-1, errorCode = "network", errorMessage = e.message ?: "Network error")
            }
        }

    suspend fun authSignInWithPassword(email: String, password: String): SupabaseHttpResult =
        withContext(Dispatchers.IO) {
            if (!SupabaseConfig.isConfigured) {
                return@withContext SupabaseHttpResult(0, errorCode = "not_configured", errorMessage = "Supabase key not configured")
            }
            try {
                val payload = JSONObject().apply {
                    put("email", email.trim())
                    put("password", password)
                }.toString()
                val request = Request.Builder()
                    .url("${SupabaseConfig.SUPABASE_URL}/auth/v1/token?grant_type=password")
                    .header("apikey", SupabaseConfig.SUPABASE_ANON_KEY)
                    .header("Content-Type", "application/json")
                    .post(payload.toRequestBody(jsonMedia))
                    .build()

                client.newCall(request).execute().use { response ->
                    val body = response.body?.string()
                    if (response.isSuccessful) {
                        SupabaseHttpResult(response.code, body = body)
                    } else {
                        parseError(response.code, body, response.message)
                    }
                }
            } catch (e: Exception) {
                Log.e("SupabaseClient", "authSignInWithPassword failed: ${e.message}", e)
                SupabaseHttpResult(-1, errorCode = "network", errorMessage = e.message ?: "Network error")
            }
        }

    suspend fun authSignInWithGoogleIdToken(
        idToken: String,
        rawNonce: String? = null
    ): SupabaseHttpResult =
        withContext(Dispatchers.IO) {
            if (!SupabaseConfig.isConfigured) {
                return@withContext SupabaseHttpResult(0, errorCode = "not_configured", errorMessage = "Supabase key not configured")
            }
            try {
                val payload = JSONObject().apply {
                    put("provider", "google")
                    put("id_token", idToken)
                    if (!rawNonce.isNullOrBlank()) {
                        put("nonce", rawNonce)
                    }
                }.toString()
                val request = Request.Builder()
                    .url("${SupabaseConfig.SUPABASE_URL}/auth/v1/token?grant_type=id_token")
                    .header("apikey", SupabaseConfig.SUPABASE_ANON_KEY)
                    .header("Content-Type", "application/json")
                    .post(payload.toRequestBody(jsonMedia))
                    .build()

                client.newCall(request).execute().use { response ->
                    val body = response.body?.string()
                    if (response.isSuccessful) {
                        SupabaseHttpResult(response.code, body = body)
                    } else {
                        val parsed = parseError(response.code, body, response.message)
                        Log.w(
                            "SupabaseClient",
                            "Google id_token exchange failed: HTTP ${parsed.statusCode} code=${parsed.errorCode} msg=${parsed.errorMessage}"
                        )
                        parsed
                    }
                }
            } catch (e: Exception) {
                Log.e("SupabaseClient", "authSignInWithGoogleIdToken failed: ${e.javaClass.simpleName}: ${e.message}", e)
                SupabaseHttpResult(-1, errorCode = "network", errorMessage = "${e.javaClass.simpleName}: ${e.message ?: "Network error"}")
            }
        }

    suspend fun authExchangeCodeForSession(
        authCode: String,
        codeVerifier: String
    ): SupabaseHttpResult =
        withContext(Dispatchers.IO) {
            if (!SupabaseConfig.isConfigured) {
                return@withContext SupabaseHttpResult(0, errorCode = "not_configured", errorMessage = "Supabase key not configured")
            }
            if (authCode.isBlank() || codeVerifier.isBlank()) {
                return@withContext SupabaseHttpResult(400, errorCode = "missing_pkce", errorMessage = "Missing authorization code or verifier")
            }
            try {
                val payload = JSONObject().apply {
                    put("auth_code", authCode)
                    put("code_verifier", codeVerifier)
                }.toString()
                val request = Request.Builder()
                    .url("${SupabaseConfig.SUPABASE_URL}/auth/v1/token?grant_type=pkce")
                    .header("apikey", SupabaseConfig.SUPABASE_ANON_KEY)
                    .header("Content-Type", "application/json")
                    .post(payload.toRequestBody(jsonMedia))
                    .build()

                client.newCall(request).execute().use { response ->
                    val body = response.body?.string()
                    if (response.isSuccessful) {
                        SupabaseHttpResult(response.code, body = body)
                    } else {
                        val parsed = parseError(response.code, body, response.message)
                        Log.w(
                            "SupabaseClient",
                            "PKCE code exchange failed: HTTP ${parsed.statusCode} code=${parsed.errorCode} msg=${parsed.errorMessage}"
                        )
                        parsed
                    }
                }
            } catch (e: Exception) {
                Log.e("SupabaseClient", "authExchangeCodeForSession failed: ${e.javaClass.simpleName}: ${e.message}", e)
                SupabaseHttpResult(-1, errorCode = "network", errorMessage = "${e.javaClass.simpleName}: ${e.message ?: "Network error"}")
            }
        }

    suspend fun authGetUser(accessToken: String): SupabaseHttpResult =
        withContext(Dispatchers.IO) {
            if (!SupabaseConfig.isConfigured || accessToken.isBlank()) {
                return@withContext SupabaseHttpResult(401, errorCode = "unauthorized", errorMessage = "Missing access token")
            }
            try {
                val request = Request.Builder()
                    .url("${SupabaseConfig.SUPABASE_URL}/auth/v1/user")
                    .header("apikey", SupabaseConfig.SUPABASE_ANON_KEY)
                    .header("Authorization", "Bearer $accessToken")
                    .header("Accept", "application/json")
                    .get()
                    .build()

                client.newCall(request).execute().use { response ->
                    val body = response.body?.string()
                    if (response.isSuccessful) {
                        SupabaseHttpResult(response.code, body = body)
                    } else {
                        val parsed = parseError(response.code, body, response.message)
                        Log.w(
                            "SupabaseClient",
                            "authGetUser failed: HTTP ${parsed.statusCode} code=${parsed.errorCode} msg=${parsed.errorMessage}"
                        )
                        parsed
                    }
                }
            } catch (e: Exception) {
                Log.e("SupabaseClient", "authGetUser failed: ${e.javaClass.simpleName}: ${e.message}", e)
                SupabaseHttpResult(-1, errorCode = "network", errorMessage = "${e.javaClass.simpleName}: ${e.message ?: "Network error"}")
            }
        }

    suspend fun authRefreshSession(refreshToken: String): SupabaseHttpResult =
        withContext(Dispatchers.IO) {
            if (!SupabaseConfig.isConfigured || refreshToken.isBlank()) {
                return@withContext SupabaseHttpResult(401, errorCode = "unauthorized", errorMessage = "Missing refresh token")
            }
            try {
                val payload = JSONObject().apply {
                    put("refresh_token", refreshToken)
                }.toString()
                val request = Request.Builder()
                    .url("${SupabaseConfig.SUPABASE_URL}/auth/v1/token?grant_type=refresh_token")
                    .header("apikey", SupabaseConfig.SUPABASE_ANON_KEY)
                    .header("Content-Type", "application/json")
                    .post(payload.toRequestBody(jsonMedia))
                    .build()

                client.newCall(request).execute().use { response ->
                    val body = response.body?.string()
                    if (response.isSuccessful) {
                        SupabaseHttpResult(response.code, body = body)
                    } else {
                        parseError(response.code, body, response.message)
                    }
                }
            } catch (e: Exception) {
                Log.e("SupabaseClient", "authRefreshSession failed: ${e.message}", e)
                SupabaseHttpResult(-1, errorCode = "network", errorMessage = e.message ?: "Network error")
            }
        }

    suspend fun authSignOut(accessToken: String) = withContext(Dispatchers.IO) {
        if (!SupabaseConfig.isConfigured || accessToken.isBlank()) return@withContext
        try {
            val request = Request.Builder()
                .url("${SupabaseConfig.SUPABASE_URL}/auth/v1/logout")
                .header("apikey", SupabaseConfig.SUPABASE_ANON_KEY)
                .header("Authorization", "Bearer $accessToken")
                .post("{}".toRequestBody(jsonMedia))
                .build()
            client.newCall(request).execute().close()
        } catch (e: Exception) {
            Log.w("SupabaseClient", "authSignOut error: ${e.message}")
        }
    }

    suspend fun authSignOutGlobal(accessToken: String): Boolean = withContext(Dispatchers.IO) {
        if (!SupabaseConfig.isConfigured || accessToken.isBlank()) return@withContext false
        return@withContext try {
            val request = Request.Builder()
                .url("${SupabaseConfig.SUPABASE_URL}/auth/v1/logout?scope=global")
                .header("apikey", SupabaseConfig.SUPABASE_ANON_KEY)
                .header("Authorization", "Bearer $accessToken")
                .post("{}".toRequestBody(jsonMedia))
                .build()
            client.newCall(request).execute().use { it.isSuccessful }
        } catch (e: Exception) {
            Log.w("SupabaseClient", "authSignOutGlobal error: ${e.message}")
            false
        }
    }

    // --- PostgREST Endpoints (Always sends JWT session when authenticated) ---

    suspend fun getResult(
        table: String,
        queryParams: String = "select=*",
        requireAuth: Boolean = true
    ): SupabaseHttpResult = executeWithRetry(requireAuth, isIdempotentGet = true) { headers ->
        val suffix = if (queryParams.isNotBlank()) "?$queryParams" else ""
        val url = "${SupabaseConfig.SUPABASE_URL}/rest/v1/$table$suffix"
        Request.Builder()
            .url(url)
            .apply { headers.forEach { (k, v) -> header(k, v) } }
            .header("Accept", "application/json")
            .get()
            .build()
    }

    suspend fun postResult(
        table: String,
        jsonPayload: String,
        upsert: Boolean = false,
        onConflict: String? = null,
        requireAuth: Boolean = true
    ): SupabaseHttpResult = executeWithRetry(requireAuth) { headers ->
        val conflictParam = if (!onConflict.isNullOrBlank()) "?on_conflict=$onConflict" else ""
        val url = "${SupabaseConfig.SUPABASE_URL}/rest/v1/$table$conflictParam"
        val body = jsonPayload.toRequestBody(jsonMedia)
        val prefer = if (upsert) "resolution=merge-duplicates,return=representation" else "return=representation"
        Request.Builder()
            .url(url)
            .apply { headers.forEach { (k, v) -> header(k, v) } }
            .header("Content-Type", "application/json")
            .header("Prefer", prefer)
            .post(body)
            .build()
    }

    suspend fun patchResult(
        table: String,
        filterQuery: String,
        jsonPayload: String,
        requireAuth: Boolean = true
    ): SupabaseHttpResult = executeWithRetry(requireAuth) { headers ->
        val url = "${SupabaseConfig.SUPABASE_URL}/rest/v1/$table?$filterQuery"
        val body = jsonPayload.toRequestBody(jsonMedia)
        Request.Builder()
            .url(url)
            .apply { headers.forEach { (k, v) -> header(k, v) } }
            .header("Content-Type", "application/json")
            .header("Prefer", "return=representation")
            .patch(body)
            .build()
    }

    suspend fun deleteResult(
        table: String,
        filterQuery: String,
        requireAuth: Boolean = true
    ): SupabaseHttpResult = executeWithRetry(requireAuth) { headers ->
        val url = "${SupabaseConfig.SUPABASE_URL}/rest/v1/$table?$filterQuery"
        Request.Builder()
            .url(url)
            .apply { headers.forEach { (k, v) -> header(k, v) } }
            .delete()
            .build()
    }

    suspend fun storageUploadBytes(
        bucket: String,
        objectPath: String,
        bytes: ByteArray,
        contentType: String = "image/jpeg"
    ): SupabaseHttpResult = executeWithRetry(requireAuth = true) { headers ->
        val cleanBucket = bucket.trim().trim('/')
        val cleanPath = objectPath.trim().trim('/')
        val url = "${SupabaseConfig.SUPABASE_URL}/storage/v1/object/$cleanBucket/$cleanPath"
        val body = bytes.toRequestBody(contentType.toMediaType())
        Request.Builder()
            .url(url)
            .apply { headers.forEach { (k, v) -> header(k, v) } }
            .header("x-upsert", "true")
            .header("Content-Type", contentType)
            .post(body)
            .build()
    }

    suspend fun rpcResult(
        functionName: String,
        jsonPayload: String = "{}",
        requireAuth: Boolean = true
    ): SupabaseHttpResult = executeWithRetry(requireAuth) { headers ->
        val cleanFn = functionName.trim().trim('/')
        val url = "${SupabaseConfig.SUPABASE_URL}/rest/v1/rpc/$cleanFn"
        Request.Builder()
            .url(url)
            .apply { headers.forEach { (k, v) -> header(k, v) } }
            .header("Content-Type", "application/json")
            .post(jsonPayload.toRequestBody(jsonMedia))
            .build()
    }

    suspend fun invokeEdgeFunctionResult(
        functionName: String,
        jsonPayload: String = "{}",
        requireAuth: Boolean = true
    ): SupabaseHttpResult = executeWithRetry(requireAuth) { headers ->
        val cleanFn = functionName.trim().trim('/')
        val url = "${SupabaseConfig.SUPABASE_URL}/functions/v1/$cleanFn"
        Request.Builder()
            .url(url)
            .apply { headers.forEach { (k, v) -> header(k, v) } }
            .header("Content-Type", "application/json")
            .header("Accept", "application/json")
            .post(jsonPayload.toRequestBody(jsonMedia))
            .build()
    }

    suspend fun storageCreateSignedUrl(
        bucket: String,
        objectPath: String,
        expiresInSeconds: Int = 3600
    ): String? {
        val cleanBucket = bucket.trim().trim('/')
        val cleanPath = objectPath.trim().trim('/')
        if (cleanBucket.isBlank() || cleanPath.isBlank()) return null
        val payload = JSONObject().put("expiresIn", expiresInSeconds.coerceIn(60, 86400)).toString()
        val res = executeWithRetry(requireAuth = true) { headers ->
            val url = "${SupabaseConfig.SUPABASE_URL}/storage/v1/object/sign/$cleanBucket/$cleanPath"
            Request.Builder()
                .url(url)
                .apply { headers.forEach { (k, v) -> header(k, v) } }
                .header("Content-Type", "application/json")
                .post(payload.toRequestBody(jsonMedia))
                .build()
        }
        if (!res.isSuccess || res.body.isNullOrBlank()) return null
        return runCatching {
            val signedPath = JSONObject(res.body).optString("signedURL", "")
            when {
                signedPath.startsWith("https://") -> signedPath
                signedPath.startsWith("/") -> "${SupabaseConfig.SUPABASE_URL}/storage/v1$signedPath"
                else -> null
            }
        }.getOrNull()
    }

    private suspend fun executeWithRetry(
        requireAuth: Boolean,
        isIdempotentGet: Boolean = false,
        buildRequest: (headers: Map<String, String>) -> Request
    ): SupabaseHttpResult = withContext(Dispatchers.IO) {
        if (!SupabaseConfig.isConfigured) {
            return@withContext SupabaseHttpResult(0, errorCode = "not_configured", errorMessage = "Supabase key not configured")
        }

        var jwt = userJwtToken()
        if (requireAuth && jwt.isNullOrBlank()) {
            val refreshed = onUnauthorizedRefresh?.invoke(false) == true
            jwt = if (refreshed) userJwtToken() else null
            if (jwt.isNullOrBlank()) {
                return@withContext SupabaseHttpResult(401, errorCode = "unauthorized", errorMessage = "Authentication required")
            }
        }

        val maxTransientAttempts = if (isIdempotentGet) 3 else 1
        var attempt = 0
        var lastResult = SupabaseHttpResult(-1, errorCode = "network", errorMessage = "Network error")

        while (attempt < maxTransientAttempts) {
            attempt++
            try {
                val initialHeaders = buildPostgrestHeaders(SupabaseConfig.SUPABASE_ANON_KEY, jwt, requireAuth)
                val firstRes = client.newCall(buildRequest(initialHeaders)).execute().use { response ->
                    val rawBody = response.body?.string()
                    if (response.isSuccessful) {
                        SupabaseHttpResult(response.code, body = rawBody)
                    } else {
                        parseError(response.code, rawBody, response.message)
                    }
                }

                if (firstRes.statusCode == 401 && onUnauthorizedRefresh != null) {
                    val refreshed = onUnauthorizedRefresh.invoke(true)
                    val newJwt = if (refreshed) userJwtToken() else null
                    if (!newJwt.isNullOrBlank()) {
                        val retryHeaders = buildPostgrestHeaders(SupabaseConfig.SUPABASE_ANON_KEY, newJwt, requireAuth)
                        return@withContext client.newCall(buildRequest(retryHeaders)).execute().use { retryResponse ->
                            val retryBody = retryResponse.body?.string()
                            if (retryResponse.isSuccessful) {
                                SupabaseHttpResult(retryResponse.code, body = retryBody)
                            } else {
                                parseError(retryResponse.code, retryBody, retryResponse.message)
                            }
                        }
                    } else if (!requireAuth && jwt != null) {
                        // If user session JWT expired on a public read, fall back cleanly to anon headers
                        val anonHeaders = buildPostgrestHeaders(SupabaseConfig.SUPABASE_ANON_KEY, null, requireAuth = false)
                        return@withContext client.newCall(buildRequest(anonHeaders)).execute().use { retryResponse ->
                            val retryBody = retryResponse.body?.string()
                            if (retryResponse.isSuccessful) {
                                SupabaseHttpResult(retryResponse.code, body = retryBody)
                            } else {
                                parseError(retryResponse.code, retryBody, retryResponse.message)
                            }
                        }
                    }
                }

                if (isIdempotentGet && isTransientStatus(firstRes.statusCode) && attempt < maxTransientAttempts) {
                    delay(backoffDelayMs(attempt))
                    lastResult = firstRes
                    continue
                }

                return@withContext firstRes
            } catch (e: IOException) {
                Log.w("SupabaseClient", "Transient IO error (attempt $attempt/$maxTransientAttempts): ${e.message}")
                lastResult = SupabaseHttpResult(-1, errorCode = "network", errorMessage = e.message ?: "Network error")
                if (isIdempotentGet && attempt < maxTransientAttempts) {
                    delay(backoffDelayMs(attempt))
                    continue
                }
                return@withContext lastResult
            } catch (e: Exception) {
                Log.e("SupabaseClient", "Request failed: ${e.message}", e)
                return@withContext SupabaseHttpResult(-1, errorCode = "network", errorMessage = e.message ?: "Network error")
            }
        }
        lastResult
    }

    companion object {
        internal fun isTransientStatus(statusCode: Int): Boolean =
            statusCode == 429 || statusCode == 502 || statusCode == 503 || statusCode == 504

        internal fun backoffDelayMs(attempt: Int): Long = when (attempt) {
            1 -> 400L
            2 -> 900L
            else -> 1500L
        }
    }
}
