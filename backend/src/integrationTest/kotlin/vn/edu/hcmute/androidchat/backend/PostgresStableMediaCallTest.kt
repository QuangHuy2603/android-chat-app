package vn.edu.hcmute.androidchat.backend

import java.nio.file.Files
import java.time.Instant
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.postgresql.ds.PGSimpleDataSource
import kotlin.test.*
import vn.edu.hcmute.androidchat.backend.auth.PostgresAuthRepository
import vn.edu.hcmute.androidchat.backend.chat.*
import vn.edu.hcmute.androidchat.backend.common.*
import vn.edu.hcmute.androidchat.backend.media.*

class PostgresStableMediaCallTest {
    @Test fun forwardedGrantsRequireMatchingMessageAndCurrentDestinationMembership() = runBlocking<Unit> {
        withQa { db ->
            val ds = requireNotNull(db.dataSource)
            val auth = PostgresAuthRepository(db)
            val marker = UUID.randomUUID().toString().replace("-", "").take(12)
            val users = (1..3).map { auth.createUser("$marker-$it@example.invalid", "s$marker$it", "Synthetic QA $it", "not-login", Instant.now()) }
            val chat = PostgresChatRepository(ds)
            val a = users[0].id; val b = users[1].id; val c = users[2].id
            val source = chat.getOrCreateDirectConversation(a, b, Instant.now().toString())
            val destination = chat.getOrCreateDirectConversation(a, c, Instant.now().toString())
            val storageRoot = Files.createTempDirectory("stable-forward-auth-")
            try {
                val media = MediaService(LocalMediaStorage(storageRoot), dataSource = ds, isConversationMember = { conv, user -> user in chat.activeMemberIds(conv) })
                val meta = media.publish(a, StoredBlob("synthetic-no-bytes", 1) to ("synthetic.txt" to "text/plain"), source.id)
                assertFalse(media.authorized(meta, c))
                val message = chat.saveMessage(a, MessageSendPayload(UUID.randomUUID().toString(), source.id, type = "FILE", mediaRef = meta.id), Instant.now().toString()).created!!
                val forwarded = (chat.forwardMessage(a, message.id, destination.id, UUID.randomUUID().toString(), Instant.now().toString()) as GroupOpResult.Ok).value
                assertTrue(media.authorized(meta, c))
                ds.connection.use { conn -> conn.prepareStatement("UPDATE conversation_members SET status='LEFT',left_at=NOW() WHERE conversation_id=? AND user_id=?").use { q ->
                    q.setLong(1, destination.id); q.setLong(2, c); q.executeUpdate()
                } }
                assertFalse(media.authorized(meta, c))
                ds.connection.use { conn -> conn.prepareStatement("UPDATE conversation_members SET status='ACTIVE',left_at=NULL WHERE conversation_id=? AND user_id=?").use { q ->
                    q.setLong(1, destination.id); q.setLong(2, c); q.executeUpdate()
                } }
                assertTrue(media.authorized(meta, c))
                chat.recallMessage(a, forwarded.id, Instant.now().toString())
                assertFalse(media.authorized(meta, c))
                assertTrue(media.authorized(meta, b))
            } finally {
                ds.connection.use { conn ->
                    conn.prepareStatement("DELETE FROM conversations WHERE id IN (?,?)").use { q -> q.setLong(1, source.id); q.setLong(2, destination.id); q.executeUpdate() }
                    conn.prepareStatement("DELETE FROM media_objects WHERE owner_id=?").use { q -> q.setLong(1, a); q.executeUpdate() }
                    for (user in users) conn.prepareStatement("DELETE FROM users WHERE id=?").use { q -> q.setLong(1, user.id); q.executeUpdate() }
                }
                Files.deleteIfExists(storageRoot)
            }
        }
    }

    @Test fun durableCallRosterBindingsAndBusyReservationSurviveRegistryRecreation() = runBlocking<Unit> {
        withQa { db ->
            val ds = requireNotNull(db.dataSource)
            val auth = PostgresAuthRepository(db)
            val marker = UUID.randomUUID().toString().replace("-", "").take(12)
            val users = (1..3).map { auth.createUser("$marker-$it@example.invalid", "c$marker$it", "Synthetic call $it", "not-login", Instant.now()) }
            val chat = PostgresChatRepository(ds)
            val group = (chat.createGroupConversation(users[0].id, "Synthetic stable group", users.drop(1).map { it.id }, Instant.now().toString()) as GroupOpResult.Ok).value
            val registry = CallSessionRegistry(dataSource = ds, isConversationMember = { conv, user -> user in chat.activeMemberIds(conv) })
            var callId: String? = null
            try {
                val started = registry.groupInvite(users[0].id, GroupCallInviteRequest(group.id, users.drop(1).map { it.id }, "video"), "session-a")
                callId = started.callId
                registry.groupJoin(users[1].id, callId, "session-b")
                registry.groupJoin(users[2].id, callId, "session-c")
                val restored = CallSessionRegistry(dataSource = ds, isConversationMember = { conv, user -> user in chat.activeMemberIds(conv) })
                assertEquals(users.map { it.id }.toSet(), restored.getSession(users[0].id, callId).activeParticipantIds.toSet())
                val offer = CallSignalPayload(group.id, callId, "OFFER", targetUserId = users[1].id, negotiationId = UUID.randomUUID().toString())
                assertTrue(restored.authorizeSignal(users[0].id, offer, "session-a"))
                assertFalse(restored.authorizeSignal(users[0].id, offer, "other-session"))
                assertFailsWith<IllegalStateException> { restored.invite(users[0].id, CallInviteRequest(users[1].id)) }
                restored.groupLeave(users[1].id, callId, "session-b")
                assertFalse(restored.authorizeSignal(users[0].id, offer, "session-a"))
                restored.groupLeave(users[2].id, callId, "session-c")
                assertEquals("ENDED", restored.groupLeave(users[0].id, callId, "session-a").state)
                assertTrue(restored.activeSessions(users[0].id).isEmpty())
            } finally {
                ds.connection.use { conn ->
                    if (callId != null) conn.prepareStatement("DELETE FROM call_sessions WHERE call_id=?").use { q -> q.setString(1, callId); q.executeUpdate() }
                    conn.prepareStatement("DELETE FROM conversations WHERE id=?").use { q -> q.setLong(1, group.id); q.executeUpdate() }
                    for (user in users) conn.prepareStatement("DELETE FROM users WHERE id=?").use { q -> q.setLong(1, user.id); q.executeUpdate() }
                }
            }
        }
    }

    private suspend fun withQa(block: suspend (DatabaseManager) -> Unit) {
        val url = requireNotNull(System.getenv("QA_DB_URL"))
        require(url in setOf("jdbc:postgresql://127.0.0.1:25484/android_chat_qa", "jdbc:postgresql://127.0.0.1:55484/android_chat_qa"))
        val config = AppConfig("test", 18080, url, "postgres", requireNotNull(System.getenv("QA_DB_PASSWORD")), "synthetic-stable-test", "test", "test")
        DatabaseManager(config).use { db -> db.initIfConfigured(); block(db) }
    }
}
