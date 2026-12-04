package vn.edu.hcmute.androidchat.backend.media

import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.*

class FriendRequestPushTest {
    @Test fun pushesEachTransitionOnlyToOfflineNonActorWithStableEventId() = runBlocking {
        val sent = mutableListOf<Pair<Set<Long>, Map<String, String>>>()
        val sender = object : PushNotificationSender {
            override suspend fun sendToUsers(userIds: Set<Long>, title: String, body: String, data: Map<String, String>) {
                sent += userIds to data
            }
        }
        for (status in listOf("PENDING", "ACCEPTED", "REJECTED", "CANCELED")) {
            val type = if (status == "PENDING") "friend_request.created" else "friend_request.updated"
            val payload = buildJsonObject {
                put("requestId", "15"); put("status", status); put("actorUserId", 10)
            }
            sent.clear()
            dispatchOfflinePushEvent(sender, emptySet(), type, payload)
            assertTrue(sent.isEmpty())
            dispatchOfflinePushEvent(sender, setOf(10), type, payload)
            assertTrue(sent.isEmpty())
            dispatchOfflinePushEvent(sender, setOf(10, 20), type, payload)
            assertEquals(1, sent.size)
            assertEquals(setOf(20L), sent.single().first)
            assertEquals("friend-request:15:$status", sent.single().second["eventId"])
            assertEquals("20", sent.single().second["recipientUserId"])
            assertEquals(status, sent.single().second["status"])
        }
    }
}
