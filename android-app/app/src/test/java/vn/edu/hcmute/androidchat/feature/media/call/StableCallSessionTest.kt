package vn.edu.hcmute.androidchat.feature.media.call

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.Assert.*
import org.junit.Test
import java.time.Instant

class StableCallSessionTest {
    @Test fun secondDirectCallAcceptsNewOfferEpochAndKeepsCallerName() {
        val vm = CallViewModel(timerDispatcher = StandardTestDispatcher())
        vm.configureLifecycle(UnusedApi(), 20)
        fun incoming(id: String) = CallSessionSnapshot(id, 10, 20, 55, CallMedia.VIDEO,
            "DIRECT", "RINGING", setOf(10, 20), setOf(10), 1, "2099-01-01T00:00:00Z", callerName = "Xuan")
        val first = incoming("first")
        vm.onSessionSnapshot(null, first)
        vm.onIncomingSignal(null, 55, "first", CallSignalTypes.OFFER, 10, "first-sdp", "epoch-1")
        vm.onSessionSnapshot(null, first.copy(state = "ENDED", revision = 2))
        vm.onSessionSnapshot(null, incoming("second"))
        vm.onIncomingSignal(null, 55, "second", CallSignalTypes.OFFER, 10, "second-sdp", "epoch-2")
        // A receiver without media consent buffers the accepted offer instead of applying SDP.
        val pending = CallViewModel::class.java.getDeclaredField("pendingOfferSdp").apply { isAccessible = true }
        assertEquals("second-sdp", pending.get(vm))
        assertEquals("Xuan", vm.uiState.value.peerName)
        vm.onSessionSnapshot(null, incoming("second").copy(state = "EXPIRED", revision = 2))
        assertEquals(CallPhase.MISSED, vm.uiState.value.phase)
        vm.onSessionSnapshot(null, incoming("second").copy(state = "ACCEPTED", revision = 3))
        assertEquals(CallPhase.MISSED, vm.uiState.value.phase)
    }

    @Test fun pendingGroupInvitationDoesNotJoinOrSendMediaSignals() {
        Dispatchers.setMain(StandardTestDispatcher())
        try {
            val sent = mutableListOf<String>()
            val vm = GroupCallViewModel(signalSender = { _, _, kind, _, _ -> sent += kind })
            vm.configureLifecycle(UnusedApi(), 20)
            vm.onSessionSnapshot(null, group(revision = 2))
            assertEquals(GroupCallPhase.RINGING, vm.uiState.value.phase)
            assertEquals(setOf(10L), vm.uiState.value.participantIds)
            assertTrue(sent.isEmpty())
            assertNull(vm.localVideoTrack.value)
            vm.onIncomingSignal(null, 55, "group-call", CallSignalTypes.OFFER, 10, 20, "SDP", "neg-1")
            assertEquals(GroupCallPhase.RINGING, vm.uiState.value.phase)
            assertTrue(sent.isEmpty())
            vm.declineIncoming()
        } finally { Dispatchers.resetMain() }
    }

    @Test fun staleRosterCannotReplaceNewerInvitationSnapshot() {
        Dispatchers.setMain(StandardTestDispatcher())
        try {
            val vm = GroupCallViewModel()
            vm.configureLifecycle(UnusedApi(), 20)
            vm.onSessionSnapshot(null, group(revision = 3).copy(activeParticipantIds = setOf(10, 30)))
            vm.onSessionSnapshot(null, group(revision = 2))
            assertEquals(3L, vm.uiState.value.revision)
            assertEquals(setOf(10L, 30L), vm.uiState.value.participantIds)
            vm.declineIncoming()
        } finally { Dispatchers.resetMain() }
    }

    @Test fun removedLocalParticipantCannotRemainJoinedAfterAuthoritativeRecovery() {
        Dispatchers.setMain(StandardTestDispatcher())
        try {
            val vm = GroupCallViewModel()
            vm.joinCall(null, 55, "group-call", 20, initialParticipants = setOf(10, 30))
            vm.configureLifecycle(UnusedApi(), 20)
            vm.onSessionSnapshot(null, group(4).copy(state = "ACTIVE", activeParticipantIds = setOf(10, 30)))
            assertEquals(GroupCallPhase.ERROR, vm.uiState.value.phase)
            assertTrue(vm.uiState.value.participantIds.isEmpty())
            assertTrue(vm.uiState.value.connectedParticipantIds.isEmpty())
            assertNull(vm.localVideoTrack.value)
        } finally { Dispatchers.resetMain() }
    }

    @Test fun sessionExpiryDoesNotExpireAcceptedCallsAndExpiredInviteIsTerminal() {
        val past = Instant.parse("2020-01-01T00:00:00Z")
        assertTrue(group(1).copy(expiresAt = past.toString()).isTerminal())
        assertFalse(group(1).copy(state = "ACTIVE", expiresAt = past.toString()).isTerminal())
        assertTrue(group(1).copy(state = "ENDED").isTerminal())
    }

    @Test fun snapshotParserKeepsAuthoritativeRosterRevisionAndDeclines() {
        val result = CallSessionSnapshot.parse("""{"callId":"c-1","callerId":10,"conversationId":55,"mode":"GROUP","media":"video","state":"ACTIVE","participantIds":[10,20,30],"activeParticipantIds":[10,30],"declinedParticipantIds":[20],"revision":7,"expiresAt":null}""")
        assertEquals(7L, result.revision)
        assertEquals(setOf(10L, 30L), result.activeParticipantIds)
        assertEquals(setOf(20L), result.declinedParticipantIds)
        assertEquals(CallMedia.VIDEO, result.media)
        assertNull(result.expiresAt)
    }

    private fun group(revision: Long) = CallSessionSnapshot("group-call", 10, null, 55, CallMedia.VIDEO,
        "GROUP", "RINGING", setOf(10, 20, 30), setOf(10), revision, "2099-01-01T00:00:00Z")

    private class UnusedApi : CallSessionApi {
        override suspend fun invite(conversationId: Long, calleeId: Long, media: CallMedia): CallSessionSnapshot = error("Not called")
        override suspend fun inviteGroup(conversationId: Long, participants: Set<Long>, media: CallMedia): CallSessionSnapshot = error("Not called")
        override suspend fun answer(callId: String): CallSessionSnapshot = error("Not called")
        override suspend fun decline(callId: String): CallSessionSnapshot = error("Not called")
        override suspend fun end(callId: String): CallSessionSnapshot = error("Not called")
        override suspend fun joinGroup(callId: String): CallSessionSnapshot = error("Not called")
        override suspend fun leaveGroup(callId: String): CallSessionSnapshot = error("Not called")
        override suspend fun declineGroup(callId: String): CallSessionSnapshot = error("Not called")
        override suspend fun get(callId: String): CallSessionSnapshot = error("Not called")
        override suspend fun active(conversationId: Long?): List<CallSessionSnapshot> = error("Not called")
    }
}
