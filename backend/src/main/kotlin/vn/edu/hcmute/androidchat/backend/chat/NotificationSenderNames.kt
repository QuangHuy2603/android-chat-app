package vn.edu.hcmute.androidchat.backend.chat

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

internal suspend fun withNotificationSenderName(
    type: String,
    payload: JsonElement,
    lookupName: suspend (Long) -> String?
): JsonElement {
    val obj = payload as? JsonObject ?: return payload
    val (idField, nameField) = when {
        type == "message.created" -> "senderId" to "senderName"
        type.startsWith("call.") && type != "call.signal" -> "callerId" to "callerName"
        else -> return payload
    }
    val userId = obj[idField]?.jsonPrimitive?.longOrNull ?: return payload
    val name = lookupName(userId)?.trim()?.takeIf { it.isNotEmpty() } ?: return payload
    return JsonObject(obj + (nameField to JsonPrimitive(name)))
}
