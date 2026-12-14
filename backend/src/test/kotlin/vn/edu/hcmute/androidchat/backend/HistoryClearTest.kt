package vn.edu.hcmute.androidchat.backend

import com.auth0.jwt.JWT
import com.auth0.jwt.algorithms.Algorithm
import io.ktor.client.request.*
import io.ktor.client.statement.bodyAsText
import io.ktor.http.*
import io.ktor.server.testing.testApplication
import kotlinx.coroutines.runBlocking
import java.util.UUID
import kotlin.test.*
import vn.edu.hcmute.androidchat.backend.chat.*
import vn.edu.hcmute.androidchat.backend.common.AppConfig
import vn.edu.hcmute.androidchat.backend.common.AppJson

class HistoryClearTest {
    private val now = "2026-12-10T00:00:00Z"

    @Test fun clearIsScopedToUserAndNewMessagesStartNewHistory() = runBlocking {
        val repo = InMemoryChatRepository().apply { seedConversation(62, setOf(10,20)) }
        val old = repo.saveMessage(20, MessageSendPayload(UUID.randomUUID().toString(),62,"TEXT","old secret"),now).created!!
        repo.pinMessage(20,62,old.id,now)
        assertIs<GroupOpResult.Err>(repo.clearHistory(30,62))
        val clear = assertIs<GroupOpResult.Ok<HistoryClearedPayload>>(repo.clearHistory(10,62)).value
        assertEquals(old.id,clear.clearedBeforeMessageId)
        assertTrue(repo.listMessages(10,62)!!.items.isEmpty())
        assertTrue(repo.listMessages(10,62,cursor=old.id+1)!!.items.isEmpty())
        assertTrue(repo.listConversations(10,100).isEmpty())
        assertNull(repo.getOrCreateDirectConversation(10,20,now).lastMessage)
        assertTrue(assertIs<GroupOpResult.Ok<*>>(repo.listPinnedMessages(10,62)).value.let { (it as List<*>).isEmpty() })
        assertTrue(assertIs<GroupOpResult.Ok<vn.edu.hcmute.androidchat.backend.common.CursorPage<MessageDto>>>(repo.searchMessages(10,null,"secret")).value.items.isEmpty())
        assertEquals(old.id,repo.listMessages(20,62)!!.items.single().id)
        assertEquals(old.id,repo.listConversations(20,100).single().lastMessage!!.id)
        assertEquals(clear,assertIs<GroupOpResult.Ok<HistoryClearedPayload>>(repo.clearHistory(10,62)).value)
        val fresh = repo.saveMessage(20,MessageSendPayload(UUID.randomUUID().toString(),62,"TEXT","new"),now).created!!
        assertEquals(listOf(fresh.id),repo.listMessages(10,62)!!.items.map { it.id })
        assertEquals(fresh.id,repo.listConversations(10,100).single().lastMessage!!.id)
        assertEquals(2,repo.listMessages(20,62)!!.items.size)
    }

    @Test fun routeRequiresAuthenticationAndMembershipAndReturnsBoundary() = testApplication {
        val config = AppConfig("test",8080,null,null,null,"clear-test-secret","test","test")
        fun token(id:Long)=JWT.create().withIssuer(config.jwtIssuer).withAudience(config.jwtAudience)
            .withSubject(id.toString()).withClaim("sid",UUID.randomUUID().toString()).sign(Algorithm.HMAC256(config.jwtSecret))
        val repo=InMemoryChatRepository().apply { seedConversation(62,setOf(10,20)) }
        application { module(config,chatRepositoryOverride=repo) }
        assertEquals(HttpStatusCode.Unauthorized,client.delete("/conversations/62/messages").status)
        assertEquals(HttpStatusCode.Forbidden,client.delete("/conversations/62/messages") { bearerAuth(token(30)) }.status)
        assertEquals(HttpStatusCode.BadRequest,client.delete("/conversations/no/messages") { bearerAuth(token(10)) }.status)
        val result=client.delete("/conversations/62/messages") { bearerAuth(token(10)) }
        assertEquals(HttpStatusCode.OK,result.status)
        assertEquals(HistoryClearedPayload(62,0),AppJson.decodeFromString<HistoryClearedPayload>(result.bodyAsText()))
    }
}
