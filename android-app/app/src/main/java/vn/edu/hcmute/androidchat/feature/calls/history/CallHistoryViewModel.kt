package vn.edu.hcmute.androidchat.feature.calls.history

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class CallHistoryState(val items: List<CallHistoryItem> = emptyList(), val loading: Boolean = false,
    val loaded: Boolean = false, val error: Boolean = false, val query: String = "", val missed: Boolean = false,
    val missedSupported: Boolean = false, val nextCursor: String? = null, val hasMore: Boolean = false,
    val detail: CallHistoryItem? = null, val detailLoading: Boolean = false, val detailError: Boolean = false) {
    val visibleItems get() = items.filter { query.isBlank() ||
        it.displayName.orEmpty().contains(query.trim(), true) || it.username.orEmpty().contains(query.trim(), true) }
}

/** Owned by SessionViewModels; clearing the authenticated owner cancels all history/detail jobs. */
class CallHistoryViewModel(private val repository: CallHistoryRepository,
    dispatcher: CoroutineDispatcher = Dispatchers.Main.immediate) : ViewModel() {
    private val scope = CoroutineScope(SupervisorJob() + dispatcher)
    private val mutable = MutableStateFlow(CallHistoryState())
    val uiState = mutable.asStateFlow()
    private var job: Job? = null
    private var detailJob: Job? = null
    fun query(value: String) { mutable.update { it.copy(query = value) } }
    fun filter(missed: Boolean) {
        if (mutable.value.missed == missed) return
        mutable.update { it.copy(missed = missed, items = emptyList(), nextCursor = null, hasMore = false) }
        load()
    }
    fun load(more: Boolean = false) {
        if (more && (mutable.value.loading || !mutable.value.hasMore)) return
        job?.cancel()
        val before = mutable.value
        job = scope.launch {
            mutable.update { it.copy(loading = true, error = false) }
            try {
                val page = repository.page(if (more) before.nextCursor else null, before.missed)
                ensureActive()
                mutable.update { it.copy(items = ((if (more) it.items else emptyList()) + page.items).distinctBy(CallHistoryItem::callId),
                    loaded = true, loading = false, nextCursor = page.nextCursor, hasMore = page.hasMore,
                    missedSupported = page.missedSupported) }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { mutable.update { it.copy(loading = false, error = true) } }
        }
    }
    fun detail(id: String) {
        detailJob?.cancel()
        mutable.update { it.copy(detail = null, detailLoading = true, detailError = false) }
        detailJob = scope.launch {
            try {
                val item = repository.detail(id); ensureActive()
                mutable.update { it.copy(detail = item, detailLoading = false) }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { mutable.update { it.copy(detailLoading = false, detailError = true) } }
        }
    }
    fun closeDetail() { detailJob?.cancel(); mutable.update { it.copy(detail = null, detailLoading = false, detailError = false) } }
    override fun onCleared() { scope.cancel() }
}
