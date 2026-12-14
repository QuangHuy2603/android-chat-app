package vn.edu.hcmute.androidchat.feature.chat.model

enum class ConversationType {
    DIRECT,
    GROUP
}

enum class MessageType {
    TEXT,
    IMAGE,
    VIDEO,
    AUDIO,
    FILE,
    VOICE,
    STICKER,
    LOCATION,
    SYSTEM
}

enum class MessageDeliveryStatus {
    SENDING,
    ACCEPTED,
    DELIVERED,
    READ,
    FAILED
}

enum class WsConnectionState {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    RECONNECTING
}

data class ConversationUiModel(
    val id: Long,
    val type: ConversationType,
    val title: String,
    val lastMessagePreview: String?,
    val lastMessageTime: String?,
    val unreadCount: Int = 0,
    val isPinned: Boolean = false,
    val isOnline: Boolean = false,
    val peerUserId: Long? = null,
    val peerLastSeenAt: String? = null,
    val avatarUrl:String?=null,
    val lastMessageId:Long?=null
)

data class MessageUiModel(
    val localId: String,
    val serverId: Long? = null,
    val clientMessageId: String,
    val conversationId: Long,
    val senderId: Long,
    val isFromCurrentUser: Boolean,
    val type: MessageType = MessageType.TEXT,
    val content: String,
    val createdAt: String,
    val deliveryStatus: MessageDeliveryStatus = MessageDeliveryStatus.SENDING,
    val replyToId: Long? = null,
    val forwardedFromId: Long? = null,
    val isEdited: Boolean = false,
    val isRecalled: Boolean = false,
    val reactionCounts: Map<String, Int> = emptyMap(),
    val mediaRef: Long? = null,
    val metadataJson: String? = null,
    val myReactions: Set<String> = emptySet(),
    val readBy: List<MessageReadReceipt> = emptyList(),
    val sendFailureCode: String? = null
)

data class MessageReadReceipt(val userId: Long, val readAt: String, val displayName: String? = null, val avatarUrl: String? = null)

data class ChatListUiState(
    val isOpeningDirect: Boolean = false,
    val directOpenError: String? = null,
    val isLoading: Boolean = false,
    val conversations: List<ConversationUiModel> = emptyList(),
    val searchQuery: String = "",
    val connectionState: WsConnectionState = WsConnectionState.DISCONNECTED,
    val errorMessage: String? = null,
    val searchMessageResults: List<MessageUiModel> = emptyList()
) {
    val visibleConversations: List<ConversationUiModel>
        get() {
            val query = searchQuery.trim()
            val filtered = if (query.isEmpty()) {
                conversations
            } else {
                conversations.filter { it.title.contains(query, ignoreCase = true) }
            }
            return filtered.sortedByDescending { it.isPinned }
        }
}

enum class ChatRoomNotice { PINNED, UNPINNED, WALLPAPER_FAILED }

data class ConversationAppearance(val conversationId: Long, val wallpaper: String, val revision: Long)

data class ChatRoomUiState(
    val conversationId: Long = 0L,
    val conversationTitle: String = "",
    val isGroup: Boolean = false,
    val isLoading: Boolean = false,
    val isLoadingOlder: Boolean = false,
    val initialHistoryLoaded: Boolean = false,
    val hasMoreHistory: Boolean = false,
    val nextHistoryCursor: String? = null,
    val messages: List<MessageUiModel> = emptyList(),
    val draftText: String = "",
    val replyingToMessage: MessageUiModel? = null,
    val editingMessage: MessageUiModel? = null,
    val searchQuery: String = "",
    val searchResults: List<MessageUiModel> = emptyList(),
    val searchNextCursor: String? = null,
    val hasMoreSearch: Boolean = false,
    val isSearching: Boolean = false,
    val navigationTargetMessageId: Long? = null,
    val pinnedMessageIds: List<Long> = emptyList(),
    val wallpaper: String = "default",
    val appearanceRevision: Long = -1,
    val isUpdatingAppearance: Boolean = false,
    val notice: ChatRoomNotice? = null,
    val noticeSequence: Long = 0,
    val firstVisibleMessageIndex: Int = 0,
    val firstVisibleMessageOffset: Int = 0,
    val typingUserNames: List<String> = emptyList(),
    val peerUserId: Long? = null,
    val isPeerOnline: Boolean = false,
    val peerLastSeenAt: String? = null,
    val connectionState: WsConnectionState = WsConnectionState.DISCONNECTED,
    val errorMessage: String? = null,
    val memberNamesByUserId: Map<Long, String> = emptyMap(),
    val avatarUrl: String? = null,
    val activeGroupCall: vn.edu.hcmute.androidchat.feature.media.call.CallSessionSnapshot? = null
)

object ChatMessageFormatter {
    fun preview(
        type: MessageType,
        content: String?,
        metadataJson: String? = null,
        senderName: String? = null,
        language: String = java.util.Locale.getDefault().language
    ): String {
        val vi = language == "vi"
        if (type == MessageType.SYSTEM) return runCatching {
            org.json.JSONObject(metadataJson.orEmpty()).optString(if (vi) "textVi" else "textEn").takeIf { it.isNotBlank() } ?: sanitizePreview(content)
        }.getOrElse { sanitizePreview(content) }
        val count = runCatching { org.json.JSONObject(metadataJson.orEmpty()).optInt("imageCount", 1) }.getOrDefault(1)
        val action = when (type) {
            MessageType.IMAGE -> if (vi) {
                if (count > 1) "đã gửi nhiều ảnh" else "đã gửi 1 ảnh"
            } else if (count > 1) "sent multiple photos" else "sent a photo"
            MessageType.VIDEO -> if (vi) "đã gửi 1 video" else "sent a video"
            else -> return sanitizePreview(content)
        }
        val sender = senderName?.trim()?.takeIf { it.isNotBlank() && it != "null" }
        return if (sender != null) "$sender $action" else action.replaceFirstChar { it.titlecase() }
    }

    private val MEDIA_TAG_REGEX = Regex("""\s*\[media:\d+\]""")
    private val HASH_MEDIA_TAG_REGEX = Regex("""\s*#\d+""")
    private val VOICE_LEGACY_MMSS_REGEX = Regex("""^(Tin nhắn thoại\s*)\(0:(\d{2})\)(.*)$""")

    /** Formats duration in seconds (e.g. "2s") under one minute, or "m:ss" for 60s+. */
    fun formatDurationShort(durationMs: Long): String {
        val totalSeconds = (durationMs / 1_000L).coerceAtLeast(0L)
        return if (totalSeconds < 60L) {
            "${totalSeconds}s"
        } else {
            "%d:%02d".format(totalSeconds / 60L, totalSeconds % 60L)
        }
    }

    /** Strips internal media reference markers and normalizes legacy voice "0:XX" durations. */
    fun sanitizePreview(content: String?): String {
        val cleaned = content
            .orEmpty()
            .replace(MEDIA_TAG_REGEX, "")
            .trim()
        val withoutVoiceHash = if (cleaned.startsWith("Tin nhắn thoại")) {
            cleaned.replace(HASH_MEDIA_TAG_REGEX, "").trim()
        } else {
            cleaned
        }
        val legacyMatch = VOICE_LEGACY_MMSS_REGEX.matchEntire(withoutVoiceHash)
        return if (legacyMatch != null) {
            val seconds = legacyMatch.groupValues[2].toLongOrNull() ?: 0L
            "${legacyMatch.groupValues[1]}(${seconds}s)${legacyMatch.groupValues[3]}".trim()
        } else {
            withoutVoiceHash
        }
    }
}
