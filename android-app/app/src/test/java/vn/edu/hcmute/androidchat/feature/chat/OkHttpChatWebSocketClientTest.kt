package vn.edu.hcmute.androidchat.feature.chat

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import org.junit.Assert.assertEquals
import org.junit.Test
import vn.edu.hcmute.androidchat.feature.chat.data.OkHttpChatWebSocketClient
import vn.edu.hcmute.androidchat.feature.chat.model.WsConnectionState
import java.io.IOException

class OkHttpChatWebSocketClientTest {
    @Test
    fun networkInterruptionReconnectsWithFreshAccessToken() = runBlocking {
        val calls = mutableListOf<SocketCall>()
        var tokenReads = 0
        val (transport, scope) = client(
            calls = calls,
            accessTokenProvider = { "fresh-${++tokenReads}" }
        )

        transport.connect("ws://127.0.0.1:8080/ws/chat", "initial-token")
        calls.last().fail()

        assertEquals(2, calls.size)
        assertEquals("Bearer fresh-1", calls.last().request.header("Authorization"))
        transport.disconnect()
        scope.cancel()
    }

    @Test
    fun unauthorizedHandshakeRefreshesOnlyOnceAndStopsOnSecondUnauthorized() = runBlocking {
        val calls = mutableListOf<SocketCall>()
        var refreshCalls = 0
        val (transport, scope) = client(
            calls = calls,
            accessTokenProvider = { "fresh-token" },
            refreshAccessToken = { "refreshed-${++refreshCalls}" }
        )

        transport.connect("ws://127.0.0.1:8080/ws/chat", "expired-token")
        calls.last().fail(statusCode = 401)
        assertEquals(2, calls.size)
        assertEquals("Bearer refreshed-1", calls.last().request.header("Authorization"))
        assertEquals(1, refreshCalls)

        calls.last().fail(statusCode = 401)

        assertEquals(2, calls.size)
        assertEquals(WsConnectionState.DISCONNECTED, transport.connectionState.value)
        transport.disconnect()
        scope.cancel()
    }

    @Test
    fun refreshFailureDoesNotReconnectWithExpiredToken() = runBlocking {
        val calls = mutableListOf<SocketCall>()
        val (transport, scope) = client(
            calls = calls,
            accessTokenProvider = { "expired-token" },
            refreshAccessToken = { null }
        )

        transport.connect("ws://127.0.0.1:8080/ws/chat", "expired-token")
        calls.last().fail(statusCode = 401)

        assertEquals(1, calls.size)
        assertEquals(WsConnectionState.DISCONNECTED, transport.connectionState.value)
        transport.disconnect()
        scope.cancel()
    }

    @Test
    fun networkReconnectAttemptsAreBounded() = runBlocking {
        val calls = mutableListOf<SocketCall>()
        val (transport, scope) = client(
            calls = calls,
            accessTokenProvider = { "fresh-token" }
        )

        transport.connect("ws://127.0.0.1:8080/ws/chat", "initial-token")
        repeat(9) { calls.last().fail() }

        assertEquals(9, calls.size)
        assertEquals(WsConnectionState.DISCONNECTED, transport.connectionState.value)
        transport.disconnect()
        scope.cancel()
    }

    @Test
    fun backgroundPausesReconnectAndForegroundUsesFreshToken() = runBlocking {
        val calls = mutableListOf<SocketCall>()
        val (transport, scope) = client(calls, { "fresh-token" })
        transport.connect("ws://127.0.0.1:8080/ws/chat", "initial-token")
        val stale = calls.single()
        transport.setSessionActive(false)
        stale.fail()
        assertEquals(1, calls.size)
        assertEquals(WsConnectionState.DISCONNECTED, transport.connectionState.value)
        transport.setSessionActive(true)
        assertEquals(2, calls.size)
        assertEquals("Bearer fresh-token", calls.last().request.header("Authorization"))
        transport.disconnect()
        transport.setSessionActive(false)
        transport.setSessionActive(true)
        assertEquals(2, calls.size)
        scope.cancel()
    }

    private fun client(
        calls: MutableList<SocketCall>,
        accessTokenProvider: suspend () -> String?,
        refreshAccessToken: suspend () -> String? = { "refreshed-token" }
    ): Pair<OkHttpChatWebSocketClient, CoroutineScope> {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val transport = OkHttpChatWebSocketClient(
            client = OkHttpClient(),
            scope = scope,
            baseReconnectDelayMs = 0L,
            maxReconnectDelayMs = 0L,
            accessTokenProvider = accessTokenProvider,
            refreshAccessToken = refreshAccessToken,
            socketFactory = { request, listener ->
                FakeWebSocket(request).also { socket -> calls += SocketCall(request, listener, socket) }
            }
        )
        return transport to scope
    }

    private data class SocketCall(
        val request: Request,
        val listener: WebSocketListener,
        val socket: FakeWebSocket
    ) {
        fun fail(statusCode: Int? = null) {
            val response = statusCode?.let {
                Response.Builder()
                    .request(request)
                    .protocol(Protocol.HTTP_1_1)
                    .code(it)
                    .message("Test response")
                    .build()
            }
            listener.onFailure(socket, IOException("test disconnect"), response)
        }
    }

    private class FakeWebSocket(private val wsRequest: Request) : WebSocket {
        override fun request(): Request = wsRequest
        override fun queueSize(): Long = 0L
        override fun send(text: String): Boolean = true
        override fun send(bytes: ByteString): Boolean = true
        override fun close(code: Int, reason: String?): Boolean = true
        override fun cancel() = Unit
    }
}
