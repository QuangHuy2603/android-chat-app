package vn.edu.hcmute.androidchat.feature.chat

import java.io.IOException
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.*
import org.junit.Test
import vn.edu.hcmute.androidchat.feature.auth.session.AuthTokenProvider
import vn.edu.hcmute.androidchat.feature.chat.data.ChatHttpException
import vn.edu.hcmute.androidchat.feature.chat.data.OkHttpChatApiService

class ChatAuthorizationRetryTest {
    private class Tokens : AuthTokenProvider {
        var value = "current"
        var refreshes = 0
        override suspend fun accessToken() = value
        override suspend fun refreshAfterUnauthorized(): String {
            refreshes++
            value = "refreshed"
            return value
        }
    }

    @Test fun usesCurrentTokenAndRetries401ExactlyOnce() = runBlocking {
        val tokens = Tokens()
        val headers = mutableListOf<String?>()
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            headers += chain.request().header("Authorization")
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
                .code(if (headers.size == 1) 401 else 200).message("test")
                .body("{\"items\":[]}".toResponseBody("application/json".toMediaType())).build()
        }.build()
        val api = OkHttpChatApiService(client, tokens)
        assertTrue(api.listConversations("https://example.test", "stale").isSuccess)
        assertEquals(listOf("Bearer current", "Bearer refreshed"), headers)
        assertEquals(1, tokens.refreshes)
    }

    @Test fun second401StopsAndNetworkFailuresDoNotRefresh() = runBlocking {
        val tokens = Tokens()
        var requests = 0
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            requests++
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
                .code(401).message("test").body("{}".toResponseBody()).build()
        }.build()
        val result = OkHttpChatApiService(client, tokens).listConversations("https://example.test", "stale")
        assertEquals(401, (result.exceptionOrNull() as ChatHttpException).statusCode)
        assertEquals(2, requests)
        assertEquals(1, tokens.refreshes)
        val offline = OkHttpClient.Builder().addInterceptor { throw IOException("offline") }.build()
        assertTrue(OkHttpChatApiService(offline, tokens).listConversations("https://example.test", "stale").isFailure)
        assertEquals(1, tokens.refreshes)
    }
}
