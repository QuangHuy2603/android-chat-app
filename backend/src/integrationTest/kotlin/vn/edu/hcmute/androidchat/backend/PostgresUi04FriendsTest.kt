package vn.edu.hcmute.androidchat.backend

import kotlinx.coroutines.runBlocking
import java.time.Instant
import java.util.UUID
import kotlin.test.*
import vn.edu.hcmute.androidchat.backend.auth.*
import vn.edu.hcmute.androidchat.backend.chat.PostgresChatRepository
import vn.edu.hcmute.androidchat.backend.chat.MessageSendPayload
import vn.edu.hcmute.androidchat.backend.common.AppConfig
import vn.edu.hcmute.androidchat.backend.common.DatabaseManager

class PostgresUi04FriendsTest {
    @Test fun realRepositoryUnfriendSearchPrivacyAndDirectIdempotence() = runBlocking {
        val url = requireNotNull(System.getenv("QA_DB_URL"))
        require(url == "jdbc:postgresql://127.0.0.1:55484/android_chat_qa")
        val config = AppConfig("test", 18080, url, "postgres", requireNotNull(System.getenv("QA_DB_PASSWORD")),
            "qa-integration-not-used-for-login", "test", "test")
        DatabaseManager(config).use { db ->
            db.initIfConfigured()
            val repo = PostgresAuthRepository(db)
            val now = Instant.now()
            val key = "u4_" + UUID.randomUUID().toString().replace("-", "").take(10)
            fun user(suffix: String) = repo.createUser("$key$suffix@example.invalid", "$key$suffix", "UI04 $suffix", "qa-fixture-not-login", now)
            val a = user("a"); val b = user("b"); val stranger = user("c")
            assertEquals(listOf(b.id), repo.searchUsers(b.username, null, a.id, 30).map { it.id })
            assertTrue(repo.searchUsers("%", null, a.id, 30).none { it.id == b.id })
            val request = repo.createFriendRequest(a.id, b.id, now)
            repo.transitionFriendRequest(request.id, b.id, FriendRequestAction.ACCEPT, now)
            assertEquals(listOf(b.id), repo.listFriends(a.id).map { it.id })
            assertEquals(listOf(a.id), repo.listFriends(b.id).map { it.id })
            val chats = PostgresChatRepository(requireNotNull(db.dataSource))
            val direct = chats.getOrCreateDirectConversation(a.id, b.id, now.toString())
            assertEquals(direct.id, chats.getOrCreateDirectConversation(b.id, a.id, now.toString()).id)
            val saved = chats.saveMessage(a.id, MessageSendPayload(UUID.randomUUID().toString(), direct.id, content = "UI04 synthetic history"), now.toString())
            assertNotNull(saved.created)
            assertFalse(repo.removeFriend(stranger.id, b.id))
            assertTrue(repo.areFriends(a.id, b.id))
            assertTrue(repo.removeFriend(a.id, b.id))
            assertTrue(repo.listFriends(a.id).isEmpty()); assertTrue(repo.listFriends(b.id).isEmpty())
            assertFalse(repo.isBlockedBetween(a.id, b.id))
            assertEquals(direct.id, chats.listConversations(a.id, 100).single().id)
            assertEquals(direct.id, chats.listConversations(b.id, 100).single().id)
            assertEquals("UI04 synthetic history", chats.listMessages(a.id, direct.id)?.items?.single()?.content)
            assertEquals(saved.ack.messageId, chats.listMessages(b.id, direct.id)?.items?.single()?.id)
            assertFalse(repo.removeFriend(a.id, b.id))
            // Reserved synthetic international test number, never a personal phone.
            val phone = "+1202555" + (1000 + (a.id % 8999)).toString().padStart(4, '0')
            repo.updateVerifiedPhone(b.id, phone, now)
            assertNull(repo.findDiscoverableUserByPhone(phone, a.id))
            repo.updatePhoneDiscovery(b.id, true, now)
            assertEquals(b.id, repo.findDiscoverableUserByPhone(phone, a.id)?.id)
            repo.blockUser(b.id, a.id, now)
            assertTrue(repo.searchUsers(b.username, null, a.id, 30).isEmpty())
            assertNull(repo.findDiscoverableUserByPhone(phone, a.id))
        }
    }
}
