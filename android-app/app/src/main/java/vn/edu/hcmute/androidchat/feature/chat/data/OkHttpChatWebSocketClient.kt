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
    private var connectionGeneration = 0L

    @Volatile private var authenticationStopped = false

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
        authenticationStopped = false
        connectionGeneration++
        reconnectAttempt = 0
        reconnectJob?.cancel()
        reconnectJob = null
        lastWsUrl = wsUrl
        reconnectTokenResolver.setInitialToken(accessToken)
        unauthorizedRefreshAttempted = false
        openSocket(wsUrl, accessToken, isReconnect = false)
    }

    @Synchronized
    fun connectWhenReady(wsUrl: String) {
        if (wsUrl.isBlank()) return
        manualDisconnect = false
        authenticationStopped = false
        connectionGeneration++
        reconnectAttempt = 0
        reconnectJob?.cancel()
        reconnectJob = null
        val previous = activeSocket
        activeSocket = null
        previous?.cancel()
        lastWsUrl = wsUrl
        reconnectTokenResolver.setInitialToken(null)
        unauthorizedRefreshAttempted = false
        scheduleReconnect(forceRefresh = false)
    }

    @Synchronized
    private fun openSocket(wsUrl: String, accessToken: String, isReconnect: Boolean) {
        if (!sessionActive || manualDisconnect) return
        val previous = activeSocket
        activeSocket = null
        previous?.close(1000, "Reconnecting")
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
                            if (code == 1008) authenticationStopped = true
                            _connectionState.value = WsConnectionState.DISCONNECTED
                        }
                    }
                }

                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                    runCatching { android.util.Log.w("ChatWebSocket", "connect: ${t.javaClass.simpleName}; HTTP=${response?.code}") }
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
                            if (response?.code == 401) authenticationStopped = true
                            _connectionState.value = WsConnectionState.DISCONNECTED
                        }
                    }
                }
            }
        )
    }

    private fun canReconnect(epoch: Long): Boolean =
        epoch == connectionGeneration && sessionActive && !manualDisconnect && !authenticationStopped

    @Synchronized
    private fun scheduleReconnect(forceRefresh: Boolean) {
        val url = lastWsUrl
        val epoch = connectionGeneration
        if (!canReconnect(epoch) || url.isNullOrBlank()) {
            _connectionState.value = WsConnectionState.DISCONNECTED
            return
        }
        reconnectJob?.cancel()
        _connectionState.value = WsConnectionState.RECONNECTING
        reconnectJob = scope.launch {
            var tokenFailed = false
            while (canReconnect(epoch)) {
                val delayMs = synchronized(this@OkHttpChatWebSocketClient) {
                    val shift = min(reconnectAttempt, 5)
                    reconnectAttempt = min(reconnectAttempt + 1, 6)
                    min(baseReconnectDelayMs shl shift, maxReconnectDelayMs)
                }
                // Keep a suspension point even with zero-delay test settings after token failure.
                delay(if (tokenFailed) delayMs.coerceAtLeast(1L) else delayMs)
                if (!canReconnect(epoch)) return@launch
                val token = try {
                    reconnectTokenResolver.resolve(forceRefresh)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (failure: Exception) {
                    runCatching { android.util.Log.w("ChatWebSocket", "refresh/reconnect: ${failure.javaClass.simpleName}") }
                    if (canReconnect(epoch)) _events.tryEmit(ChatServerEvent.Error(
                        requestId = null, code = "WS_AUTH_RETRYING", message = "Token refresh unavailable; reconnect will retry"))
                    tokenFailed = true
                    continue
                }
                synchronized(this@OkHttpChatWebSocketClient) {
                    if (!canReconnect(epoch)) return@launch
                    reconnectJob = null
                    if (token.isNullOrBlank()) {
                        authenticationStopped = true
                        _events.tryEmit(ChatServerEvent.Error(
                            requestId = null, code = "WS_AUTH_TOKEN_UNAVAILABLE", message = "An active session is required to reconnect"))
                        _connectionState.value = WsConnectionState.DISCONNECTED
                    } else {
                        openSocket(url, token, isReconnect = true)
                    }
                }
                return@launch
            }
        }
    }

    @Synchronized
    fun setSessionActive(active: Boolean) {
        if (sessionActive == active) return
        sessionActive = active
        connectionGeneration++
        reconnectJob?.cancel()
        reconnectJob = null
        if (!active) {
            val socket = activeSocket
            activeSocket = null
            socket?.close(1000, "App background")
            _connectionState.value = WsConnectionState.DISCONNECTED
        } else if (!manualDisconnect && !authenticationStopped && lastWsUrl != null) {
            reconnectAttempt = 0
            scheduleReconnect(forceRefresh = false)
        }
    }

    @Synchronized
    override fun disconnect() {
        manualDisconnect = true
        connectionGeneration++
        reconnectJob?.cancel()
        reconnectJob = null
        reconnectAttempt = 0
        unauthorizedRefreshAttempted = false
        lastWsUrl = null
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

}
