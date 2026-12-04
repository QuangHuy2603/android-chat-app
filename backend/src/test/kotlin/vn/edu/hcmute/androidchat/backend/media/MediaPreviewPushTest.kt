package vn.edu.hcmute.androidchat.backend.media

import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class MediaPreviewPushTest {
    @Test fun mediaSummaryHidesImageNamesAndExcludesSender() = runBlocking {
        var recipients = emptySet<Long>()
        var summary = ""
        val sender = object : PushNotificationSender {
            override suspend fun sendToUsers(userIds: Set<Long>, title: String, body: String, data: Map<String, String>) {
                recipients = userIds
                summary = body
            }
        }
        suspend fun push(type: String, file: String, count: Int = 1) {
            dispatchOfflinePushEvent(sender, setOf(10, 20), "message.created", buildJsonObject {
                put("id", 1); put("conversationId", 62); put("senderId", 10)
                put("senderName", "Xuân"); put("type", type); put("content", file)
                put("metadata", buildJsonObject { put("imageCount", count) })
            })
        }
        push("IMAGE", "IMG_123.jpg", 3)
        assertEquals(setOf(20L), recipients)
        assertEquals("Xuân đã gửi nhiều ảnh", summary)
        assertFalse(summary.contains("IMG_123"))
        push("VIDEO", "VID_123.mp4")
        assertEquals("Xuân đã gửi 1 video", summary)
        push("FILE", "report.pdf")
        assertEquals("report.pdf", summary)
    }
}
