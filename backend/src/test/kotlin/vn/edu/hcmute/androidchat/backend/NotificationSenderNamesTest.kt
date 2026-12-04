package vn.edu.hcmute.androidchat.backend

import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import kotlin.test.*
import vn.edu.hcmute.androidchat.backend.chat.ChatSessionRegistry
import vn.edu.hcmute.androidchat.backend.chat.withNotificationSenderName
import vn.edu.hcmute.androidchat.backend.media.PushNotificationSender
import vn.edu.hcmute.androidchat.backend.media.dispatchOfflinePushEvent

class NotificationSenderNamesTest {
    @Test fun registryDecoratesBothRealtimeAndOfflinePayloadBeforePushDispatch() = runBlocking {
        val received = mutableListOf<JsonElement>()
        var pushTitle: String? = null
        var pushData = emptyMap<String, String>()
        val sender = object : PushNotificationSender {
            override suspend fun sendToUsers(userIds: Set<Long>, title: String, body: String, data: Map<String, String>) {
                pushTitle = title; pushData = data
            }
        }
        val registry = ChatSessionRegistry(
            decoratePayload = { type, payload -> withNotificationSenderName(type, payload) { "Server display name" } },
            onBroadcast = { _, _, payload -> received += payload },
            onOfflineBroadcast = { users, type, payload -> dispatchOfflinePushEvent(sender, users, type, payload) }
        )
        registry.sendEventToUsers(setOf(20), "message.created", null, buildJsonObject {
            put("id", 45); put("conversationId", 62); put("senderId", 10)
            put("senderName", "Untrusted name"); put("content", "Private message")
        })
        assertEquals("Server display name", received.single().jsonObject["senderName"]!!.jsonPrimitive.content)
        assertEquals("Server display name", pushTitle)
        assertEquals("Server display name", pushData["senderName"])
        assertFalse("Private message" in pushData.values)

        registry.sendEventToUsers(setOf(20), "call.invite", null, buildJsonObject {
            put("callId", "call-name-test"); put("callerId", 10); put("revision", 1)
        })
        assertEquals("Server display name", received.last().jsonObject["callerName"]!!.jsonPrimitive.content)
        assertEquals("Server display name", pushTitle)
        assertEquals("Server display name", pushData["callerName"])
    }

    @Test fun identityLookupFailureDoesNotPreventMessageDelivery() = runBlocking {
        var delivered: JsonElement? = null
        val original = buildJsonObject { put("senderId", 10) }
        val registry = ChatSessionRegistry(
            decoratePayload = { _, _ -> error("DB temporarily unavailable") },
            onBroadcast = { _, _, payload -> delivered = payload }
        )
        registry.sendEventToUsers(setOf(20), "message.created", null, original)
        assertEquals(original, delivered)
    }
}
