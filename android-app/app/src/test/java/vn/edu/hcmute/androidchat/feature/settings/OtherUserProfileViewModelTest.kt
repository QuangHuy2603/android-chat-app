package vn.edu.hcmute.androidchat.feature.settings
import kotlinx.coroutines.*
import kotlinx.coroutines.test.*
import androidx.lifecycle.ViewModelStore
import org.junit.Test
import org.junit.Assert.*
import vn.edu.hcmute.androidchat.feature.auth.model.User
@OptIn(ExperimentalCoroutinesApi::class)
class OtherUserProfileViewModelTest {
 @Test fun temporaryCallKeepsProfileAndRetryContextButClosingProfileClearsIt()=runTest {
  val vm=OtherUserProfileViewModel(OtherProfileRepository {profile(it)},StandardTestDispatcher(testScheduler))
  vm.open(2,1,"qr-proof",friendRequestAllowed=false);advanceUntilIdle()
  vm.onScreenDeparture(forCall=true)
  assertEquals(2L,vm.state.value.peerId)
  assertEquals(2L,vm.state.value.profile!!.user.id)
  assertEquals("qr-proof",vm.state.value.discoveryToken)
  assertFalse(vm.state.value.friendRequestAllowed)
  vm.open(vm.state.value.peerId!!,1,vm.state.value.discoveryToken,vm.state.value.friendRequestAllowed)
  advanceUntilIdle();assertFalse(vm.state.value.failed)
  vm.onScreenDeparture(forCall=false)
  assertNull(vm.state.value.peerId);assertNull(vm.state.value.profile);assertNull(vm.state.value.discoveryToken)
 }
 private fun profile(id:Long)=OtherProfile(User(id,null,"qa$id","QA $id"),emptyMap())
 @Test fun discoveryProofSurvivesFetchButIsClearedWhenSwitchingProfiles()=runTest {
  val vm=OtherUserProfileViewModel(OtherProfileRepository {profile(it)},StandardTestDispatcher(testScheduler))
  vm.open(2,1,"signed-qr-proof",friendRequestAllowed=false)
  advanceUntilIdle()
  assertEquals("signed-qr-proof",vm.state.value.discoveryToken)
  assertFalse(vm.state.value.friendRequestAllowed)
  vm.open(3,1);advanceUntilIdle()
  assertNull(vm.state.value.discoveryToken);assertTrue(vm.state.value.friendRequestAllowed)
  vm.clear();assertNull(vm.state.value.discoveryToken)
 }
 @Test fun ownerInvalidAndFailureNeverFallbackToAnotherProfile()=runTest {
  var calls=0
  val vm=OtherUserProfileViewModel(OtherProfileRepository { calls++;profile(it) },StandardTestDispatcher(testScheduler))
  vm.open(1,1);advanceUntilIdle();assertEquals(0,calls);assertTrue(vm.state.value.failed)
  vm.open(2,1);advanceUntilIdle();assertEquals(2L,vm.state.value.profile!!.user.id)
  vm.open(0,1);assertNull(vm.state.value.profile)
  val denied=OtherUserProfileViewModel(OtherProfileRepository {error("denied")},StandardTestDispatcher(testScheduler))
  denied.open(2,1);advanceUntilIdle();assertTrue(denied.state.value.failed);assertNull(denied.state.value.profile)
 }
 @Test fun lateResponsesCannotReplaceNewPeerOrSurviveSessionClear()=runTest {
  val gate=CompletableDeferred<Unit>()
  val vm=OtherUserProfileViewModel(OtherProfileRepository { id -> if(id==2L) withContext(NonCancellable){gate.await()};profile(id) },StandardTestDispatcher(testScheduler))
  vm.open(2,1);runCurrent();vm.open(3,1);runCurrent();assertEquals(3L,vm.state.value.profile!!.user.id)
  gate.complete(Unit);advanceUntilIdle();assertEquals(3L,vm.state.value.profile!!.user.id)
  val store=ViewModelStore();store.put("profile",vm);store.clear();assertNull(vm.state.value.profile)
 }
}
