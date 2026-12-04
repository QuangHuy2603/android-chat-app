package vn.edu.hcmute.androidchat.backend.media

import java.time.Duration
import java.time.Instant
import java.util.UUID
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import vn.edu.hcmute.androidchat.backend.chat.MessageSendPayload

internal fun callChatPayload(call: CallSessionResponse): MessageSendPayload? {
    val conversationId = call.conversationId ?: return null
    val outcome = call.outcome ?: return null
    val duration = if (outcome == "COMPLETED" && call.connectedAt != null && call.endedAt != null)
        Duration.between(Instant.parse(call.connectedAt), Instant.parse(call.endedAt)).seconds.coerceAtLeast(0) else 0
    val label = if (call.mode == "GROUP") "Cuộc gọi nhóm đã kết thúc" else if (call.media == "video") "Cuộc gọi video" else "Cuộc gọi thoại"
    val content = when (outcome) {
        "COMPLETED" -> label
        "MISSED" -> "Đã nhỡ ${label.lowercase()}"
        "DECLINED" -> "Cuộc gọi bị từ chối"
        "CANCELED" -> "Cuộc gọi đã hủy"
        else -> "Gọi thất bại"
    }
    return MessageSendPayload(
        clientMessageId = UUID.nameUUIDFromBytes("call-event:${call.callId}".toByteArray(Charsets.UTF_8)).toString(),
        conversationId = conversationId, type = "SYSTEM", content = content,
        metadata = buildJsonObject {
            put("event", "call.ended"); put("callId", call.callId); put("media", call.media)
            put("mode", call.mode); put("outcome", outcome); put("durationSeconds", duration)
            put("callerId", call.callerId); call.calleeId?.let { put("calleeId", it) }
            put("startedAt", call.createdAt); call.endedAt?.let { put("endedAt", it) }
        }
    )
}
