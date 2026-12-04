package vn.edu.hcmute.androidchat.feature.chat

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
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
    fun networkReconnectContinuesAfterMoreThanEightFailures() = runBlocking {
        val calls = mutableListOf<SocketCall>()
        val (transport, scope) = client(
            calls = calls,
            accessTokenProvider = { "fresh-token" }
        )

        transport.connect("ws://127.0.0.1:8080/ws/chat", "initial-token")
        repeat(12) { calls.last().fail() }

        assertEquals(13, calls.size)
        assertEquals(WsConnectionState.RECONNECTING, transport.connectionState.value)
        transport.disconnect()
        scope.cancel()
    }

    @Test fun offlineRefreshRetriesUntilNetworkReturnsWithoutOpeningAnExpiredSocket() = runTest {
        val calls = mutableListOf<SocketCall>()
        var reads = 0
        val (transport, _) = client(calls, {
            if (++reads <= 12) throw IOException("offline")
            "current-token"
        }, testScope = this, delayMs = 10)
        transport.connectWhenReady("ws://127.0.0.1:8080/ws/chat")
        advanceTimeBy(5_000); runCurrent()
        assertEquals(13, reads)
        assertEquals(1, calls.size)
        assertEquals("Bearer current-token", calls.single().request.header("Authorization"))
        transport.disconnect()
    }

    @Test fun unauthorizedRefreshKeepsRetryingNetworkFailuresButRefreshesOnlyUntilHandshake() = runTest {
        val calls = mutableListOf<SocketCall>()
        var refreshes = 0
        val (transport, _) = client(calls, { "expired" }, {
            if (++refreshes <= 2) throw IOException("offline")
            "refreshed"
        }, testScope = this, delayMs = 10)
        transport.connect("ws://127.0.0.1:8080/ws/chat", "expired")
        calls.last().fail(401)
        advanceTimeBy(1_000); runCurrent()
        assertEquals(3, refreshes)
        assertEquals(2, calls.size)
        assertEquals("Bearer refreshed", calls.last().request.header("Authorization"))
        calls.last().fail(401)
        advanceTimeBy(1_000); runCurrent()
        assertEquals(2, calls.size)
        assertEquals(WsConnectionState.DISCONNECTED, transport.connectionState.value)
        transport.disconnect()
    }

    @Test fun tokenResponseAfterLogoutCannotReopenSocket() = runTest {
        val calls = mutableListOf<SocketCall>()
        val response = CompletableDeferred<String>()
        val (transport, _) = client(calls, { withContext(NonCancellable) { response.await() } }, testScope = this)
        transport.connectWhenReady("ws://127.0.0.1:8080/ws/chat")
        runCurrent()
        transport.disconnect()
        response.complete("late-token")
        runCurrent()
        assertEquals(0, calls.size)
        assertEquals(WsConnectionState.DISCONNECTED, transport.connectionState.value)
    }

    @Test fun backgroundStopsTokenRetriesAndForegroundRestartsThem() = runTest {
        val calls = mutableListOf<SocketCall>()
        var online = false
        var reads = 0
        val (transport, _) = client(calls, {
            reads++
            if (!online) throw IOException("offline")
            "fresh"
        }, testScope = this, delayMs = 10)
        transport.connectWhenReady("ws://127.0.0.1:8080/ws/chat")
        advanceTimeBy(100); runCurrent()
        transport.setSessionActive(false)
        val pausedReads = reads
        advanceTimeBy(10_000); runCurrent()
        assertEquals(pausedReads, reads)
        assertEquals(0, calls.size)
        online = true
        transport.setSessionActive(true)
        advanceTimeBy(100); runCurrent()
        assertEquals(1, calls.size)
        transport.disconnect()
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
        refreshAccessToken: suspend () -> String? = { "refreshed-token" },
        testScope: CoroutineScope? = null,
        delayMs: Long = 0L
    ): Pair<OkHttpChatWebSocketClient, CoroutineScope> {
        val scope = testScope ?: CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val transport = OkHttpChatWebSocketClient(
            client = OkHttpClient(),
            scope = scope,
            baseReconnectDelayMs = delayMs,
            maxReconnectDelayMs = delayMs * 10,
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
