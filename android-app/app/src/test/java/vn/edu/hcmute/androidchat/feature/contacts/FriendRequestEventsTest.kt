package vn.edu.hcmute.androidchat.feature.contacts

import org.junit.Assert.*
import org.junit.Test
import java.time.Instant
import vn.edu.hcmute.androidchat.feature.contacts.model.*
import vn.edu.hcmute.androidchat.feature.chat.data.ChatRealtimeParser
import vn.edu.hcmute.androidchat.feature.chat.data.ChatServerEvent

class FriendRequestEventsTest {
    @Test fun relativeTimeHandlesBoundariesInvalidAndFutureTimestamps() {
        val now = Instant.parse("2026-12-04T05:00:00Z")
        for ((seconds, expected) in listOf(
            0L to RequestAge(RequestAgeUnit.NOW), 59L to RequestAge(RequestAgeUnit.NOW),
            60L to RequestAge(RequestAgeUnit.MINUTES, 1), 300L to RequestAge(RequestAgeUnit.MINUTES, 5),
            3599L to RequestAge(RequestAgeUnit.MINUTES, 59), 3600L to RequestAge(RequestAgeUnit.HOURS, 1),
            7200L to RequestAge(RequestAgeUnit.HOURS, 2), 86400L to RequestAge(RequestAgeUnit.DAYS, 1),
            259200L to RequestAge(RequestAgeUnit.DAYS, 3), -60L to RequestAge(RequestAgeUnit.NOW)
        )) assertEquals(expected, friendRequestAge(now.minusSeconds(seconds).toString(), now))
        assertNull(friendRequestAge("bad-time", now))
        assertEquals(RequestAge(RequestAgeUnit.MINUTES, 5), friendRequestAge("2026-12-04T11:55:00+07:00", now))
    }

    @Test fun parserAcceptsLifecycleEventsAndRejectsMalformedPayloads() {
        for (type in listOf("friend_request.created", "friend_request.updated")) {
            val event = ChatRealtimeParser.decodeEvent("""{"type":"$type","payload":{"requestId":"42","actorUserId":7,"status":"PENDING","eventId":"friend-request:42:PENDING"}}""")
            assertEquals(ChatServerEvent.FriendRequestChanged("42", 7, "PENDING", "friend-request:42:PENDING"), event)
        }
        assertNull(ChatRealtimeParser.decodeEvent("""{"type":"friend_request.created","payload":{"requestId":"42"}}"""))
    }
}
