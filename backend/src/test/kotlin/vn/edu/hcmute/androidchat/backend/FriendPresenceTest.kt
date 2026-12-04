package vn.edu.hcmute.androidchat.backend

import com.auth0.jwt.JWT
import com.auth0.jwt.algorithms.Algorithm
import io.ktor.client.plugins.websocket.WebSockets as ClientWebSockets
import io.ktor.client.plugins.websocket.webSocket
import io.ktor.client.request.bearerAuth
import io.ktor.server.application.install
import io.ktor.server.routing.routing
import io.ktor.server.testing.testApplication
import io.ktor.server.websocket.WebSockets
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.*
import vn.edu.hcmute.androidchat.backend.chat.InMemoryChatRepository
import vn.edu.hcmute.androidchat.backend.chat.registerChatWebSocketRoutes
import vn.edu.hcmute.androidchat.backend.common.AppConfig
import vn.edu.hcmute.androidchat.backend.common.AppJson
import vn.edu.hcmute.androidchat.backend.common.configureJwtAuth
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals

class FriendPresenceTest {
    @Test fun syncIncludesFriendsWithoutConversationsAndIgnoresRequestedStrangersAndBlockedPeers() = testApplication {
        val config = AppConfig("test", 8080, null, null, null, "presence-test-secret", "test", "test")
        val repository = InMemoryChatRepository()
        application {
            configureJwtAuth(config)
            install(WebSockets)
            routing {
                registerChatWebSocketRoutes(repository,
                    isBlockedBetween = { _, peer -> peer == 30L },
                    presencePeers = { setOf(20, 30) })
            }
        }
        val token = JWT.create().withIssuer(config.jwtIssuer).withAudience(config.jwtAudience)
            .withSubject("10").withClaim("sid", UUID.randomUUID().toString()).sign(Algorithm.HMAC256(config.jwtSecret))
        val ws = createClient { install(ClientWebSockets) }
        ws.webSocket("/ws/chat", request = { bearerAuth(token) }) {
            send(Frame.Text("""{"type":"presence.sync","requestId":"sync","timestamp":"2026-12-05T12:00:00Z","payload":{"userIds":[999]}}"""))
            send(Frame.Text("""{"type":"test.marker","requestId":"marker","timestamp":"2026-12-05T12:00:00Z","payload":{}}"""))
            val peers = mutableSetOf<Long>()
            withTimeout(5_000) {
                while (true) {
                    val frame = incoming.receive() as? Frame.Text ?: continue
                    val event = AppJson.parseToJsonElement(frame.readText()).jsonObject
                    if (event["requestId"]?.jsonPrimitive?.content == "marker") break
                    if (event["requestId"]?.jsonPrimitive?.content == "sync") {
                        peers += event["payload"]!!.jsonObject["userId"]!!.jsonPrimitive.long
                    }
                }
            }
            assertEquals(setOf(20L), peers)
        }
    }
}
