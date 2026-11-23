package vn.edu.hcmute.androidchat.backend

import com.auth0.jwt.JWT
import com.auth0.jwt.algorithms.Algorithm
import io.ktor.client.plugins.websocket.WebSockets as ClientWebSockets
import io.ktor.client.plugins.websocket.webSocket
import io.ktor.client.plugins.websocket.DefaultClientWebSocketSession
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.delete
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.testApplication
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import vn.edu.hcmute.androidchat.backend.chat.InMemoryChatRepository
import vn.edu.hcmute.androidchat.backend.common.AppConfig
import vn.edu.hcmute.androidchat.backend.common.AppJson
import java.time.Instant
import java.util.Date
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals

class BlockedDirectMessagingTest {
    private val config = AppConfig(
        env = "test",
        port = 8080,
        dbUrl = null,
        dbUser = null,
        dbPassword = null,
        jwtSecret = "block-policy-test-secret-not-for-production",
        jwtIssuer = "android-chat-backend",
        jwtAudience = "android-chat-clients"
    )

    @Test
    fun blockRejectsDirectRestAndWebSocketButKeepsGroupAndUnblockWorking() = testApplication {
        val authRepository = InMemoryAuthRepository()
        val now = Instant.now()
        authRepository.createUser("a@test.invalid", "block_a", "Block A", "unused", now)
        authRepository.createUser("b@test.invalid", "block_b", "Block B", "unused", now)
        authRepository.createUser("c@test.invalid", "block_c", "Block C", "unused", now)
        val sidA = UUID.randomUUID()
        val sidB = UUID.randomUUID()
        authRepository.seedActiveSession(1L, sidA, now)
        authRepository.seedActiveSession(2L, sidB, now)
        val tokenA = token(1L, sidA, now)
        val tokenB = token(2L, sidB, now)

        val chatRepository = InMemoryChatRepository().apply {
            seedConversation(conversationId = 501L, memberIds = setOf(1L, 2L))
            seedConversation(conversationId = 601L, memberIds = setOf(1L, 2L, 3L))
        }
        application { module(config, authRepository, chatRepository) }
        val wsClient = createClient { install(ClientWebSockets) }

        val beforeBlock = client.post("/conversations/direct") {
            header(HttpHeaders.Authorization, "Bearer $tokenA")
            contentType(ContentType.Application.Json)
            setBody("""{"targetUserId":2}""")
        }
        assertEquals(HttpStatusCode.OK, beforeBlock.status)

        var sourceMessageId = 0L
        wsClient.webSocket("/ws/chat", request = {
            header(HttpHeaders.Authorization, "Bearer $tokenB")
        }) {
            awaitEvent("presence")
            send(Frame.Text(messageFrame("source-before-block", 501L)))
            val ack = awaitEvent("message.ack")
            assertEquals("ACCEPTED", ack["payload"]?.jsonObject?.get("status")?.jsonPrimitive?.content)
            sourceMessageId = ack["payload"]?.jsonObject?.get("messageId")?.jsonPrimitive?.content?.toLong() ?: 0L
            awaitEvent("message.created")
        }

        val block = client.post("/users/2/block") {
            header(HttpHeaders.Authorization, "Bearer $tokenA")
        }
        assertEquals(HttpStatusCode.NoContent, block.status)

        val blockedDirect = client.post("/conversations/direct") {
            header(HttpHeaders.Authorization, "Bearer $tokenA")
            contentType(ContentType.Application.Json)
            setBody("""{"targetUserId":2}""")
        }
        assertEquals(HttpStatusCode.Forbidden, blockedDirect.status)
        assertEquals("BLOCKED", AppJson.parseToJsonElement(blockedDirect.bodyAsText()).jsonObject["error"]?.jsonObject?.get("code")?.jsonPrimitive?.content)

        val blockedForward = client.post("/messages/$sourceMessageId/forward") {
            header(HttpHeaders.Authorization, "Bearer $tokenB")
            contentType(ContentType.Application.Json)
            setBody("""{"targetConversationId":501,"clientMessageId":"forward-block-test"}""")
        }
        assertEquals(HttpStatusCode.Forbidden, blockedForward.status)
        assertEquals("BLOCKED", AppJson.parseToJsonElement(blockedForward.bodyAsText()).jsonObject["error"]?.jsonObject?.get("code")?.jsonPrimitive?.content)

        wsClient.webSocket("/ws/chat", request = {
            header(HttpHeaders.Authorization, "Bearer $tokenB")
        }) {
            awaitEvent("presence")
            send(Frame.Text(messageFrame("blocked-direct-1", 501L)))
            val error = awaitEvent("error")
            assertEquals("BLOCKED", error["payload"]?.jsonObject?.get("code")?.jsonPrimitive?.content)
        }

        wsClient.webSocket("/ws/chat", request = {
            header(HttpHeaders.Authorization, "Bearer $tokenA")
        }) {
            awaitEvent("presence")
            send(Frame.Text(messageFrame("blocked-direct-reverse", 501L)))
            val error = awaitEvent("error")
            assertEquals("BLOCKED", error["payload"]?.jsonObject?.get("code")?.jsonPrimitive?.content)
        }

        wsClient.webSocket("/ws/chat", request = {
            header(HttpHeaders.Authorization, "Bearer $tokenA")
        }) {
            awaitEvent("presence")
            send(Frame.Text(messageFrame("blocked-group-1", 601L)))
            val ack = awaitEvent("message.ack")
            assertEquals("ACCEPTED", ack["payload"]?.jsonObject?.get("status")?.jsonPrimitive?.content)
        }

        val unblock = client.delete("/users/2/block") {
            header(HttpHeaders.Authorization, "Bearer $tokenA")
        }
        assertEquals(HttpStatusCode.NoContent, unblock.status)

        wsClient.webSocket("/ws/chat", request = {
            header(HttpHeaders.Authorization, "Bearer $tokenB")
        }) {
            awaitEvent("presence")
            send(Frame.Text(messageFrame("unblocked-direct-1", 501L)))
            val ack = awaitEvent("message.ack")
            assertEquals("ACCEPTED", ack["payload"]?.jsonObject?.get("status")?.jsonPrimitive?.content)
        }
    }

    private fun token(userId: Long, sessionId: UUID, now: Instant): String =
        JWT.create()
            .withIssuer(config.jwtIssuer)
            .withAudience(config.jwtAudience)
            .withSubject(userId.toString())
            .withClaim("sid", sessionId.toString())
            .withIssuedAt(Date.from(now))
            .withExpiresAt(Date.from(now.plusSeconds(3600)))
            .sign(Algorithm.HMAC256(config.jwtSecret))

    private fun messageFrame(clientMessageId: String, conversationId: Long): String =
        """{"type":"message.send","requestId":"block-test","timestamp":"${Instant.now()}","payload":{"clientMessageId":"${UUID.nameUUIDFromBytes(clientMessageId.toByteArray())}","conversationId":$conversationId,"type":"TEXT","content":"test"}}"""

    private suspend fun DefaultClientWebSocketSession.awaitEvent(type: String): kotlinx.serialization.json.JsonObject {
        repeat(12) {
            val event = AppJson.parseToJsonElement((incoming.receive() as Frame.Text).readText()).jsonObject
            if (event["type"]?.jsonPrimitive?.content == type) return event
        }
        error("Did not receive WebSocket event type $type")
    }
}
