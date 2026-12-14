package vn.edu.hcmute.androidchat.feature.media.call

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.Assert.*
import org.junit.Test
import java.time.Instant
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.UnconfinedTestDispatcher

class StableCallSessionTest {
    @Test fun roomEntryAndReconnectResolveActiveGroupCallFromRest() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            var live=true
            val api=object : UnusedApi() {
                override suspend fun active(conversationId:Long?) = if(live) listOf(group(3).copy(state="ACTIVE",activeParticipantIds=setOf(10,20))) else emptyList()
            }
            val room=vn.edu.hcmute.androidchat.feature.chat.viewmodel.ChatRoomViewModel(calls=api)
            room.openConversation(55,"Group",isGroup=true)
            runCurrent()
            assertEquals("group-call",room.uiState.value.activeGroupCall!!.callId)
            room.clearActiveConversation()
            live=false
            room.openConversation(55,"Group",isGroup=true)
            runCurrent()
            assertNull(room.uiState.value.activeGroupCall)
        } finally { Dispatchers.resetMain() }
    }

    @Test fun automaticPeerRecoveryKeepsHealthyPeerAndBoundsRetries() = runTest {
        val vm=GroupCallViewModel(dispatcher=StandardTestDispatcher(testScheduler))
        vm.joinCall(null,55,"group-call",20,initialParticipants=setOf(10,30))
        vm.configureLifecycle(UnusedApi(),20)
        vm.onPeerConnected(30,100)
        val targets=mutableListOf<Long?>()
        vm.attachNegotiationSignaling { _, _, kind, target, _, _ ->
            assertEquals(CallSignalTypes.RENEGOTIATE,kind)
            targets += target
        }
        repeat(4) { vm.onPeerTimedOut(10); runCurrent() }
        assertEquals(listOf(10L,10L,10L),targets)
        assertEquals(setOf(30L),vm.uiState.value.connectedParticipantIds)
        assertEquals(GroupCallPhase.JOINED,vm.uiState.value.phase)
        vm.retryPeer(10); runCurrent()
        assertEquals(4,targets.size)
        vm.leaveCall(); runCurrent()
    }

    @Test fun latePeerConnectionClearsOnlyRecoveredParticipantAndKeepsCallJoined() = runTest {
        val vm=GroupCallViewModel(dispatcher=StandardTestDispatcher(testScheduler))
        vm.joinCall(null,55,"group-call",20,initialParticipants=setOf(10,30))
        vm.configureLifecycle(UnusedApi(),20)
        vm.onPeerTimedOut(10);vm.onPeerTimedOut(30)
        assertEquals(setOf(10L,30L),vm.uiState.value.peerFailures.keys)
        vm.onPeerConnected(10,100)
        assertEquals(setOf(30L),vm.uiState.value.peerFailures.keys)
        assertEquals(GroupCallPhase.JOINED,vm.uiState.value.phase)
        vm.onPeerConnected(30,200)
        assertTrue(vm.uiState.value.peerFailures.isEmpty())
        assertEquals(setOf(10L,30L),vm.uiState.value.connectedParticipantIds)
        vm.leaveCall();runCurrent()
        vm.onPeerTimedOut(10)
        assertTrue(vm.uiState.value.peerFailures.isEmpty())
    }

    @Test fun higherIdRecoveryRequestsRemoteOfferWithoutLeavingMembership() = runTest {
        val api = object : UnusedApi() {
            override suspend fun get(callId: String) = group(3).copy(state = "ACTIVE", activeParticipantIds = setOf(10, 20))
            override suspend fun leaveGroup(callId: String) = group(4)
        }
        val vm = GroupCallViewModel(dispatcher = StandardTestDispatcher(testScheduler))
        vm.joinCall(null, 55, "group-call", 20)
        vm.configureLifecycle(api, 20)
        val requests = mutableListOf<Pair<Long?, String?>>()
        vm.attachNegotiationSignaling { conv, call, kind, target, payload, epoch ->
            assertEquals(55L, conv)
            assertEquals("group-call", call)
            assertEquals(CallSignalTypes.RENEGOTIATE, kind)
            assertNull(payload)
            requests += target to epoch
        }
        vm.reconnectCall(); runCurrent()
        assertEquals(GroupCallPhase.JOINED, vm.uiState.value.phase)
        assertEquals(10L, requests.single().first)
        java.util.UUID.fromString(requests.single().second)
        vm.leaveCall(); runCurrent()
    }

    @Test fun leavingDuringPendingRejoinCompensatesLateServerMembership() = runTest {
        val joinReply = CompletableDeferred<Unit>()
        val operations = mutableListOf<String>()
        var active = false
        val api = object : UnusedApi() {
            override suspend fun get(callId: String) = group(3).copy(state = "ACTIVE", activeParticipantIds = setOf(10))
            override suspend fun joinGroup(callId: String): CallSessionSnapshot {
                operations += "join-start"
                joinReply.await()
                active = true
                operations += "join-done"
                return group(4).copy(state = "ACTIVE", activeParticipantIds = setOf(10, 20))
            }
            override suspend fun leaveGroup(callId: String): CallSessionSnapshot {
                active = false
                operations += "leave"
                return group(5)
            }
        }
        val vm = GroupCallViewModel(dispatcher = StandardTestDispatcher(testScheduler))
        vm.joinCall(null, 55, "group-call", 20)
        vm.configureLifecycle(api, 20)
        vm.reconnectCall(); runCurrent()
        assertEquals(listOf("join-start"), operations)
        vm.leaveCall(); runCurrent()
        assertEquals(GroupCallPhase.LEFT, vm.uiState.value.phase)
        assertEquals(listOf("join-start"), operations)
        joinReply.complete(Unit); runCurrent()
        assertFalse(active)
        assertEquals(listOf("join-start", "join-done", "leave", "leave"), operations)
        assertEquals(GroupCallPhase.LEFT, vm.uiState.value.phase)
        assertTrue(vm.uiState.value.participantIds.isEmpty())
    }

    @Test fun groupReconnectStaysOnScreenAndRebuildsWithinTheSameMembership() = runTest {
        val reply = CompletableDeferred<CallSessionSnapshot>()
        var leaves = 0
        var gets = 0
        val api = object : UnusedApi() {
            override suspend fun get(callId: String): CallSessionSnapshot { gets++; return reply.await() }
            override suspend fun leaveGroup(callId: String): CallSessionSnapshot { leaves++; return group(4) }
        }
        val vm = GroupCallViewModel(dispatcher = StandardTestDispatcher(testScheduler))
        vm.joinCall(null, 55, "group-call", 20)
        vm.configureLifecycle(api, 20)
        val phases = mutableListOf<GroupCallPhase>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect { phases += it.phase } }
        vm.reconnectCall(); vm.reconnectCall()
        runCurrent()
        assertEquals(1, gets)
        assertEquals(GroupCallPhase.RECONNECTING, vm.uiState.value.phase)
        assertFalse(phases.contains(GroupCallPhase.LEFT))
        reply.complete(group(3).copy(state = "ACTIVE", activeParticipantIds = setOf(20)))
        runCurrent()
        assertEquals(GroupCallPhase.JOINED, vm.uiState.value.phase)
        assertEquals("group-call", vm.uiState.value.callId)
        assertEquals(0, leaves)
        assertFalse(phases.contains(GroupCallPhase.LEFT))
        vm.leaveCall(); runCurrent()
    }

    @Test fun leavingDuringGroupRecoveryCannotBeUndoneByTheReply() = runTest {
        val reply = CompletableDeferred<CallSessionSnapshot>()
        val api = object : UnusedApi() {
            override suspend fun get(callId: String) = kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) { reply.await() }
            override suspend fun leaveGroup(callId: String) = group(4)
        }
        val vm = GroupCallViewModel(dispatcher = StandardTestDispatcher(testScheduler))
        vm.joinCall(null, 55, "group-call", 20)
        vm.configureLifecycle(api, 20)
        vm.reconnectCall(); runCurrent()
        vm.leaveCall()
        reply.complete(group(3).copy(state = "ACTIVE", activeParticipantIds = setOf(20)))
        runCurrent()
        assertEquals(GroupCallPhase.LEFT, vm.uiState.value.phase)
        assertTrue(vm.uiState.value.participantIds.isEmpty())
    }

    @Test fun failedGroupRecoveryCanBeRetriedWithoutLeavingTheCall() = runTest {
        var attempts = 0
        val api = object : UnusedApi() {
            override suspend fun get(callId: String): CallSessionSnapshot {
                if (++attempts == 1) throw java.io.IOException("offline")
                return group(3).copy(state = "ACTIVE", activeParticipantIds = setOf(20))
            }
            override suspend fun leaveGroup(callId: String) = group(4)
        }
        val vm = GroupCallViewModel(dispatcher = StandardTestDispatcher(testScheduler))
        vm.joinCall(null, 55, "group-call", 20)
        vm.configureLifecycle(api, 20)
        vm.reconnectCall(); runCurrent()
        assertEquals(GroupCallPhase.ERROR, vm.uiState.value.phase)
        vm.reconnectCall(); runCurrent()
        assertEquals(GroupCallPhase.JOINED, vm.uiState.value.phase)
        assertEquals(2, attempts)
        vm.leaveCall(); runCurrent()
    }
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

    private open class UnusedApi : CallSessionApi {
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
