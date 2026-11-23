package vn.edu.hcmute.androidchat.feature.chat

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import vn.edu.hcmute.androidchat.feature.chat.data.WebSocketReconnectTokenResolver

class WebSocketReconnectTokenResolverTest {
    @Test
    fun reconnectGetsFreshTokenAndUnauthorizedHandshakeForcesRefresh() = runBlocking {
        var freshReads = 0
        var refreshCalls = 0
        val resolver = WebSocketReconnectTokenResolver(
            accessTokenProvider = { "fresh-${++freshReads}" },
            refreshAccessToken = { "refreshed-${++refreshCalls}" }
        )
        resolver.setInitialToken("stale-initial")

        assertEquals("fresh-1", resolver.resolve(forceRefresh = false))
        assertEquals("refreshed-1", resolver.resolve(forceRefresh = true))
        assertEquals(1, freshReads)
        assertEquals(1, refreshCalls)
    }

    @Test
    fun providerFailureDoesNotReuseStaleInitialToken() = runBlocking {
        val resolver = WebSocketReconnectTokenResolver(
            accessTokenProvider = { null },
            refreshAccessToken = { null }
        )
        resolver.setInitialToken("stale-initial")

        assertNull(resolver.resolve(forceRefresh = false))
        assertNull(resolver.resolve(forceRefresh = true))
    }

    @Test
    fun legacyTransportWithoutProviderRetainsCurrentSessionToken() = runBlocking {
        val resolver = WebSocketReconnectTokenResolver(null, null)
        resolver.setInitialToken("session-token")

        assertEquals("session-token", resolver.resolve(forceRefresh = false))
        assertEquals("session-token", resolver.resolve(forceRefresh = true))
    }
}
