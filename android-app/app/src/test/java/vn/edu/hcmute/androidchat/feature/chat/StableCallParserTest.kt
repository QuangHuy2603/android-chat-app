package vn.edu.hcmute.androidchat.feature.chat

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import vn.edu.hcmute.androidchat.feature.chat.data.ChatRealtimeParser
import vn.edu.hcmute.androidchat.feature.chat.data.ChatServerEvent

class StableCallParserTest {
    @Test fun messageAndCallPayloadsRetainSenderNamesForNotifications() {
        val message = ChatRealtimeParser.decodeEvent("""{"type":"message.created","payload":{
            "id":1,"clientMessageId":"name-test","conversationId":62,"senderId":7,
            "senderName":"Sender name","conversationTitle":"Group name"}}""") as ChatServerEvent.MessageCreated
        assertEquals("Sender name", message.senderName)
        assertEquals("Group name", message.conversationTitle)
        val call = vn.edu.hcmute.androidchat.feature.media.call.CallSessionSnapshot.parse("""{
            "callId":"call-name","callerId":7,"callerName":"Caller name","state":"RINGING"}""")
        assertEquals("Caller name", call.callerName)
    }

    @Test fun negotiationEpochSurvivesBothSidesOfTheWire() {
        val encoded = ChatRealtimeParser.encodeCallSignal(55, "call-1", "OFFER", 20, "sdp",
            negotiationId = "epoch-1")
        val envelope = JSONObject(encoded)
        envelope.getJSONObject("payload").put("fromUserId", 10)
        val event = ChatRealtimeParser.decodeEvent(envelope.toString()) as ChatServerEvent.CallSignal
        assertEquals("epoch-1", event.negotiationId)
        assertEquals(20L, event.targetUserId)
        assertEquals("sdp", event.sdpOrCandidate)
    }

    @Test fun lifecycleEventsKeepTheFullAuthoritativeSnapshot() {
        val payload = JSONObject().put("callId", "call-1").put("mode", "GROUP")
            .put("revision", 7).put("state", "ACTIVE").put("activeParticipantIds", org.json.JSONArray(listOf(10,20,30)))
        val event = ChatRealtimeParser.decodeEvent(JSONObject().put("type", "call.group.joined")
            .put("payload", payload).toString()) as ChatServerEvent.CallSessionChanged
        assertEquals("call.group.joined", event.eventType)
        val actual = JSONObject(event.snapshotJson)
        assertEquals(7L, actual.getLong("revision"))
        assertEquals(3, actual.getJSONArray("activeParticipantIds").length())
    }
}
