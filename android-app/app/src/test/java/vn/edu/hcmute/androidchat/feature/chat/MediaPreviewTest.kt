package vn.edu.hcmute.androidchat.feature.chat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import vn.edu.hcmute.androidchat.feature.chat.data.ChatRestParser
import vn.edu.hcmute.androidchat.feature.chat.model.ChatMessageFormatter
import vn.edu.hcmute.androidchat.feature.chat.model.MessageType

class MediaPreviewTest {
    @Test fun photosAndVideosHideTechnicalNamesAndDocumentsKeepThem() {
        assertEquals("Xuân đã gửi 1 ảnh", ChatMessageFormatter.preview(MessageType.IMAGE, "IMG_123.jpg", senderName = "Xuân", language = "vi"))
        assertEquals("Xuân đã gửi nhiều ảnh", ChatMessageFormatter.preview(MessageType.IMAGE, "IMG_123.jpg", """{"imageCount":3}""", "Xuân", "vi"))
        assertEquals("Xuân sent a video", ChatMessageFormatter.preview(MessageType.VIDEO, "VID_123.mp4", senderName = "Xuân", language = "en"))
        assertEquals("report.pdf", ChatMessageFormatter.preview(MessageType.FILE, "report.pdf", language = "vi"))
    }

    @Test fun absentNamesAndMalformedMetadataHaveNaturalFallbacks() {
        assertEquals("Đã gửi 1 ảnh", ChatMessageFormatter.preview(MessageType.IMAGE, "IMG_123.jpg", "invalid", language = "vi"))
        assertFalse(ChatMessageFormatter.preview(MessageType.VIDEO, "VID_123.mp4", language = "en").contains("VID_123"))
    }

    @Test fun conversationRestPreviewUsesMediaTypeAndServerSenderName() {
        val conversation = ChatRestParser.parseConversationsPage("""{"items":[{"id":62,"type":"DIRECT","name":"Xuân","lastMessage":{"type":"IMAGE","content":"IMG_123.jpg","senderName":"Xuân","metadata":{"imageCount":3}}}]}""").items.single()
        assertFalse(conversation.lastMessagePreview.orEmpty().contains("IMG_123"))
        org.junit.Assert.assertTrue(conversation.lastMessagePreview.orEmpty().startsWith("Xuân "))
    }

    @Test fun presenceSyncUsesACompleteEnvelopeWithoutClientSelectedPeers() {
        val raw = vn.edu.hcmute.androidchat.feature.chat.data.ChatRealtimeParser.encodePresenceSync("2026-12-05T12:00:00Z")
        val frame = org.json.JSONObject(raw)
        assertEquals("presence.sync", frame.getString("type"))
        assertEquals("2026-12-05T12:00:00Z", frame.getString("timestamp"))
        assertEquals(0, frame.getJSONObject("payload").length())
    }
}
