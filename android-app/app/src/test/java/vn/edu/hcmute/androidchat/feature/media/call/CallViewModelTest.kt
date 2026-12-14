package vn.edu.hcmute.androidchat.feature.media.call

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CallViewModelTest {
    @Test fun remoteCameraStateResetsBetweenCallsAndDoesNotAffectAudioCalls() {
        val vm = CallViewModel(timerDispatcher = StandardTestDispatcher())
        vm.startOutgoing(8, CallMedia.VIDEO, "video-one")
        vm.markConnected()
        vm.onRemoteCameraChanged(false)
        assertEquals(false, vm.uiState.value.remoteCameraEnabled)
        assertEquals(CallPhase.CONNECTED, vm.uiState.value.phase)
        vm.onRemoteCameraChanged(true)
        assertTrue(vm.uiState.value.remoteCameraEnabled)
        vm.onRemoteCameraChanged(false)
        vm.end()
        vm.showIncoming("video-two", 9, CallMedia.VIDEO)
        assertTrue(vm.uiState.value.remoteCameraEnabled)
        vm.end()
        vm.startOutgoing(8, CallMedia.AUDIO, "audio")
        vm.markConnected(); vm.onRemoteCameraChanged(false)
        assertTrue(vm.uiState.value.remoteCameraEnabled)
        vm.end()
    }
    @Test fun permissionsRequireAudioAndCameraForVideoAndDuplicateInviteCannotReplaceActiveCall() {
        assertTrue(callPermissionsSatisfied(CallMedia.AUDIO,true,false))
        org.junit.Assert.assertFalse(callPermissionsSatisfied(CallMedia.VIDEO,true,false))
        org.junit.Assert.assertFalse(callPermissionsSatisfied(CallMedia.AUDIO,false,true))
        val vm=CallViewModel(timerDispatcher = StandardTestDispatcher());vm.startOutgoing(8,CallMedia.AUDIO,"first",55)
        vm.startOutgoing(9,CallMedia.VIDEO,"second",56)
        assertEquals("first",vm.uiState.value.callId)
        vm.onIncomingSignal(null,55,"first",CallSignalTypes.ACCEPT,8,null)
        assertEquals(CallPhase.CONNECTING,vm.uiState.value.phase)
        vm.onIncomingSignal(null,55,"first",CallSignalTypes.ANSWER,8,"synthetic")
        assertEquals(CallPhase.CONNECTING,vm.uiState.value.phase)
        vm.onIncomingSignal(null,55,"first",CallSignalTypes.INVITE,8,"AUDIO")
        assertEquals(CallPhase.CONNECTING,vm.uiState.value.phase)
        vm.onIncomingSignal(null,56,"other",CallSignalTypes.END,9,null)
        assertEquals(CallPhase.CONNECTING,vm.uiState.value.phase)
        vm.onSignalingFailure("Forbidden");assertEquals(CallPhase.ERROR,vm.uiState.value.phase)
        assertTrue(vm.isAvailableForCall)
    }

    @Test
    fun incomingCallCanBeAcceptedAndEnded() {
        val viewModel = CallViewModel(timerDispatcher = StandardTestDispatcher())
        viewModel.showIncoming("call-1", 8L, CallMedia.AUDIO)
        assertEquals(CallPhase.INCOMING_RINGING, viewModel.uiState.value.phase)

        viewModel.acceptIncoming()
        assertEquals(CallPhase.CONNECTING, viewModel.uiState.value.phase)
        viewModel.markConnected() // Native connected callback, distinct from accepting signaling.
        assertEquals(CallPhase.CONNECTED, viewModel.uiState.value.phase)
        viewModel.toggleMicrophone()
        assertEquals(true, viewModel.uiState.value.microphoneMuted)
        viewModel.end()
        assertEquals(CallPhase.ENDED, viewModel.uiState.value.phase)
    }

    @Test
    fun outgoingVideoCallControlsCamera() {
        val viewModel = CallViewModel(timerDispatcher = StandardTestDispatcher())
        viewModel.startOutgoing(8L, CallMedia.VIDEO, "call-2")
        viewModel.markConnected()
        viewModel.toggleCamera()
        assertEquals(CallPhase.CONNECTED, viewModel.uiState.value.phase)
        assertEquals(false, viewModel.uiState.value.cameraEnabled)
        viewModel.onTransportLost()
        assertEquals(CallPhase.RECONNECTING, viewModel.uiState.value.phase)
        viewModel.markConnected()
        assertEquals(CallPhase.CONNECTED, viewModel.uiState.value.phase)
    }

    @Test
    fun ringingCallTimesOutAsMissedAndCanStartAnotherCall() {
        val viewModel = CallViewModel(timerDispatcher = StandardTestDispatcher())
        viewModel.startOutgoing(8L, CallMedia.AUDIO, "call-timeout")
        viewModel.onTimeout()

        assertEquals(CallPhase.MISSED, viewModel.uiState.value.phase)
        assertEquals("Người nhận không bắt máy", viewModel.uiState.value.error)
        assertTrue(viewModel.isAvailableForCall)
        viewModel.showIncoming("next-call", 9, CallMedia.AUDIO)
        viewModel.onTimeout()
        assertEquals(CallPhase.MISSED, viewModel.uiState.value.phase)
        assertEquals(null, viewModel.uiState.value.error)
    }

    @Test
    fun incomingSignalsDriveStateAndSignalingCallbacksWithoutNativeWebRtc() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val sentSignals = mutableListOf<Triple<String, String, Long?>>()
        val viewModel = CallViewModel(
            signalSender = { _, callId, signalType, targetUserId, _ ->
                sentSignals.add(Triple(callId, signalType, targetUserId))
            },
            timerDispatcher = dispatcher
        )

        viewModel.onIncomingSignal(
            context = null,
            conversationId = 55L,
            callId = "call-rtc-1",
            signalType = CallSignalTypes.INVITE,
            fromUserId = 12L,
            sdpOrCandidate = "VIDEO"
        )
        assertEquals(CallPhase.INCOMING_RINGING, viewModel.uiState.value.phase)
        assertEquals(CallMedia.VIDEO, viewModel.uiState.value.media)
        assertEquals(12L, viewModel.uiState.value.peerId)

        viewModel.acceptIncoming()
        assertEquals(0L,viewModel.uiState.value.elapsedSeconds)
        viewModel.markConnected()
        runCurrent()
        advanceTimeBy(3_100L)
        assertTrue(viewModel.uiState.value.elapsedSeconds >= 3L)

        viewModel.toggleSpeaker()
        assertEquals(true, viewModel.uiState.value.speakerEnabled)

        viewModel.end()
        assertEquals(CallPhase.ENDED, viewModel.uiState.value.phase)
        assertEquals(listOf(Triple("call-rtc-1", CallSignalTypes.END, 12L)), sentSignals)
    }

    @Test
    fun declineIncomingSendsDeclineSignal() {
        val sentSignals = mutableListOf<String>()
        val viewModel = CallViewModel(
            signalSender = { _, _, signalType, _, _ -> sentSignals.add(signalType) },
            timerDispatcher = StandardTestDispatcher()
        )
        viewModel.showIncoming("call-decline", 9L, CallMedia.AUDIO, conversationId = 33L)
        viewModel.declineIncoming()

        assertEquals(CallPhase.DECLINED, viewModel.uiState.value.phase)
        assertEquals(listOf(CallSignalTypes.DECLINE), sentSignals)
    }
}
