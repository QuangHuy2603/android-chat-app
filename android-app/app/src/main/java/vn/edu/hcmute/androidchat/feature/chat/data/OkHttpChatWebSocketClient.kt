package vn.edu.hcmute.androidchat.feature.chat.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import vn.edu.hcmute.androidchat.feature.chat.model.MessageDeliveryStatus
import vn.edu.hcmute.androidchat.feature.chat.model.MessageType
import vn.edu.hcmute.androidchat.feature.chat.model.WsConnectionState
import java.util.concurrent.TimeUnit
import kotlin.math.min

/**
 * OkHttp-backed WebSocket transport for `/ws/chat` with exponential-backoff reconnect.
 * Never logs Authorization headers or raw access tokens.
 */
class OkHttpChatWebSocketClient(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .pingInterval(25, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .build(),
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
    private val baseReconnectDelayMs: Long = 1_000L,
    private val maxReconnectDelayMs: Long = 30_000L,
    accessTokenProvider: (suspend () -> String?)? = null,
    refreshAccessToken: (suspend () -> String?)? = null,
    private val socketFactory: (Request, WebSocketListener) -> WebSocket = { request, listener ->
        client.newWebSocket(request, listener)
    }
) : ChatRealtimeTransport {
    private val reconnectTokenResolver = WebSocketReconnectTokenResolver(
        accessTokenProvider = accessTokenProvider,
        refreshAccessToken = refreshAccessToken
    )

    private val _connectionState = MutableStateFlow(WsConnectionState.DISCONNECTED)
    override val connectionState: StateFlow<WsConnectionState> = _connectionState.asStateFlow()

    private val _events = MutableSharedFlow<ChatServerEvent>(extraBufferCapacity = 64)
    override val events: SharedFlow<ChatServerEvent> = _events.asSharedFlow()

    @Volatile
    private var activeSocket: WebSocket? = null

    @Volatile
    private var manualDisconnect = false

    @Volatile private var sessionActive = true

    @Volatile
    private var lastWsUrl: String? = null

    @Volatile
    private var lastAccessToken: String? = null

    private var reconnectAttempt = 0
    private var reconnectJob: Job? = null

    @Volatile
    private var unauthorizedRefreshAttempted = false

    fun updateTokenProviders(access: suspend () -> String?, refresh: suspend () -> String?) {
        reconnectTokenResolver.updateProviders(access, refresh)
    }

    @Synchronized
    override fun connect(wsUrl: String, accessToken: String) {
        if (wsUrl.isBlank() || accessToken.isBlank()) {
            _connectionState.value = WsConnectionState.DISCONNECTED
            return
        }
        manualDisconnect = false
        reconnectJob?.cancel()
        reconnectJob = null
        lastWsUrl = wsUrl
        lastAccessToken = accessToken
        reconnectTokenResolver.setInitialToken(accessToken)
        unauthorizedRefreshAttempted = false
        openSocket(wsUrl, accessToken, isReconnect = false)
    }

    @Synchronized
    private fun openSocket(wsUrl: String, accessToken: String, isReconnect: Boolean) {
        if (!sessionActive || manualDisconnect) return
        activeSocket?.close(1000, "Reconnecting")
        _connectionState.value = if (isReconnect) {
            WsConnectionState.RECONNECTING
        } else {
            WsConnectionState.CONNECTING
        }

        val request = Request.Builder()
            .url(wsUrl)
            .header("Authorization", "Bearer $accessToken")
            .build()

        activeSocket = socketFactory(
            request,
            object : WebSocketListener() {
                override fun onOpen(webSocket: WebSocket, response: Response) {
                    synchronized(this@OkHttpChatWebSocketClient) {
                        if (activeSocket !== webSocket) return
                        reconnectAttempt = 0
                        unauthorizedRefreshAttempted = false
                        _connectionState.value = WsConnectionState.CONNECTED
                    }
                }

                override fun onMessage(webSocket: WebSocket, text: String) {
                    if (activeSocket !== webSocket || !sessionActive) return
                    ChatRealtimeParser.decodeEvent(text)?.let { event ->
                        _events.tryEmit(event)
                    }
                }

                override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                    webSocket.close(1000, null)
                }

                override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                    synchronized(this@OkHttpChatWebSocketClient) {
                        if (activeSocket !== webSocket) return
                        activeSocket = null
                        if (!manualDisconnect && code != 1008) {
                            scheduleReconnect(forceRefresh = false)
                        } else {
                            _connectionState.value = WsConnectionState.DISCONNECTED
                        }
                    }
                }

                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                    synchronized(this@OkHttpChatWebSocketClient) {
                        if (activeSocket !== webSocket) return
                        activeSocket = null
                        _events.tryEmit(
                            ChatServerEvent.Error(
                                requestId = null,
                                code = "WS_CONNECTION_FAILED",
                                message = t.message ?: "WebSocket connection failed"
                            )
                        )
                        if (!manualDisconnect && response?.code == 401 && !unauthorizedRefreshAttempted) {
                            unauthorizedRefreshAttempted = true
                            scheduleReconnect(forceRefresh = true)
                        } else if (!manualDisconnect && response?.code != 401) {
                            scheduleReconnect(forceRefresh = false)
                        } else {
                            _connectionState.value = WsConnectionState.DISCONNECTED
                        }
                    }
                }
            }
        )
    }

    @Synchronized
    private fun scheduleReconnect(forceRefresh: Boolean) {
        val url = lastWsUrl
        if (reconnectAttempt >= MAX_RECONNECT_ATTEMPTS) {
            _events.tryEmit(
                ChatServerEvent.Error(
                    requestId = null,
                    code = "WS_RECONNECT_LIMIT_REACHED",
                    message = "WebSocket reconnect limit reached"
                )
            )
            _connectionState.value = WsConnectionState.DISCONNECTED
            return
        }
        if (!sessionActive || manualDisconnect || url.isNullOrBlank() || lastAccessToken.isNullOrBlank()) {
            _connectionState.value = WsConnectionState.DISCONNECTED
            return
        }
        reconnectJob?.cancel()
        val shift = min(reconnectAttempt, 5)
        val delayMs = min(baseReconnectDelayMs shl shift, maxReconnectDelayMs)
        reconnectAttempt += 1
        _connectionState.value = WsConnectionState.RECONNECTING
        reconnectJob = scope.launch {
            delay(delayMs)
            if (!manualDisconnect && sessionActive) {
                val token = try {
                    reconnectTokenResolver.resolve(forceRefresh)
                } catch (exception: CancellationException) {
                    throw exception
                } catch (_: Exception) {
                    null
                }
                if (token.isNullOrBlank() || manualDisconnect || !sessionActive) {
                    _events.tryEmit(
                        ChatServerEvent.Error(
                            requestId = null,
                            code = "WS_AUTH_TOKEN_UNAVAILABLE",
                            message = "An active access token is required to reconnect"
                        )
                    )
                    _connectionState.value = WsConnectionState.DISCONNECTED
                    reconnectJob = null
                } else {
                    lastAccessToken = token
                    openSocket(url, token, isReconnect = true)
                }
            }
        }
    }

    @Synchronized
    fun setSessionActive(active: Boolean) {
        if (sessionActive == active) return
        sessionActive = active
        reconnectJob?.cancel()
        reconnectJob = null
        if (!active) {
            val socket = activeSocket
            activeSocket = null
            socket?.close(1000, "App background")
            _connectionState.value = WsConnectionState.DISCONNECTED
        } else if (!manualDisconnect && lastWsUrl != null) {
            reconnectAttempt = 0
            scheduleReconnect(forceRefresh = false)
        }
    }

    @Synchronized
    override fun disconnect() {
        manualDisconnect = true
        reconnectJob?.cancel()
        reconnectJob = null
        reconnectAttempt = 0
        unauthorizedRefreshAttempted = false
        lastWsUrl = null
        lastAccessToken = null
        reconnectTokenResolver.setInitialToken(null)
        val socket = activeSocket
        activeSocket = null
        socket?.close(1000, "Client disconnect")
        _connectionState.value = WsConnectionState.DISCONNECTED
    }

    fun syncPresence(): Boolean = activeSocket?.send(ChatRealtimeParser.encodePresenceSync()) ?: false

    override fun sendMessage(
        clientMessageId: String,
        conversationId: Long,
        content: String,
        type: MessageType,
        replyToId: Long?,
        mediaRef: Long?,
        metadataJson: String?
    ): Boolean {
        val socket = activeSocket ?: return false
        val frame = ChatRealtimeParser.encodeMessageSend(
            clientMessageId = clientMessageId,
            conversationId = conversationId,
            content = content,
            type = type,
            replyToId = replyToId,
            mediaRef = mediaRef,
            metadataJson = metadataJson
        )
        return socket.send(frame)
    }

    override fun sendTyping(conversationId: Long, isTyping: Boolean): Boolean {
        val socket = activeSocket ?: return false
        return socket.send(ChatRealtimeParser.encodeTyping(conversationId, isTyping))
    }

    override fun sendReceipt(
        conversationId: Long,
        messageId: Long,
        status: MessageDeliveryStatus
    ): Boolean {
        val socket = activeSocket ?: return false
        return socket.send(ChatRealtimeParser.encodeReceipt(conversationId, messageId, status))
    }

    override fun sendCallSignal(
        conversationId: Long,
        callId: String,
        signalType: String,
        targetUserId: Long?,
        sdpOrCandidate: String?
    ): Boolean {
        val socket = activeSocket ?: return false
        return socket.send(
            ChatRealtimeParser.encodeCallSignal(
                requestId = callId,
                conversationId = conversationId,
                callId = callId,
                signalType = signalType,
                targetUserId = targetUserId,
                sdpOrCandidate = sdpOrCandidate
            )
        )
    }

    override fun sendCallNegotiation(
        conversationId: Long,
        callId: String,
        signalType: String,
        targetUserId: Long?,
        sdpOrCandidate: String?,
        negotiationId: String?
    ): Boolean {
        val socket = activeSocket ?: return false
        return socket.send(ChatRealtimeParser.encodeCallSignal(conversationId, callId, signalType,
            targetUserId, sdpOrCandidate, requestId = callId, negotiationId = negotiationId))
    }

    private companion object {
        const val MAX_RECONNECT_ATTEMPTS = 8
    }
}
