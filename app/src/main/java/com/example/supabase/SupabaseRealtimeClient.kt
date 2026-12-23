package com.example.supabase

import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/**
 * Lightweight OkHttp WebSocket client speaking Supabase Realtime Phoenix Channels protocol
 * for live `public.messages` postgres_changes events.
 */
class SupabaseRealtimeClient(
    private val accessTokenProvider: () -> String?,
    private val onMessagesChanged: suspend (requestId: String?) -> Unit,
    private val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .pingInterval(25, TimeUnit.SECONDS)
        .build()
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val refCounter = AtomicInteger(1)

    private var webSocket: WebSocket? = null
    private var heartbeatJob: Job? = null
    private var reconnectJob: Job? = null
    private var shouldBeConnected = false
    private var reconnectAttempt = 0

    private val _isConnected = MutableStateFlow(false)
    val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

    fun connect() {
        shouldBeConnected = true
        if (webSocket != null || !SupabaseConfig.isConfigured) return
        val jwt = accessTokenProvider()?.trim()
        if (jwt.isNullOrBlank()) return

        val wsBase = SupabaseConfig.SUPABASE_URL
            .replace("https://", "wss://")
            .replace("http://", "ws://")
        val url = "$wsBase/realtime/v1/websocket?apikey=${SupabaseConfig.SUPABASE_ANON_KEY}&vsn=1.0.0"

        val request = Request.Builder().url(url).build()
        webSocket = okHttpClient.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                Log.i("SupabaseRealtime", "Connected to Supabase Realtime")
                reconnectAttempt = 0
                _isConnected.value = true
                joinMessagesChannel(webSocket, jwt)
                startHeartbeat(webSocket)
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                handleIncomingFrame(text)
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(1000, null)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                cleanupSocket()
                scheduleReconnect()
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                Log.w("SupabaseRealtime", "Realtime socket failed: ${t.message}")
                cleanupSocket()
                scheduleReconnect()
            }
        })
    }

    fun disconnect() {
        shouldBeConnected = false
        reconnectAttempt = 0
        reconnectJob?.cancel()
        reconnectJob = null
        heartbeatJob?.cancel()
        heartbeatJob = null
        webSocket?.close(1000, "client_disconnect")
        webSocket = null
        _isConnected.value = false
    }

    private fun joinMessagesChannel(ws: WebSocket, jwt: String) {
        val pgChange = JSONObject().apply {
            put("event", "*")
            put("schema", "public")
            put("table", SupabaseConfig.Tables.MESSAGES)
        }
        val config = JSONObject().apply {
            put("broadcast", JSONObject().put("self", false))
            put("presence", JSONObject().put("key", ""))
            put("postgres_changes", org.json.JSONArray().put(pgChange))
        }
        val payload = JSONObject().apply {
            put("config", config)
            put("access_token", jwt)
        }
        val joinMsg = JSONObject().apply {
            put("topic", TOPIC_MESSAGES)
            put("event", "phx_join")
            put("payload", payload)
            put("ref", refCounter.getAndIncrement().toString())
        }
        ws.send(joinMsg.toString())
    }

    private fun startHeartbeat(ws: WebSocket) {
        heartbeatJob?.cancel()
        heartbeatJob = scope.launch {
            while (isActive && shouldBeConnected) {
                delay(25_000L)
                val hb = JSONObject().apply {
                    put("topic", "phoenix")
                    put("event", "heartbeat")
                    put("payload", JSONObject())
                    put("ref", refCounter.getAndIncrement().toString())
                }
                ws.send(hb.toString())
            }
        }
    }

    private fun handleIncomingFrame(raw: String) {
        try {
            val obj = JSONObject(raw)
            val event = obj.optString("event")
            if (event == "postgres_changes") {
                val data = obj.optJSONObject("payload")?.optJSONObject("data")
                val record = data?.optJSONObject("record") ?: data?.optJSONObject("old_record")
                val reqId = extractRequestId(record)
                scope.launch {
                    onMessagesChanged(reqId)
                }
            }
        } catch (_: Exception) {
        }
    }

    private fun extractRequestId(record: JSONObject?): String? {
        if (record == null) return null
        fun clean(key: String): String? {
            if (!record.has(key) || record.isNull(key)) return null
            val v = record.optString(key, "")
            return v.takeIf { it.isNotBlank() && it != "null" }
        }
        return clean("request_id") ?: clean("job_request_id")
    }

    private fun cleanupSocket() {
        heartbeatJob?.cancel()
        heartbeatJob = null
        webSocket = null
        _isConnected.value = false
    }

    private fun scheduleReconnect() {
        if (!shouldBeConnected) return
        if (reconnectJob?.isActive == true) return
        val delayMs = computeReconnectDelayMs(reconnectAttempt)
        reconnectAttempt = (reconnectAttempt + 1).coerceAtMost(6)
        reconnectJob = scope.launch {
            delay(delayMs)
            if (shouldBeConnected) {
                connect()
            }
        }
    }

    companion object {
        private const val TOPIC_MESSAGES = "realtime:public:messages"

        internal fun computeReconnectDelayMs(attempt: Int): Long {
            val base = 2_000L
            val shift = attempt.coerceIn(0, 4)
            return (base shl shift).coerceAtMost(30_000L)
        }
    }
}
