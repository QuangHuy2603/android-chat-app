package vn.edu.hcmute.androidchat.backend.media

import com.auth0.jwt.JWT
import com.auth0.jwt.algorithms.Algorithm
import io.ktor.client.request.*
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.server.routing.routing
import io.ktor.server.testing.testApplication
import java.time.Instant
import java.util.UUID
import java.util.Base64
import kotlin.test.*
import vn.edu.hcmute.androidchat.backend.common.AppConfig
import vn.edu.hcmute.androidchat.backend.module

class CallHistoryRoutesTest {
    private val config = AppConfig("test", 8080, null, null, null, "history-test-key", "history-test", "history-client")
    private fun token(id: Long) = JWT.create().withIssuer(config.jwtIssuer).withAudience(config.jwtAudience)
        .withSubject(id.toString()).withClaim("sid", UUID.randomUUID().toString())
        .withExpiresAt(Instant.now().plusSeconds(300)).sign(Algorithm.HMAC256(config.jwtSecret))

    @Test fun requiresAuthenticationAndUsesIdentityForBothReadPaths() = testApplication {
        val owners = mutableListOf<Long>()
        val repo = object : CallHistoryRepository {
            override suspend fun page(userId: Long, limit: Int, cursor: String?, missed: Boolean): CallHistoryPage {
                owners += userId
                return CallHistoryPage(emptyList())
            }
            override suspend fun detail(userId: Long, callId: String): CallHistoryItem? { owners += userId; return null }
        }
        application { module(config); routing { registerCallRoutes(CallSessionRegistry(history = repo)) } }
        assertEquals(HttpStatusCode.Unauthorized, client.get("/calls/history").status)
        assertEquals(HttpStatusCode.Unauthorized, client.get("/calls/history/private-call").status)
        assertEquals(HttpStatusCode.OK, client.get("/calls/history?userId=999") { bearerAuth(token(17)) }.status)
        assertEquals(HttpStatusCode.NotFound, client.get("/calls/history/private-call") { bearerAuth(token(18)) }.status)
        assertEquals(listOf(17L,18L), owners)
    }

    @Test fun rejectsInvalidPagingAndDoesNotInferMissed() = testApplication {
        application { module(config); routing { registerCallRoutes(CallSessionRegistry()) } }
        for(path in listOf("limit=0", "limit=101", "limit=bad", "missed=maybe", "cursor=bad", "cursor=" + Base64.getUrlEncoder().encodeToString("bad-date|id".toByteArray()))) {
            assertEquals(HttpStatusCode.BadRequest, client.get("/calls/history?$path") { bearerAuth(token(17)) }.status, path)
        }
        val response = client.get("/calls/history?missed=true") { bearerAuth(token(17)) }
        assertEquals(HttpStatusCode.OK,response.status)
        assertTrue(response.bodyAsText().contains("\"items\":[]"))
        // Defaults may be omitted by AppJson; neither a MISSED record nor invented duration is emitted.
        assertFalse(response.bodyAsText().contains("MISSED")); assertFalse(response.bodyAsText().contains("duration"))
    }
}
