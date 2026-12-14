package vn.edu.hcmute.androidchat.backend.media

import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.jsonPrimitive
import vn.edu.hcmute.androidchat.backend.chat.InMemoryChatRepository
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull

class CallChatEventTest {
    private class TestClock(var now: Instant = Instant.parse("2026-12-04T14:00:00Z")) : Clock() {
        override fun instant() = now
        override fun getZone(): ZoneId = ZoneOffset.UTC
        override fun withZone(zone: ZoneId): Clock = this
        fun advance(seconds: Long) { now = now.plusSeconds(seconds) }
    }

    @Test fun completedCardMeasuresMediaTimeAndRetryCannotDuplicateIt() = runBlocking {
        val clock = TestClock()
        val chat = InMemoryChatRepository()
        val conversation = chat.getOrCreateDirectConversation(1, 2, clock.instant().toString())
        var failAfterInsert = true
        var deliveries = 0
        val registry = CallSessionRegistry(areFriends = { _, _ -> true }, clock = clock, onTerminalCall = { call ->
            val payload = assertNotNull(callChatPayload(call))
            val result = chat.saveMessage(call.callerId, payload, call.endedAt!!)
            if (result.created != null) deliveries++
            if (failAfterInsert) { failAfterInsert = false; error("Simulated publication failure") }
        })
        val call = registry.invite(1, CallInviteRequest(2, "video", conversation.id))
        clock.advance(5)
        registry.answer(2, call.callId, true)
        clock.advance(4)
        registry.connected(2, call.callId)
        clock.advance(9)
        registry.end(1, call.callId)
        registry.retryCallCards()
        registry.end(2, call.callId)
        registry.retryCallCards()
        val payload = assertNotNull(callChatPayload(registry.getSession(1, call.callId)))
        assertEquals("9", payload.metadata["durationSeconds"]!!.jsonPrimitive.content)
        assertEquals("COMPLETED", payload.metadata["outcome"]!!.jsonPrimitive.content)
        assertEquals(1, deliveries)
        val callerHistory = assertNotNull(chat.listMessages(1, conversation.id)).items
        val calleeHistory = assertNotNull(chat.listMessages(2, conversation.id)).items
        assertEquals(1, callerHistory.size)
        assertEquals(callerHistory.single().id, calleeHistory.single().id)
        assertEquals("SYSTEM", callerHistory.single().type)
    }

    @Test fun unansweredExpiredAndFailedCallsNeverGainSuccessfulDuration() = runBlocking {
        val clock = TestClock()
        val cards = mutableListOf<CallSessionResponse>()
        val registry = CallSessionRegistry(areFriends = { _, _ -> true }, clock = clock, onTerminalCall = { cards += it })
        val missed = registry.invite(1, CallInviteRequest(2, "audio", 55))
        clock.advance(30)
        registry.expireInvitations()
        registry.end(1, missed.callId)
        assertEquals(listOf("MISSED"), cards.map { it.outcome })
        val failed = registry.invite(1, CallInviteRequest(2, "video", 55))
        registry.answer(2, failed.callId, true)
        assertFailsWith<CallForbiddenException> { registry.connected(3, failed.callId) }
        registry.end(1, failed.callId, reason = "FAILED")
        assertEquals("FAILED", cards.last().outcome)
        assertEquals("0", callChatPayload(cards.last())!!.metadata["durationSeconds"]!!.jsonPrimitive.content)
        val declined = registry.invite(1, CallInviteRequest(2, "audio", 55))
        registry.answer(2, declined.callId, false)
        assertEquals("DECLINED", cards.last().outcome)
        assertEquals(3, cards.size)
    }
}
