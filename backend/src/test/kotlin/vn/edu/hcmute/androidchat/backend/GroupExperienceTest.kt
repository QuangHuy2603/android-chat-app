package vn.edu.hcmute.androidchat.backend

import kotlinx.coroutines.runBlocking
import com.auth0.jwt.JWT
import com.auth0.jwt.algorithms.Algorithm
import io.ktor.client.request.*
import io.ktor.http.*
import io.ktor.server.testing.testApplication
import java.util.UUID
import kotlin.test.*
import vn.edu.hcmute.androidchat.backend.chat.*
import vn.edu.hcmute.androidchat.backend.common.AppConfig

class GroupExperienceTest {
    private val now = "2026-12-05T00:00:00Z"
    private fun repository() = InMemoryChatRepository().apply {
        seedConversation(65, setOf(10, 20, 30), rolesByUserId = mapOf(10L to "OWNER", 20L to "ADMIN"))
        seedUserProfile(20, "Xuân")
        seedUserProfile(30, "Huy")
    }

    @Test fun renameRoutePersistsSystemMessageAndRejectsOrdinaryMembers() = testApplication {
        val config = AppConfig("test", 8080, null, null, null, "group-test-secret", "test", "test")
        fun token(id: Long) = JWT.create().withIssuer(config.jwtIssuer).withAudience(config.jwtAudience)
            .withSubject(id.toString()).withClaim("sid", UUID.randomUUID().toString())
            .sign(Algorithm.HMAC256(config.jwtSecret))
        val repository = repository()
        application { module(config, chatRepositoryOverride = repository) }
        assertEquals(HttpStatusCode.Forbidden, client.patch("/conversations/65") {
            bearerAuth(token(30)); contentType(ContentType.Application.Json); setBody("""{"name":"No"}""")
        }.status)
        assertTrue(repository.listMessages(10, 65)!!.items.isEmpty())
        assertEquals(HttpStatusCode.OK, client.patch("/conversations/65") {
            bearerAuth(token(20)); contentType(ContentType.Application.Json); setBody("""{"name":"New group"}""")
        }.status)
        val event = repository.listMessages(30, 65)!!.items.single()
        assertEquals("SYSTEM", event.type)
        assertTrue(event.content.orEmpty().contains("New group"))
        assertEquals("New group", repository.listConversations(30, 100).single().name)
    }

    @Test fun renameValidatesRoleAndNameAndTransferKeepsOneOwner() = runBlocking<Unit> {
        val repository = repository()
        assertIs<GroupOpResult.Ok<*>>(repository.renameGroup(20, 65, " Nhóm mới ", now))
        assertEquals("Nhóm mới", repository.listConversations(30, 100).single().name)
        assertEquals(403, assertIs<GroupOpResult.Err>(repository.renameGroup(30, 65, "No", now)).statusCode)
        assertEquals(400, assertIs<GroupOpResult.Err>(repository.renameGroup(10, 65, " ", now)).statusCode)
        assertIs<GroupOpResult.Ok<*>>(repository.updateMemberRole(10, 65, 30, "OWNER"))
        val members = assertIs<GroupOpResult.Ok<List<ConversationMemberDto>>>(repository.listMembers(30, 65)).value
        assertEquals(listOf(30L), members.filter { it.role == "OWNER" }.map { it.userId })
        assertEquals("ADMIN", members.first { it.userId == 10L }.role)
        assertIs<GroupOpResult.Err>(repository.updateMemberRole(10, 65, 20, "OWNER"))
    }

    @Test fun readByRetainsEachReaderAndLeftActorCanHaveServerSystemHistory() = runBlocking {
        val repository = repository()
        val sent = repository.saveMessage(10, MessageSendPayload(UUID.randomUUID().toString(), 65, "TEXT", "Hello"), now).created!!
        repository.saveReceipt(20, 65, sent.id, "READ", now)
        repository.saveReceipt(30, 65, sent.id, "READ", "2026-12-05T00:00:01Z")
        repository.saveReceipt(20, 65, sent.id, "READ", now)
        val message = repository.listMessages(10, 65)!!.items.single()
        assertEquals(listOf(20L, 30L), message.readBy.map { it.userId })
        assertEquals(listOf("Xuân", "Huy"), message.readBy.map { it.displayName })
        assertIs<GroupOpResult.Ok<*>>(repository.removeMember(30, 65, 30, now))
        val payload = groupSystemPayload(65, "LEFT", "Huy", "")
        assertFalse(repository.saveMessage(30, payload, now).isMember)
        assertNotNull(repository.saveSystemMessage(30, payload, now).created)
        assertEquals("SYSTEM", repository.listMessages(10, 65)!!.items.last().type)
    }
}
