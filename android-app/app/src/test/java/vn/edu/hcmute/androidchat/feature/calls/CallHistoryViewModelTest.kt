package vn.edu.hcmute.androidchat.feature.calls

import androidx.lifecycle.ViewModelStore
import kotlinx.coroutines.*
import kotlinx.coroutines.test.*
import org.junit.Assert.*
import org.junit.Test
import vn.edu.hcmute.androidchat.feature.calls.history.*

@OptIn(ExperimentalCoroutinesApi::class)
class CallHistoryViewModelTest {
    private fun item(id: String, name: String = "QA Peer", username: String = "qa_peer", state: String = "ENDED") =
        CallHistoryItem(id,"audio","DIRECT",state,"INCOMING","2026-11-17T00:00:00Z",name,username)
    private class Repo : CallHistoryRepository {
        var pages = ArrayDeque<CallHistoryPage>()
        var fail = false
        var missed: Boolean? = null
        var result: CallHistoryItem? = null
        override suspend fun page(cursor: String?, missed: Boolean): CallHistoryPage {
            this.missed = missed
            if(fail) error("offline")
            return pages.removeFirstOrNull() ?: CallHistoryPage(emptyList())
        }
        override suspend fun detail(callId: String) = result ?: error("not allowed")
    }
    @Test fun pagingDeduplicatesAndSearchMatchesNamesAndUsernames() = runTest {
        val repo=Repo().apply { pages.add(CallHistoryPage(listOf(item("a","QA Alpha","alpha")),"next",true));pages.add(CallHistoryPage(listOf(item("a"),item("b","Beta","qa_beta")))) }
        val vm=CallHistoryViewModel(repo,StandardTestDispatcher(testScheduler))
        vm.load();advanceUntilIdle();vm.load(true);advanceUntilIdle()
        assertEquals(listOf("a","b"),vm.uiState.value.items.map { it.callId })
        vm.query("BETA");assertEquals(listOf("b"),vm.uiState.value.visibleItems.map { it.callId })
        vm.query("alpha");assertEquals(listOf("a"),vm.uiState.value.visibleItems.map { it.callId })
        vm.query("");assertEquals(2,vm.uiState.value.visibleItems.size)
    }
    @Test fun missedFilterIsBackendOwnedAndFailureCanRetry() = runTest {
        val repo=Repo().apply { fail=true }
        val vm=CallHistoryViewModel(repo,StandardTestDispatcher(testScheduler))
        vm.load();advanceUntilIdle();assertTrue(vm.uiState.value.error)
        repo.fail=false;vm.filter(true);advanceUntilIdle()
        assertEquals(true,repo.missed);assertTrue(vm.uiState.value.items.isEmpty());assertFalse(vm.uiState.value.missedSupported)
        assertFalse(vm.uiState.value.error)
    }
    @Test fun detailsDoNotReusePreviousRecordOnDeniedLookup() = runTest {
        val repo=Repo().apply { result=item("a") };val vm=CallHistoryViewModel(repo,StandardTestDispatcher(testScheduler))
        vm.detail("a");advanceUntilIdle();assertEquals("a",vm.uiState.value.detail!!.callId)
        repo.result=null;vm.detail("other");advanceUntilIdle();assertNull(vm.uiState.value.detail);assertTrue(vm.uiState.value.detailError)
        vm.closeDetail();assertFalse(vm.uiState.value.detailError)
    }
    @Test fun ownerClearDiscardsEvenNonCancellableLateResponse() = runTest {
        val wait=CompletableDeferred<Unit>()
        val repo=object:CallHistoryRepository {
            override suspend fun page(cursor:String?,missed:Boolean):CallHistoryPage { withContext(NonCancellable) { wait.await() };return CallHistoryPage(listOf(item("old"))) }
            override suspend fun detail(callId:String)=item(callId)
        }
        val old=CallHistoryViewModel(repo,StandardTestDispatcher(testScheduler));val store=ViewModelStore();store.put("calls",old)
        old.load();runCurrent();store.clear();wait.complete(Unit);advanceUntilIdle()
        assertTrue(old.uiState.value.items.isEmpty())
        val fresh=CallHistoryViewModel(Repo(),StandardTestDispatcher(testScheduler));assertEquals("",fresh.uiState.value.query);assertTrue(fresh.uiState.value.items.isEmpty())
    }
}
