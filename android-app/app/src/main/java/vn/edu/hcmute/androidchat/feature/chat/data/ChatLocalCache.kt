package vn.edu.hcmute.androidchat.feature.chat.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import vn.edu.hcmute.androidchat.feature.chat.model.ConversationType
import vn.edu.hcmute.androidchat.feature.chat.model.ConversationUiModel
import vn.edu.hcmute.androidchat.feature.chat.model.MessageDeliveryStatus
import vn.edu.hcmute.androidchat.feature.chat.model.MessageType
import vn.edu.hcmute.androidchat.feature.chat.model.MessageUiModel

/**
 * Local persistence contract for chat list & message history across app restarts (D09).
 */
interface ChatLocalCache {
    suspend fun saveConversations(conversations: List<ConversationUiModel>)
    suspend fun getConversations(): List<ConversationUiModel>
    suspend fun saveMessages(conversationId: Long, messages: List<MessageUiModel>)
    suspend fun getMessages(conversationId: Long): List<MessageUiModel>
    suspend fun markSendFailed(conversationId: Long, clientMessageId: String, code: String) {
        saveMessages(conversationId, getMessages(conversationId).map {
            if (it.clientMessageId == clientMessageId && it.serverId == null)
                it.copy(deliveryStatus = MessageDeliveryStatus.FAILED, sendFailureCode = code) else it
        })
    }
    suspend fun clearConversation(conversationId: Long, beforeId: Long) { saveMessages(conversationId, emptyList()) }
    suspend fun clear()
}

/**
 * SQLite-backed local cache storing conversations and messages across process restarts.
 */
class SqliteChatLocalCache(context: Context, ownerUserId: Long? = null) : ChatLocalCache {
    // Legacy unscoped cache is deliberately not read by authenticated MainActivity.
    private val dbHelper = ChatCacheDbHelper(context.applicationContext,
        ownerUserId?.let { require(it > 0); "chat_local_cache_user_$it.db" } ?: DB_NAME)

    override suspend fun saveConversations(conversations: List<ConversationUiModel>) {
        withContext(Dispatchers.IO) {
            val db = dbHelper.writableDatabase
            db.beginTransaction()
            try {
                db.delete(TABLE_CONVERSATIONS, null, null)
                for (item in conversations) {
                    val cutoff = db.rawQuery("SELECT before_id FROM history_clears WHERE conversation_id=?", arrayOf(item.id.toString())).use {
                        if (it.moveToFirst()) it.getLong(0) else -1L
                    }
                    if (cutoff >= 0 && (item.lastMessageId ?: 0) <= cutoff) continue
                    val values = ContentValues().apply {
                        put("id", item.id)
                        put("type", item.type.name)
                        put("title", item.title)
                        put("avatar_url", item.avatarUrl)
                        put("last_preview", item.lastMessagePreview)
                        put("last_message_id", item.lastMessageId)
                        put("last_time", item.lastMessageTime)
                        put("unread_count", item.unreadCount)
                        put("is_pinned", if (item.isPinned) 1 else 0)
                        put("is_online", if (item.isOnline) 1 else 0)
                        if (item.peerUserId != null) {
                            put("peer_user_id", item.peerUserId)
                        } else {
                            putNull("peer_user_id")
                        }
                        put("peer_last_seen_at", item.peerLastSeenAt)
                    }
                    db.insertWithOnConflict(
                        TABLE_CONVERSATIONS,
                        null,
                        values,
                        SQLiteDatabase.CONFLICT_REPLACE
                    )
                }
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
        }
    }

    override suspend fun getConversations(): List<ConversationUiModel> = withContext(Dispatchers.IO) {
        val db = dbHelper.readableDatabase
        val items = mutableListOf<ConversationUiModel>()
        db.rawQuery(
            "SELECT id, type, title, last_preview, last_time, unread_count, is_pinned, is_online, peer_user_id, peer_last_seen_at, last_message_id, avatar_url FROM $TABLE_CONVERSATIONS ORDER BY is_pinned DESC, id DESC",
            null
        ).use { cursor ->
            while (cursor.moveToNext()) {
                items += ConversationUiModel(
                    id = cursor.getLong(0),
                    type = ConversationType.entries.firstOrNull { it.name == cursor.getString(1) }
                        ?: ConversationType.DIRECT,
                    title = cursor.getString(2),
                    lastMessagePreview = cursor.getString(3),
                    lastMessageTime = cursor.getString(4),
                    unreadCount = cursor.getInt(5),
                    isPinned = cursor.getInt(6) == 1,
                    isOnline = cursor.getInt(7) == 1,
                    peerUserId = if (cursor.isNull(8)) null else cursor.getLong(8),
                    peerLastSeenAt = if (cursor.isNull(9)) null else cursor.getString(9),
                    avatarUrl = if (cursor.isNull(11)) null else cursor.getString(11),
                    lastMessageId = if (cursor.isNull(10)) null else cursor.getLong(10)
                )
            }
        }
        items
    }

    override suspend fun saveMessages(conversationId: Long, messages: List<MessageUiModel>) {
        withContext(Dispatchers.IO) {
            val db = dbHelper.writableDatabase
            db.beginTransaction()
            try {
                db.delete(TABLE_MESSAGES, "conversation_id = ?", arrayOf(conversationId.toString()))
                val boundary = db.rawQuery("SELECT before_id,cleared_at FROM history_clears WHERE conversation_id=?", arrayOf(conversationId.toString())).use {
                    if (it.moveToFirst()) it.getLong(0) to it.getLong(1) else -1L to 0L
                }
                val cutoff = boundary.first
                for (msg in messages.filter { it.conversationId == conversationId && (cutoff < 0 || (it.serverId != null && it.serverId > cutoff) || (it.serverId == null && runCatching { java.time.Instant.parse(it.createdAt).toEpochMilli() > boundary.second }.getOrDefault(false))) }) {
                    val values = ContentValues().apply {
                        put("client_message_id", msg.clientMessageId)
                        put("server_id", msg.serverId)
                        put("conversation_id", conversationId)
                        put("sender_id", msg.senderId)
                        put("is_from_current_user", if (msg.isFromCurrentUser) 1 else 0)
                        put("type", msg.type.name)
                        put("content", msg.content)
                        put("created_at", msg.createdAt)
                        put("delivery_status", msg.deliveryStatus.name)
                        put("send_failure_code", msg.sendFailureCode)
                        put("reply_to_id", msg.replyToId)
                        if (msg.forwardedFromId != null) {
                            put("forwarded_from_id", msg.forwardedFromId)
                        } else {
                            putNull("forwarded_from_id")
                        }
                        if (msg.mediaRef != null) {
                            put("media_ref", msg.mediaRef)
                        } else {
                            putNull("media_ref")
                        }
                        put("metadata_json", msg.metadataJson)
                        put("reaction_counts", encodeReactionCounts(msg.reactionCounts))
                        put("read_by", encodeReadBy(msg.readBy))
                        put("is_edited", if (msg.isEdited) 1 else 0)
                        put("is_recalled", if (msg.isRecalled) 1 else 0)
                    }
                    db.insertWithOnConflict(
                        TABLE_MESSAGES,
                        null,
                        values,
                        SQLiteDatabase.CONFLICT_REPLACE
                    )
                }
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
        }
    }

    override suspend fun getMessages(conversationId: Long): List<MessageUiModel> = withContext(Dispatchers.IO) {
        val db = dbHelper.readableDatabase
        val items = mutableListOf<MessageUiModel>()
        db.rawQuery(
            """
                SELECT client_message_id, server_id, conversation_id, sender_id, is_from_current_user,
                       type, content, created_at, delivery_status, reply_to_id, is_edited, is_recalled,
                       forwarded_from_id, media_ref, metadata_json, reaction_counts, read_by, send_failure_code
                FROM $TABLE_MESSAGES
                WHERE conversation_id = ?
                ORDER BY COALESCE(server_id, 9223372036854775807) ASC, rowid ASC
            """.trimIndent(),
            arrayOf(conversationId.toString())
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val clientMsgId = cursor.getString(0)
                items += MessageUiModel(
                    localId = clientMsgId,
                    serverId = if (cursor.isNull(1)) null else cursor.getLong(1),
                    clientMessageId = clientMsgId,
                    conversationId = cursor.getLong(2),
                    senderId = cursor.getLong(3),
                    isFromCurrentUser = cursor.getInt(4) == 1,
                    type = MessageType.entries.firstOrNull { it.name == cursor.getString(5) }
                        ?: MessageType.TEXT,
                    content = cursor.getString(6),
                    createdAt = cursor.getString(7),
                    deliveryStatus = MessageDeliveryStatus.entries.firstOrNull { it.name == cursor.getString(8) }
                        ?: MessageDeliveryStatus.DELIVERED,
                    replyToId = if (cursor.isNull(9)) null else cursor.getLong(9),
                    forwardedFromId = if (cursor.isNull(12)) null else cursor.getLong(12),
                    isEdited = cursor.getInt(10) == 1,
                    isRecalled = cursor.getInt(11) == 1,
                    reactionCounts = decodeReactionCounts(if (cursor.isNull(15)) null else cursor.getString(15)),
                    mediaRef = if (cursor.isNull(13)) null else cursor.getLong(13),
                    metadataJson = if (cursor.isNull(14)) null else cursor.getString(14),
                    readBy = runCatching { ChatRestParser.parseReadBy(org.json.JSONArray(cursor.getString(16).orEmpty())) }.getOrDefault(emptyList()),
                    sendFailureCode = cursor.getColumnIndex("send_failure_code").takeIf { it >= 0 }?.let { cursor.getString(it) }
                )
            }
        }
        items
    }

    override suspend fun markSendFailed(conversationId: Long, clientMessageId: String, code: String) {
        withContext(Dispatchers.IO) {
            dbHelper.writableDatabase.update(TABLE_MESSAGES, ContentValues().apply {
                put("delivery_status", MessageDeliveryStatus.FAILED.name)
                put("send_failure_code", code)
            }, "conversation_id=? AND client_message_id=? AND server_id IS NULL",
                arrayOf(conversationId.toString(), clientMessageId))
        }
    }

    override suspend fun clearConversation(conversationId: Long, beforeId: Long) = withContext(Dispatchers.IO) {
        val db = dbHelper.writableDatabase
        db.beginTransaction()
        try {
            db.execSQL("INSERT OR REPLACE INTO history_clears(conversation_id,before_id,cleared_at) VALUES (?,MAX(COALESCE((SELECT before_id FROM history_clears WHERE conversation_id=?),0),?),COALESCE((SELECT cleared_at FROM history_clears WHERE conversation_id=? AND before_id>=?),?))",
                arrayOf(conversationId, conversationId, beforeId, conversationId, beforeId, System.currentTimeMillis()))
            val clearedAt = db.rawQuery("SELECT cleared_at FROM history_clears WHERE conversation_id=?", arrayOf(conversationId.toString())).use { it.moveToFirst(); it.getLong(0) }
            db.delete(TABLE_MESSAGES, "conversation_id=? AND (server_id<=? OR (server_id IS NULL AND (julianday(created_at)-2440587.5)*86400000.0<=?))",
                arrayOf(conversationId.toString(), beforeId.toString(), clearedAt.toString()))
            db.delete(TABLE_CONVERSATIONS, "id=?", arrayOf(conversationId.toString()))
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
    }

    override suspend fun clear() {
        withContext(Dispatchers.IO) {
            val db = dbHelper.writableDatabase
            db.delete("history_clears", null, null)
            db.delete(TABLE_MESSAGES, null, null)
            db.delete(TABLE_CONVERSATIONS, null, null)
        }
    }

    private class ChatCacheDbHelper(context: Context, name: String) : SQLiteOpenHelper(context, name, null, DB_VERSION) {
        override fun onCreate(db: SQLiteDatabase) {
            db.execSQL("CREATE TABLE history_clears(conversation_id INTEGER PRIMARY KEY, before_id INTEGER NOT NULL, cleared_at INTEGER NOT NULL)")
            db.execSQL(
                """
                    CREATE TABLE $TABLE_CONVERSATIONS (
                        id INTEGER PRIMARY KEY,
                        type TEXT NOT NULL,
                        title TEXT NOT NULL,
                        last_preview TEXT,
                        last_time TEXT,
                        unread_count INTEGER NOT NULL DEFAULT 0,
                        is_pinned INTEGER NOT NULL DEFAULT 0,
                        is_online INTEGER NOT NULL DEFAULT 0,
                        peer_user_id INTEGER,
                        peer_last_seen_at TEXT,
                        last_message_id INTEGER,
                        avatar_url TEXT
                    )
                """.trimIndent()
            )
            db.execSQL(
                """
                    CREATE TABLE $TABLE_MESSAGES (
                        conversation_id INTEGER NOT NULL,
                        client_message_id TEXT NOT NULL,
                        server_id INTEGER,
                        sender_id INTEGER NOT NULL,
                        is_from_current_user INTEGER NOT NULL DEFAULT 0,
                        type TEXT NOT NULL,
                        content TEXT NOT NULL,
                        created_at TEXT NOT NULL,
                        delivery_status TEXT NOT NULL,
                        send_failure_code TEXT,
                        reply_to_id INTEGER,
                        forwarded_from_id INTEGER,
                        media_ref INTEGER,
                        metadata_json TEXT,
                        reaction_counts TEXT,
                        read_by TEXT,
                        is_edited INTEGER NOT NULL DEFAULT 0,
                        is_recalled INTEGER NOT NULL DEFAULT 0,
                        PRIMARY KEY (conversation_id, client_message_id)
                    )
                """.trimIndent()
            )
        }

        override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
            if (oldVersion < 7) db.execSQL("ALTER TABLE $TABLE_MESSAGES ADD COLUMN send_failure_code TEXT")
            if (oldVersion < 6) db.execSQL("ALTER TABLE $TABLE_CONVERSATIONS ADD COLUMN avatar_url TEXT")
            if (oldVersion < 5) db.execSQL("ALTER TABLE $TABLE_CONVERSATIONS ADD COLUMN last_message_id INTEGER")
            if (oldVersion < 5) db.execSQL("CREATE TABLE IF NOT EXISTS history_clears(conversation_id INTEGER PRIMARY KEY, before_id INTEGER NOT NULL, cleared_at INTEGER NOT NULL)")
            if (oldVersion < 4) db.execSQL("ALTER TABLE $TABLE_MESSAGES ADD COLUMN read_by TEXT")
            if (oldVersion < 2) {
                runCatching {
                    db.execSQL("ALTER TABLE $TABLE_CONVERSATIONS ADD COLUMN peer_user_id INTEGER")
                }
                runCatching {
                    db.execSQL("ALTER TABLE $TABLE_CONVERSATIONS ADD COLUMN peer_last_seen_at TEXT")
                }
            }
            if (oldVersion < 3) {
                runCatching {
                    db.execSQL("ALTER TABLE $TABLE_MESSAGES ADD COLUMN forwarded_from_id INTEGER")
                }
                runCatching {
                    db.execSQL("ALTER TABLE $TABLE_MESSAGES ADD COLUMN media_ref INTEGER")
                }
                runCatching {
                    db.execSQL("ALTER TABLE $TABLE_MESSAGES ADD COLUMN metadata_json TEXT")
                }
                runCatching {
                    db.execSQL("ALTER TABLE $TABLE_MESSAGES ADD COLUMN reaction_counts TEXT")
                }
            }
        }
    }

    private fun encodeReadBy(readers: List<vn.edu.hcmute.androidchat.feature.chat.model.MessageReadReceipt>): String = org.json.JSONArray().apply {
        readers.forEach { reader -> put(JSONObject().put("userId", reader.userId).put("readAt", reader.readAt).put("displayName", reader.displayName).put("avatarUrl", reader.avatarUrl)) }
    }.toString()

    private fun encodeReactionCounts(counts: Map<String, Int>): String? {
        if (counts.isEmpty()) return null
        val obj = JSONObject()
        counts.forEach { (emoji, count) ->
            if (count > 0) obj.put(emoji, count)
        }
        return if (obj.length() > 0) obj.toString() else null
    }

    private fun decodeReactionCounts(raw: String?): Map<String, Int> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            buildMap {
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val count = obj.optInt(key, 0)
                    if (count > 0) put(key, count)
                }
            }
        }.getOrDefault(emptyMap())
    }

    private companion object {
        const val DB_NAME = "chat_local_cache.db"
        const val DB_VERSION = 7
        const val TABLE_CONVERSATIONS = "cached_conversations"
        const val TABLE_MESSAGES = "cached_messages"
    }
}
