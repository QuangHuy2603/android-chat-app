package vn.edu.hcmute.androidchat.backend

import kotlinx.coroutines.runBlocking
import org.postgresql.ds.PGSimpleDataSource
import java.lang.reflect.Proxy
import java.sql.Connection
import javax.sql.DataSource
import kotlin.test.*
import vn.edu.hcmute.androidchat.backend.media.JdbcCallHistoryRepository

/** Real PostgreSQL SQL/authorization with connection-local TEMP tables, rolled back entirely. */
class PostgresCallHistoryTest {
    @Test fun participantsPagingIdentityPrivacyAndMissedAreReadCorrectly() = runBlocking<Unit> {
        val url = requireNotNull(System.getenv("QA_DB_URL"))
        require(url == "jdbc:postgresql://127.0.0.1:55484/android_chat_qa")
        val ds = PGSimpleDataSource().apply { setURL(url); user = "postgres"; password = requireNotNull(System.getenv("QA_DB_PASSWORD")) }
        ds.connection.use { connection ->
            connection.autoCommit = false
            try {
                connection.createStatement().use { q ->
                    q.execute("CREATE TEMP TABLE users (id bigint,display_name text,username text,avatar_url text,status text) ON COMMIT DROP")
                    q.execute("CREATE TEMP TABLE conversations (id bigint,name text,avatar_url text) ON COMMIT DROP")
                    q.execute("CREATE TEMP TABLE conversation_members (conversation_id bigint,user_id bigint,status text) ON COMMIT DROP")
                    q.execute("CREATE TEMP TABLE call_sessions (call_id text,caller_id bigint,callee_id bigint,conversation_id bigint,media text,mode text,state text,participant_ids jsonb,active_participant_ids jsonb,updated_at timestamptz) ON COMMIT DROP")
                    q.execute("INSERT INTO users VALUES (1,'QA Alpha','qa_alpha',null,'ACTIVE'),(2,'QA Beta','qa_beta',null,'ACTIVE'),(3,'Private outsider','qa_outside',null,'ACTIVE')")
                    q.execute("INSERT INTO conversations VALUES(10,'QA Group',null)")
                    q.execute("INSERT INTO conversation_members VALUES(10,1,'ACTIVE'),(10,2,'LEFT')")
                    q.execute("INSERT INTO call_sessions VALUES ('direct',1,2,null,'audio','DIRECT','ENDED','[1,2]','[]','2026-11-17T01:00:00Z'),('declined',2,1,null,'video','DIRECT','DECLINED','[1,2]','[]','2026-11-17T02:00:00Z'),('group',1,null,10,'audio','GROUP','ACTIVE','[1,2]','[1]','2026-11-17T03:00:00Z'),('private',3,4,null,'audio','DIRECT','ENDED','[3,4]','[]','2026-11-17T04:00:00Z')")
                }
                val nonClosing = Proxy.newProxyInstance(javaClass.classLoader, arrayOf(Connection::class.java)) { _, method, args ->
                    if(method.name == "close") null else method.invoke(connection, *(args ?: emptyArray()))
                } as Connection
                val isolated = object : DataSource by ds { override fun getConnection() = nonClosing }
                val repo = JdbcCallHistoryRepository(isolated)
                val first = repo.page(1,2,null,false)
                assertEquals(listOf("group","declined"),first.items.map { it.callId }); assertTrue(first.hasMore)
                val second = repo.page(1,2,first.nextCursor,false)
                assertEquals(listOf("direct"),second.items.map { it.callId }); assertFalse(second.hasMore)
                assertEquals("INCOMING",first.items[1].direction); assertEquals("QA Beta",first.items[1].displayName)
                assertEquals("QA Alpha",repo.detail(2,"direct")!!.displayName)
                assertEquals("QA Group",repo.detail(1,"group")!!.displayName)
                assertNull(repo.detail(2,"group")!!.displayName) // no current group-name access
                assertNull(repo.detail(3,"direct")); assertNull(repo.detail(1,"private"))
                assertEquals(listOf("private"),repo.page(3,10,null,false).items.map { it.callId })
                assertTrue(repo.page(1,10,null,true).items.isEmpty()); assertFalse(first.missedSupported)
                connection.createStatement().use { it.execute("UPDATE users SET status='DELETED' WHERE id=2") }
                assertNull(repo.detail(1,"direct")!!.displayName)
                assertFailsWith<IllegalArgumentException> { repo.page(1,0,null,false) }
            } finally { connection.rollback() }
        }
    }
}
