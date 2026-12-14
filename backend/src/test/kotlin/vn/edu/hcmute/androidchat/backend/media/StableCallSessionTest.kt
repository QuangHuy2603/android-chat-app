package vn.edu.hcmute.androidchat.backend.media

import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.UUID
import kotlinx.coroutines.runBlocking
import kotlin.test.*
import vn.edu.hcmute.androidchat.backend.chat.CallSignalPayload

class StableCallSessionTest {
    @Test fun rejoinCancelsLoneDeadlineAndDeclinedMemberCanExplicitlyFindLiveCall() = runBlocking<Unit> {
        val clock=MutableClock()
        val registry=CallSessionRegistry(areFriends = { _, _ -> true }, clock=clock,isConversationMember={_,_->true})
        val call=registry.groupInvite(1,GroupCallInviteRequest(20,listOf(2,3),"audio"))
        registry.groupJoin(2,call.callId)
        registry.groupDecline(3,call.callId)
        registry.groupLeave(2,call.callId)
        assertEquals(call.callId,registry.activeSessions(3,20).single().callId)
        assertTrue(registry.activeSessions(3).isEmpty())
        clock.instant=clock.instant.plusSeconds(10)
        assertNull(registry.groupJoin(2,call.callId).expiresAt)
        clock.instant=clock.instant.plusSeconds(30)
        assertEquals("ACTIVE",registry.getSession(1,call.callId).state)
    }

    @Test fun lastLeaveBroadcastsTerminalAndNeverReusesEmptyCall() = runBlocking<Unit> {
        val events = mutableListOf<String>()
        val registry = CallSessionRegistry(areFriends = { _, _ -> true }, isConversationMember = { _, _ -> true }, onCallEvent = { _, type, _ -> events += type })
        val first = registry.groupInvite(1, GroupCallInviteRequest(20, listOf(2), "audio"))
        assertEquals("ENDED", registry.groupLeave(1, first.callId).state)
        assertTrue("call.ended" in events)
        assertFailsWith<IllegalStateException> { registry.groupJoin(2, first.callId) }
        assertNotEquals(first.callId, registry.groupInvite(1, GroupCallInviteRequest(20, listOf(2), "audio")).callId)
    }

    @Test fun loneParticipantExpiresAfterAllInviteesDeclineOrLeave() = runBlocking<Unit> {
        val clock = MutableClock()
        val registry = CallSessionRegistry(areFriends = { _, _ -> true }, clock = clock, isConversationMember = { _, _ -> true })
        val call = registry.groupInvite(1, GroupCallInviteRequest(20, listOf(2,3), "video"))
        registry.groupJoin(2, call.callId)
        registry.groupDecline(3, call.callId)
        registry.groupLeave(2, call.callId)
        clock.instant = clock.instant.plusSeconds(19)
        assertFalse(registry.getSession(1, call.callId).state == "ENDED")
        clock.instant = clock.instant.plusSeconds(2)
        registry.expireInvitations()
        assertEquals("ENDED", registry.getSession(1, call.callId).state)
        assertTrue(registry.activeSessions(1,20).isEmpty())
    }

    @Test fun heartbeatExpiresOnlyStaleMembersAndCannotReviveTerminalCall() = runBlocking<Unit> {
        val clock = MutableClock()
        val registry = CallSessionRegistry(areFriends = { _, _ -> true }, clock = clock, isConversationMember = { _, user -> user in 1L..3L })
        val call = registry.groupInvite(1, GroupCallInviteRequest(20, listOf(2), "audio"))
        registry.groupJoin(2,call.callId)
        registry.heartbeat(1,call.callId); registry.heartbeat(2,call.callId)
        assertFailsWith<CallForbiddenException> { registry.heartbeat(3,call.callId) }
        clock.instant = clock.instant.plusSeconds(15)
        registry.heartbeat(1,call.callId)
        clock.instant = clock.instant.plusSeconds(6)
        registry.expireInvitations()
        assertEquals(listOf(1L),registry.getSession(1,call.callId).activeParticipantIds)
        clock.instant = clock.instant.plusSeconds(21)
        registry.expireInvitations()
        assertEquals("ENDED",registry.getSession(1,call.callId).state)
        assertFailsWith<IllegalStateException> { registry.heartbeat(2,call.callId) }
    }

    @Test fun recoveryRequestsRequireJoinedGroupPeersAndNewOfferEpoch() = runBlocking<Unit> {
        val registry = CallSessionRegistry(areFriends = { _, _ -> true }, isConversationMember = { _, user -> user in 1L..3L })
        val call = registry.groupInvite(1, GroupCallInviteRequest(20, listOf(2, 3), "video"), sessionId = "one")
        val request = CallSignalPayload(20, call.callId, "RENEGOTIATE", targetUserId = 1,
            negotiationId = UUID.randomUUID().toString())
        assertFalse(registry.authorizeSignal(2, request, "two"))
        registry.groupJoin(2, call.callId, sessionId = "two")
        assertTrue(registry.authorizeSignal(2, request, "two"))
        assertFalse(registry.authorizeSignal(1, request.copy(targetUserId = 2), "one"))
        assertFalse(registry.authorizeSignal(2, request.copy(targetUserId = 3), "two"))
        assertFalse(registry.authorizeSignal(2, request.copy(negotiationId = null), "two"))
        assertFalse(registry.authorizeSignal(2, request.copy(negotiationId = "invalid"), "two"))
        registry.groupLeave(2, call.callId)
        assertFalse(registry.authorizeSignal(2, request, "two"))
        registry.groupLeave(1, call.callId)
        assertFalse(registry.authorizeSignal(2, request, "two"))
        val direct = registry.invite(1, CallInviteRequest(2, conversationId = 20))
        registry.answer(2, direct.callId, accepted = true)
        assertFalse(registry.authorizeSignal(2, request.copy(callId = direct.callId)))
    }

    @Test fun groupHistoryEmitsActualTransitionsOnceAndEndsAfterLastLeave() = runBlocking<Unit> {
        val events = mutableListOf<String>()
        val registry = CallSessionRegistry(areFriends = { _, _ -> true },
            isConversationMember = { _, user -> user in 1L..3L },
            onGroupParticipation = { _, user, action -> events += "$user:$action" },
            onTerminalCall = { events += "ENDED" }
        )
        val call = registry.groupInvite(1, GroupCallInviteRequest(20, listOf(2, 3), "audio"))
        registry.groupJoin(1, call.callId)
        registry.groupJoin(2, call.callId)
        registry.groupJoin(2, call.callId)
        registry.groupLeave(2, call.callId)
        registry.groupLeave(2, call.callId)
        registry.groupLeave(1, call.callId)
        registry.retryCallCards()
        assertEquals(listOf("1:JOINED", "2:JOINED", "2:LEFT", "1:LEFT", "ENDED"), events)
    }

    private class MutableClock(var instant: Instant = Instant.parse("2026-12-04T00:00:00Z")) : Clock() {
        override fun instant(): Instant = instant
        override fun getZone(): ZoneId = ZoneOffset.UTC
        override fun withZone(zone: ZoneId): Clock = this
    }

    @Test fun groupStartReusesSessionAndJoinReturnsTheCompleteRoster() = runBlocking<Unit> {
        val registry = CallSessionRegistry(areFriends = { _, _ -> true }, isConversationMember = { conv, user -> conv == 20L && user in 1L..3L })
        val first = registry.groupInvite(1, GroupCallInviteRequest(20, listOf(2, 3), "video"))
        val simultaneous = registry.groupInvite(2, GroupCallInviteRequest(20, listOf(1, 3), "video"))
        assertEquals(first.callId, simultaneous.callId)
        assertEquals(setOf(1L, 2L), simultaneous.activeParticipantIds.toSet())
        val third = registry.groupJoin(3, first.callId)
        assertEquals(setOf(1L, 2L, 3L), third.activeParticipantIds.toSet())
        assertTrue(third.revision > simultaneous.revision)
        val repeated = registry.groupJoin(3, first.callId)
        assertEquals(third, repeated)
        assertEquals(listOf(first.callId), registry.activeSessions(3).map { it.callId })
    }

    @Test fun leavingDoesNotCreateAnotherIncomingInvitationButExplicitRejoinWorks() = runBlocking<Unit> {
        val registry = CallSessionRegistry(areFriends = { _, _ -> true }, isConversationMember = { _, user -> user in 1L..3L })
        val call = registry.groupInvite(1, GroupCallInviteRequest(20, listOf(2,3), "video"))
        registry.groupJoin(2, call.callId); registry.groupJoin(3, call.callId)
        val left = registry.groupLeave(2, call.callId)
        assertEquals(left, registry.groupLeave(2, call.callId))
        assertTrue(registry.activeSessions(2).isEmpty())
        assertEquals(call.callId, registry.activeSessions(2,20).single().callId)
        registry.groupJoin(2, call.callId)
        assertEquals(call.callId, registry.activeSessions(2).single().callId)
    }

    @Test fun invitationDoesNotAuthorizeCaptureSignalsBeforeExplicitJoin() = runBlocking<Unit> {
        val registry = CallSessionRegistry(areFriends = { _, _ -> true }, isConversationMember = { _, user -> user in 1L..3L })
        val call = registry.groupInvite(1, GroupCallInviteRequest(20, listOf(2, 3), "video"))
        val offer = CallSignalPayload(20, call.callId, "OFFER", targetUserId = 2, negotiationId = UUID.randomUUID().toString())
        assertFalse(registry.authorizeSignal(1, offer))
        registry.groupJoin(2, call.callId)
        assertTrue(registry.authorizeSignal(1, offer))
        assertFalse(registry.authorizeSignal(3, offer.copy(targetUserId = 1)))
        assertFalse(registry.authorizeSignal(1, offer.copy(signalType = "GROUP_JOIN")))
        assertFalse(registry.authorizeSignal(1, offer.copy(negotiationId = "old-invalid")))
        registry.groupLeave(2, call.callId)
        assertFalse(registry.authorizeSignal(1, offer))
    }

    @Test fun expiryAndLastLeaveReleaseBusyAccountsAndRejectOldSignals() = runBlocking<Unit> {
        val clock = MutableClock()
        val registry = CallSessionRegistry(areFriends = { _, _ -> true }, clock = clock)
        val call = registry.invite(1, CallInviteRequest(2))
        assertFailsWith<CallBusyException> { registry.invite(1, CallInviteRequest(3)) }
        clock.instant = clock.instant.plusSeconds(31)
        registry.expireInvitations()
        assertEquals("EXPIRED", registry.getSession(1, call.callId).state)
        assertTrue(registry.activeSessions(1).isEmpty())
        val group = registry.groupInvite(1, GroupCallInviteRequest(20, listOf(2, 3)))
        registry.groupJoin(2, group.callId)
        registry.groupLeave(1, group.callId)
        assertEquals(listOf(2L), registry.getSession(2, group.callId).activeParticipantIds)
        val ended = registry.groupLeave(2, group.callId)
        assertEquals("ENDED", ended.state)
        assertTrue(ended.activeParticipantIds.isEmpty())
        assertTrue(registry.activeSessions(2).isEmpty())
        assertFalse(registry.authorizeSignal(2, CallSignalPayload(20, group.callId, "ICE_CANDIDATE", targetUserId = 1)))
    }

    @Test fun membershipAndBlockPolicyApplyToJoinRecoveryAndSignals() = runBlocking<Unit> {
        val members = mutableSetOf(1L, 2L, 3L)
        var blocked = false
        val registry = CallSessionRegistry(areFriends = { _, _ -> true },
            isConversationMember = { _, user -> user in members },
            isBlockedBetween = { _, _ -> blocked }
        )
        val group = registry.groupInvite(1, GroupCallInviteRequest(20, listOf(2, 3)))
        registry.groupJoin(2, group.callId)
        members.remove(2)
        assertFailsWith<CallForbiddenException> { registry.getSession(2, group.callId) }
        assertTrue(registry.activeSessions(2).isEmpty())
        assertFalse(registry.authorizeSignal(1, CallSignalPayload(20, group.callId, "OFFER", targetUserId = 2)))
        blocked = true
        assertFailsWith<CallForbiddenException> { registry.groupJoin(3, group.callId) }
        assertEquals("ACTIVE", registry.groupLeave(2, group.callId).state)
    }

    @Test fun restartingEndsPersistedStateAndDeclineDoesNotJoinTheGroup() = runBlocking<Unit> {
        val registry = CallSessionRegistry(areFriends = { _, _ -> true })
        val group = registry.groupInvite(1, GroupCallInviteRequest(20, listOf(2, 3)))
        val declined = registry.groupDecline(2, group.callId)
        assertEquals(listOf(1L), declined.activeParticipantIds)
        assertEquals(listOf(2L), declined.declinedParticipantIds)
        assertEquals(declined, registry.groupDecline(2, group.callId))
        assertTrue(registry.activeSessions(2).isEmpty())
        registry.closeStaleSessionsOnStartup()
        assertEquals("ENDED", registry.getSession(1, group.callId).state)
        assertFailsWith<IllegalStateException> { registry.groupJoin(3, group.callId) }
    }
}
