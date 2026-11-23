package vn.edu.hcmute.androidchat.backend.media

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import java.sql.ResultSet
import java.time.Instant
import java.util.Base64
import javax.sql.DataSource

@Serializable
data class CallHistoryItem(
    val callId: String, val media: String, val mode: String, val state: String,
    val direction: String, val updatedAt: String,
    val displayName: String? = null, val username: String? = null, val avatarUrl: String? = null
)

@Serializable
data class CallHistoryPage(
    val items: List<CallHistoryItem>, val nextCursor: String? = null,
    val hasMore: Boolean = false, val missedSupported: Boolean = false
)

interface CallHistoryRepository {
    suspend fun page(userId: Long, limit: Int, cursor: String?, missed: Boolean): CallHistoryPage
    suspend fun detail(userId: Long, callId: String): CallHistoryItem?
}

internal fun decodeCallCursor(cursor: String): Pair<Instant, String> {
    require(cursor.length <= 512)
    val parts = String(Base64.getUrlDecoder().decode(cursor), Charsets.UTF_8).split('|')
    require(parts.size == 2 && parts[1].length in 1..128)
    val instant = runCatching { Instant.parse(parts[0]) }.getOrElse { throw IllegalArgumentException("Invalid cursor") }
    return instant to parts[1]
}

/** Read only. updated_at is a last-update timestamp, never presented as start time/duration. */
class JdbcCallHistoryRepository(private val dataSource: DataSource?) : CallHistoryRepository {
    private val selection = """
        SELECT c.call_id, c.media, c.mode, c.state, c.updated_at,
          CASE WHEN c.caller_id = ? THEN 'OUTGOING' ELSE 'INCOMING' END AS direction,
          CASE WHEN c.mode = 'GROUP' THEN g.name ELSE u.display_name END AS display_name,
          CASE WHEN c.mode = 'GROUP' THEN NULL ELSE u.username END AS username,
          CASE WHEN c.mode = 'GROUP' THEN g.avatar_url ELSE u.avatar_url END AS avatar_url
        FROM call_sessions c
        LEFT JOIN users u ON u.id = CASE WHEN c.caller_id = ? THEN c.callee_id ELSE c.caller_id END
          AND u.status = 'ACTIVE'
        LEFT JOIN conversations g ON c.mode = 'GROUP' AND g.id = c.conversation_id
          AND EXISTS (SELECT 1 FROM conversation_members m WHERE m.conversation_id=g.id AND m.user_id=? AND m.status='ACTIVE')
        WHERE (c.caller_id=? OR c.callee_id=? OR c.participant_ids @> ?::jsonb OR c.active_participant_ids @> ?::jsonb)
    """.trimIndent()

    override suspend fun page(userId: Long, limit: Int, cursor: String?, missed: Boolean): CallHistoryPage {
        require(userId > 0 && limit in 1..100)
        val boundary = cursor?.let(::decodeCallCursor)
        // Existing state machine has no MISSED event/state; do not reinterpret ENDED/DECLINED/RINGING.
        if (missed) return CallHistoryPage(emptyList())
        val ds = dataSource ?: return CallHistoryPage(emptyList())
        return withContext(Dispatchers.IO) {
            ds.connection.use { connection ->
                val sql = selection + (if (boundary != null) " AND (c.updated_at,c.call_id) < (?,?)" else "") +
                    " ORDER BY c.updated_at DESC,c.call_id DESC LIMIT ?"
                connection.prepareStatement(sql).use { stmt ->
                    bindOwner(stmt, userId)
                    var index = 8
                    if (boundary != null) {
                        stmt.setObject(index++, java.time.OffsetDateTime.ofInstant(boundary.first, java.time.ZoneOffset.UTC))
                        stmt.setString(index++, boundary.second)
                    }
                    stmt.setInt(index, limit + 1)
                    val rows = stmt.executeQuery().use { rs -> buildList { while (rs.next()) add(rs.item()) } }
                    val items = rows.take(limit)
                    val more = rows.size > limit
                    val next = if (more) items.last().let {
                        Base64.getUrlEncoder().withoutPadding().encodeToString("${it.updatedAt}|${it.callId}".toByteArray())
                    } else null
                    CallHistoryPage(items, next, more)
                }
            }
        }
    }

    override suspend fun detail(userId: Long, callId: String): CallHistoryItem? {
        require(userId > 0 && callId.length in 1..128)
        val ds = dataSource ?: return null
        return withContext(Dispatchers.IO) {
            ds.connection.use { connection ->
                connection.prepareStatement(selection + " AND c.call_id=?").use { stmt ->
                    bindOwner(stmt, userId); stmt.setString(8, callId)
                    stmt.executeQuery().use { rs -> if (rs.next()) rs.item() else null }
                }
            }
        }
    }

    private fun bindOwner(stmt: java.sql.PreparedStatement, id: Long) {
        (1..5).forEach { stmt.setLong(it, id) }
        stmt.setString(6, "[$id]"); stmt.setString(7, "[$id]")
    }

    private fun ResultSet.item() = CallHistoryItem(
        getString("call_id"), getString("media"), getString("mode"), getString("state"),
        getString("direction"), getTimestamp("updated_at").toInstant().toString(),
        getString("display_name"), getString("username"), getString("avatar_url")
    )
}
