package vn.edu.hcmute.androidchat.feature.media.call
import org.junit.Test
import org.junit.Assert.*
class Ui11GroupConsentTest {
    @Test fun unsolicitedOfferDoesNotJoinOrAcquireLocalIdentity() {
        val vm=GroupCallViewModel(dispatcher=kotlinx.coroutines.Dispatchers.Unconfined)
        vm.onIncomingSignal(null,55,"group-55",CallSignalTypes.OFFER,8,null,"synthetic SDP")
        assertEquals(GroupCallPhase.IDLE,vm.uiState.value.phase)
        assertNull(vm.uiState.value.localUserId)
        assertTrue(vm.uiState.value.participantIds.isEmpty())
    }
}
