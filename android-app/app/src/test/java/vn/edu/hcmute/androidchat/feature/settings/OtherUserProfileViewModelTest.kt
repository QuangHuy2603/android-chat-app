package vn.edu.hcmute.androidchat.feature.settings
import kotlinx.coroutines.*
import kotlinx.coroutines.test.*
import androidx.lifecycle.ViewModelStore
import org.junit.Test
import org.junit.Assert.*
import vn.edu.hcmute.androidchat.feature.auth.model.User
@OptIn(ExperimentalCoroutinesApi::class)
class OtherUserProfileViewModelTest {
 private fun profile(id:Long)=OtherProfile(User(id,null,"qa$id","QA $id"),emptyMap())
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
