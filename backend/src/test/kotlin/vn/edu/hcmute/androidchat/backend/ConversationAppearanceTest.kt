package vn.edu.hcmute.androidchat.backend

import com.auth0.jwt.JWT
import com.auth0.jwt.algorithms.Algorithm
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.plugins.websocket.webSocket
import io.ktor.client.request.*
import io.ktor.client.statement.bodyAsText
import io.ktor.http.*
import io.ktor.server.testing.testApplication
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.*
import vn.edu.hcmute.androidchat.backend.chat.*
import vn.edu.hcmute.androidchat.backend.common.AppConfig
import vn.edu.hcmute.androidchat.backend.common.AppJson
import java.util.UUID
import kotlin.test.*

class ConversationAppearanceTest {
    private val config = AppConfig("test", 8080, null, null, null, "appearance-test-secret", "test", "test")
    private fun token(userId: Long) = JWT.create().withIssuer(config.jwtIssuer).withAudience(config.jwtAudience)
        .withSubject(userId.toString()).withClaim("sid", UUID.randomUUID().toString()).sign(Algorithm.HMAC256(config.jwtSecret))

    @Test fun membersShareAppearanceAndReceiveRealtimeWithIncreasingRevisions() = testApplication {
        val repository = InMemoryChatRepository().apply { seedConversation(62, setOf(10, 20)) }
        application { module(config, chatRepositoryOverride = repository) }
        assertEquals(HttpStatusCode.Unauthorized, client.get("/conversations/62/appearance").status)
        assertEquals(HttpStatusCode.NotFound, client.get("/conversations/62/appearance") { bearerAuth(token(30)) }.status)
        val ws = createClient { install(WebSockets) }
        ws.webSocket("/ws/chat", request = { bearerAuth(token(20)) }) {
            for ((index, wallpaper) in listOf("pink", "soft_green", "default").withIndex()) {
                val response = client.patch("/conversations/62/appearance") {
                    bearerAuth(token(10)); contentType(ContentType.Application.Json)
                    setBody("""{"wallpaper":"$wallpaper"}""")
                }
                assertEquals(HttpStatusCode.OK, response.status)
                val value = AppJson.decodeFromString<ConversationAppearanceDto>(response.bodyAsText())
                assertEquals((index + 1).toLong(), value.revision)
                assertEquals(wallpaper, value.wallpaper)
                assertEquals(value, repository.getAppearance(20, 62))
                withTimeout(5_000) {
                    while (true) {
                        val frame = incoming.receive() as? Frame.Text ?: continue
                        val event = AppJson.parseToJsonElement(frame.readText()).jsonObject
                        if (event["type"]?.jsonPrimitive?.content == "conversation.appearance_changed") {
                            assertEquals(wallpaper, event["payload"]!!.jsonObject["wallpaper"]!!.jsonPrimitive.content)
                            assertEquals(value.revision, event["payload"]!!.jsonObject["revision"]!!.jsonPrimitive.long)
                            break
                        }
                    }
                }
            }
        }
        assertEquals(HttpStatusCode.BadRequest, client.patch("/conversations/62/appearance") {
            bearerAuth(token(10)); contentType(ContentType.Application.Json); setBody("""{"wallpaper":"arbitrary"}""")
        }.status)
        assertEquals(HttpStatusCode.NotFound, client.patch("/conversations/62/appearance") {
            bearerAuth(token(30)); contentType(ContentType.Application.Json); setBody("""{"wallpaper":"pink"}""")
        }.status)
        assertEquals("default", repository.getAppearance(10, 62)!!.wallpaper)
        assertEquals(3L, repository.getAppearance(10, 62)!!.revision)
    }
}
