package vn.edu.hcmute.androidchat.backend

import io.ktor.utils.io.ByteReadChannel
import kotlinx.coroutines.runBlocking
import vn.edu.hcmute.androidchat.backend.media.MediaService
import vn.edu.hcmute.androidchat.backend.media.MediaStorage
import vn.edu.hcmute.androidchat.backend.media.StoredBlob
import org.postgresql.ds.PGSimpleDataSource
import java.time.Instant
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import vn.edu.hcmute.androidchat.backend.chat.GroupOpResult
import vn.edu.hcmute.androidchat.backend.chat.MessageSendPayload
import vn.edu.hcmute.androidchat.backend.chat.PostgresChatRepository

class PostgresForwardMediaGrantTest {
    @Test
    fun forwardingCreatesOneValidatedDestinationGrantAndRejectsForgedReferences() = runBlocking {
        val url = requireNotNull(System.getenv("QA_DB_URL"))
        requireIsolatedQaDatabase(url)
        val ds = PGSimpleDataSource().apply {
            setURL(url); user = "postgres"; password = requireNotNull(System.getenv("QA_DB_PASSWORD"))
        }
        fun createUser(): Long = ds.connection.use { c ->
            val key = "qforward" + UUID.randomUUID().toString().replace("-", "").take(12)
            c.prepareStatement("INSERT INTO users(email,username,display_name,password_hash) VALUES(?,?,?,?) RETURNING id").use { q ->
                q.setString(1, "$key@example.invalid"); q.setString(2, key)
                q.setString(3, "QA forward"); q.setString(4, "not-a-login-hash")
                q.executeQuery().use { r -> r.next(); r.getLong(1) }
            }
        }
        val a = createUser(); val b = createUser(); val c = createUser()
        val repository = PostgresChatRepository(ds)
        val now = Instant.now().toString()
        val source = repository.getOrCreateDirectConversation(a, b, now)
        val destination = repository.getOrCreateDirectConversation(a, c, now)
        val mediaId = UUID.randomUUID().mostSignificantBits and Long.MAX_VALUE
        ds.connection.use { connection ->
            connection.prepareStatement("INSERT INTO media_objects(id,owner_id,conversation_id,file_name,mime_type,byte_size,upload_state,access_scope,storage_key) VALUES(?,?,?,'QA_forward.txt','text/plain',4,'READY','CONVERSATION','QA_forward_fixture')").use { q ->
                q.setLong(1, mediaId); q.setLong(2, a); q.setLong(3, source.id); q.executeUpdate()
            }
        }
        val storage = object : MediaStorage {
            override suspend fun write(source: ByteReadChannel, maxBytes: Long): StoredBlob = error("Fixture has no upload")
            override fun open(key: String) = "test".byteInputStream()
            override fun delete(blob: StoredBlob) = Unit
        }
        val media = MediaService(storage, dataSource = ds, isConversationMember = { conversation, user -> user in repository.activeMemberIds(conversation) })
        assertTrue(runCatching { media.metadata(mediaId, c) }.isFailure)
        val original = repository.saveMessage(a, MessageSendPayload(UUID.randomUUID().toString(), source.id, "FILE", "QA file", mediaId), now).created!!
        val idempotencyKey = UUID.randomUUID().toString()
        val forwarded = repository.forwardMessage(a, original.id, destination.id, idempotencyKey, now) as GroupOpResult.Ok
        val repeated = repository.forwardMessage(a, original.id, destination.id, idempotencyKey, now) as GroupOpResult.Ok
        assertEquals(forwarded.value.id, repeated.value.id)
        assertEquals(mediaId, media.metadata(mediaId, c).id)
        assertTrue(c !in repository.activeMemberIds(source.id))
        ds.connection.use { connection ->
            connection.prepareStatement("SELECT media_id,conversation_id FROM forwarded_media_grants WHERE message_id=?").use { q ->
                q.setLong(1, forwarded.value.id)
                q.executeQuery().use { result ->
                    assertTrue(result.next()); assertEquals(mediaId, result.getLong(1)); assertEquals(destination.id, result.getLong(2))
                    assertTrue(!result.next())
                }
            }
        }
        val forged = repository.saveMessage(c, MessageSendPayload(UUID.randomUUID().toString(), destination.id, "FILE", "forged", mediaId, forwardedFromId = original.id), now)
        assertEquals("VALIDATION_ERROR", forged.errorCode)
        assertTrue(repository.forwardMessage(c, original.id, destination.id, UUID.randomUUID().toString(), now) is GroupOpResult.Err)
        repository.recallMessage(a, forwarded.value.id, now)
        assertTrue(runCatching { media.metadata(mediaId, c) }.isFailure)
        val secondForward = repository.forwardMessage(a, original.id, destination.id, UUID.randomUUID().toString(), now)
        assertTrue(secondForward is GroupOpResult.Ok)
        ds.connection.use { connection ->
            connection.prepareStatement("UPDATE conversation_members SET status='REMOVED',left_at=NOW() WHERE conversation_id=? AND user_id=?").use { query ->
                query.setLong(1,destination.id); query.setLong(2,c); query.executeUpdate()
            }
        }
        assertTrue(runCatching { media.metadata(mediaId, c) }.isFailure)
    }
}
