package vn.edu.hcmute.androidchat.backend

import kotlinx.coroutines.runBlocking
import java.time.Instant
import java.util.UUID
import kotlin.test.*
import vn.edu.hcmute.androidchat.backend.auth.PostgresAuthRepository
import vn.edu.hcmute.androidchat.backend.chat.PostgresChatRepository
import vn.edu.hcmute.androidchat.backend.common.AppConfig
import vn.edu.hcmute.androidchat.backend.common.DatabaseManager

class PostgresConversationAppearanceTest {
    @Test fun wallpaperSurvivesRepositoryRecreationAndPreservesOtherMetadata() = runBlocking {
        val url = requireNotNull(System.getenv("QA_DB_URL"))
        requireIsolatedQaDatabase(url)
        val config = AppConfig("test", 18080, url, "postgres", requireNotNull(System.getenv("QA_DB_PASSWORD")),
            "appearance-qa-test-secret", "test", "test")
        DatabaseManager(config).use { db ->
            db.initIfConfigured()
            val users = PostgresAuthRepository(db)
            val prefix = "appearance_" + UUID.randomUUID().toString().replace("-", "").take(10)
            fun user(suffix: String) = users.createUser("$prefix$suffix@example.invalid", "$prefix$suffix",
                "QA $suffix", "not-a-login-password", Instant.now())
            val a = user("a"); val b = user("b"); val outsider = user("c")
            val repo = PostgresChatRepository(requireNotNull(db.dataSource))
            val conversation = repo.getOrCreateDirectConversation(a.id, b.id, Instant.now().toString()).id
            db.dataSource!!.connection.use { conn ->
                conn.prepareStatement("UPDATE conversations SET metadata = metadata || '{\"qaMarker\":true}'::jsonb WHERE id = ?").use { stmt ->
                    stmt.setLong(1, conversation); stmt.executeUpdate()
                }
            }
            val saved = repo.updateAppearance(a.id, conversation, "pink")!!
            assertEquals(1L, saved.revision)
            assertEquals(saved, PostgresChatRepository(db.dataSource!!).getAppearance(b.id, conversation))
            assertNull(repo.getAppearance(outsider.id, conversation))
            assertNull(repo.updateAppearance(outsider.id, conversation, "warm"))
            assertEquals(2L, repo.updateAppearance(b.id, conversation, "default")!!.revision)
            db.dataSource!!.connection.use { conn ->
                conn.prepareStatement("SELECT metadata->>'qaMarker' FROM conversations WHERE id = ?").use { stmt ->
                    stmt.setLong(1, conversation)
                    stmt.executeQuery().use { rows -> assertTrue(rows.next()); assertEquals("true", rows.getString(1)) }
                }
            }
        }
    }
}
