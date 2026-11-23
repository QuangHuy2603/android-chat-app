package vn.edu.hcmute.androidchat.backend

import kotlinx.coroutines.runBlocking
import org.postgresql.ds.PGSimpleDataSource
import java.time.Instant
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import vn.edu.hcmute.androidchat.backend.chat.GroupOpResult
import vn.edu.hcmute.androidchat.backend.chat.PostgresChatRepository

class PostgresConversationTitleTest {
    @Test
    fun titlesAreViewerSpecificLiveAndDoNotExposeInactivePeers() = runBlocking {
        val url = requireNotNull(System.getenv("QA_DB_URL"))
        require(url == "jdbc:postgresql://127.0.0.1:55484/android_chat_qa") { "Only the isolated QA database is permitted" }
        val ds = PGSimpleDataSource().apply {
            setURL(url)
            user = "postgres"
            password = requireNotNull(System.getenv("QA_DB_PASSWORD"))
        }
        fun user(name: String): Long = ds.connection.use { c ->
            val key = "q7" + UUID.randomUUID().toString().replace("-", "").take(12)
            c.prepareStatement("INSERT INTO users(email,username,display_name,password_hash) VALUES(?,?,?,?) RETURNING id").use { q ->
                q.setString(1, "$key@example.invalid"); q.setString(2, key)
                q.setString(3, name); q.setString(4, "not-a-login-hash")
                q.executeQuery().use { r -> r.next(); r.getLong(1) }
            }
        }
        val a = user("QA Alpha")
        val b = user("QA Beta")
        val outsider = user("QA Outsider")
        val repo = PostgresChatRepository(ds)
        val now = Instant.now().toString()
        val direct = repo.getOrCreateDirectConversation(a, b, now)
        assertEquals("QA Beta", direct.name)
        assertEquals("QA Beta", repo.listConversations(a, 100).single().name)
        assertEquals("QA Alpha", repo.listConversations(b, 100).single().name)
        assertTrue(repo.listConversations(outsider, 100).isEmpty())
        val group = repo.createGroupConversation(a, "QA Group Title", listOf(b, outsider), now)
        assertEquals("QA Group Title", (group as GroupOpResult.Ok).value.name)
        ds.connection.use { c ->
            c.prepareStatement("UPDATE users SET display_name=? WHERE id=?").use { q ->
                q.setString(1, "QA Renamed"); q.setLong(2, b); q.executeUpdate()
            }
        }
        assertEquals("QA Renamed", repo.listConversations(a, 100).single { it.id == direct.id }.name)
        ds.connection.use { c ->
            c.prepareStatement("UPDATE users SET status='DELETED' WHERE id=?").use { q -> q.setLong(1, b); q.executeUpdate() }
        }
        assertNull(repo.listConversations(a, 100).single { it.id == direct.id }.name)
        assertEquals("QA Group Title", repo.listConversations(a, 100).single { it.type == "GROUP" }.name)
    }
}
