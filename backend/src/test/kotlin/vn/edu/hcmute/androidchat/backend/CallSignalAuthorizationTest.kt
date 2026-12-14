package vn.edu.hcmute.androidchat.backend

import com.auth0.jwt.JWT
import com.auth0.jwt.algorithms.Algorithm
import io.ktor.client.plugins.websocket.WebSockets as ClientWebSockets
import io.ktor.client.plugins.websocket.webSocket
import io.ktor.client.plugins.websocket.DefaultClientWebSocketSession
import io.ktor.client.request.*
import io.ktor.client.statement.bodyAsText
import io.ktor.http.*
import io.ktor.server.testing.testApplication
import io.ktor.server.routing.routing
import vn.edu.hcmute.androidchat.backend.media.*
import io.ktor.websocket.*
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.*
import vn.edu.hcmute.androidchat.backend.chat.InMemoryChatRepository
import vn.edu.hcmute.androidchat.backend.common.*
import java.time.Instant
import java.util.*
import kotlin.test.*

class CallSignalAuthorizationTest {
    @Test fun validSignalingRelaysWhileMissingConversationSelfOutsiderAndBlockedAreDenied() = testApplication {
        val config=AppConfig("test",8080,null,null,null,"call-policy-unit-only","android-chat-backend","android-chat-clients")
        val auth=InMemoryAuthRepository();val now=Instant.now()
        val tokens=(1L..3L).associateWith { id ->
            auth.createUser("call$id@example.invalid","call$id","Call $id","unused",now)
            val sid=UUID.randomUUID();auth.seedActiveSession(id,sid,now)
            JWT.create().withIssuer(config.jwtIssuer).withAudience(config.jwtAudience).withSubject(id.toString())
                .withClaim("sid",sid.toString()).withExpiresAt(Date.from(now.plusSeconds(3600))).sign(Algorithm.HMAC256(config.jwtSecret))
        }
        val chats = InMemoryChatRepository()
        val calls = CallSessionRegistry(areFriends = { _, _ -> true },
            isConversationMember = { conv, user -> user in chats.activeMemberIds(conv) },
            isBlockedBetween = { first, second -> auth.isBlockedBetween(first, second) }
        )
        application {
            module(config, auth, chats, calls)
            routing { registerCallRoutes(calls) }
        }
        val direct=client.post("/conversations/direct") { bearerAuth(tokens.getValue(1));contentType(ContentType.Application.Json);setBody("""{"targetUserId":2}""") }
        assertEquals(HttpStatusCode.OK,direct.status)
        val cid=AppJson.parseToJsonElement(direct.bodyAsText()).jsonObject.getValue("id").jsonPrimitive.long
        val invitation = client.post("/calls/invite") {
            bearerAuth(tokens.getValue(1)); contentType(ContentType.Application.Json)
            setBody("""{"calleeId":2,"conversationId":$cid,"media":"audio"}""")
        }
        assertEquals(HttpStatusCode.Created, invitation.status)
        val callId = AppJson.parseToJsonElement(invitation.bodyAsText()).jsonObject["callId"]!!.jsonPrimitive.content
        assertEquals(HttpStatusCode.OK, client.post("/calls/answer") {
            bearerAuth(tokens.getValue(2)); contentType(ContentType.Application.Json); setBody("""{"callId":"$callId"}""")
        }.status)
        val ws=createClient { install(ClientWebSockets) }
        ws.webSocket("/ws/chat",request={bearerAuth(tokens.getValue(1))}) {
            event("presence");val caller=this
            send(Frame.Text(frame(999999,2,callId)));assertEquals("FORBIDDEN",event("error")["payload"]!!.jsonObject["code"]!!.jsonPrimitive.content)
            send(Frame.Text(frame(cid,1,callId)));assertEquals("FORBIDDEN",event("error")["payload"]!!.jsonObject["code"]!!.jsonPrimitive.content)
            ws.webSocket("/ws/chat",request={bearerAuth(tokens.getValue(2))}) {
                event("presence");caller.send(Frame.Text(frame(cid,2,callId)))
                val incoming=event("call.signal")["payload"]!!.jsonObject
                assertEquals(1L,incoming["fromUserId"]!!.jsonPrimitive.long)
                assertEquals("OFFER",incoming["signalType"]!!.jsonPrimitive.content)
            }
            client.post("/users/2/block") { bearerAuth(tokens.getValue(1)) }
            send(Frame.Text(frame(cid,2,callId)));assertEquals("BLOCKED",event("error")["payload"]!!.jsonObject["code"]!!.jsonPrimitive.content)
        }
        ws.webSocket("/ws/chat",request={bearerAuth(tokens.getValue(3))}) {
            event("presence");send(Frame.Text(frame(cid,2,callId)))
            assertEquals("FORBIDDEN",event("error")["payload"]!!.jsonObject["code"]!!.jsonPrimitive.content)
        }
    }
    private fun frame(cid:Long,target:Long,callId:String)="""{"type":"call.signal","requestId":"unit-call","timestamp":"${Instant.now()}","payload":{"conversationId":$cid,"callId":"$callId","signalType":"OFFER","targetUserId":$target,"sdpOrCandidate":"AUDIO"}}"""
    private suspend fun DefaultClientWebSocketSession.event(type:String):JsonObject=withTimeout(5000) {
        while(true) {
            val f=incoming.receive();if(f !is Frame.Text) continue
            val e=AppJson.parseToJsonElement(f.readText()).jsonObject
            if(e["type"]?.jsonPrimitive?.content==type)return@withTimeout e
        }
        @Suppress("UNREACHABLE_CODE") error("Missing event")
    }
}
