package vn.edu.hcmute.androidchat.backend.chat

import java.util.UUID
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

internal fun groupSystemPayload(conversationId: Long, action: String, actor: String, targets: String,
    role: String? = null, conversationName: String? = null): MessageSendPayload {
    val (vi, en) = when (action) {
        "CREATED" -> "$actor đã tạo nhóm" to "$actor created the group"
        "ADDED" -> "$actor đã thêm $targets vào nhóm" to "$actor added $targets to the group"
        "LEFT" -> "$actor đã rời nhóm" to "$actor left the group"
        "REMOVED" -> "$actor đã mời $targets ra khỏi nhóm" to "$actor removed $targets from the group"
        "RENAMED" -> "$actor đã đổi tên nhóm thành $conversationName" to "$actor renamed the group to $conversationName"
        else -> when (role?.uppercase()) {
            "OWNER" -> "$actor đã chuyển quyền nhóm trưởng cho $targets" to "$actor transferred group ownership to $targets"
            "ADMIN" -> "$targets đã được bổ nhiệm làm phó nhóm" to "$targets was appointed group admin"
            else -> "$targets đã được gỡ vai trò phó nhóm" to "$targets is no longer a group admin"
        }
    }
    return MessageSendPayload(UUID.randomUUID().toString(), conversationId, "SYSTEM", vi,
        metadata = buildJsonObject { put("event", "group.$action"); put("textVi", vi); put("textEn", en) })
}
