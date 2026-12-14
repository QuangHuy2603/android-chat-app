package vn.edu.hcmute.androidchat.feature.chat.data

internal object MessageSendRequestId {
    fun encode(conversationId: Long, clientMessageId: String): String =
        "message:$conversationId:$clientMessageId"

    fun decode(requestId: String?): Pair<Long, String>? {
        val parts = requestId?.split(':', limit = 3) ?: return null
        if (parts.size != 3 || parts[0] != "message" || parts[2].isBlank()) return null
        val conversationId = parts[1].toLongOrNull()?.takeIf { it > 0 } ?: return null
        return conversationId to parts[2]
    }
}
