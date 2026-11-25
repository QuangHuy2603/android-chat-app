package vn.edu.hcmute.androidchat.core.session

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner

/** Retained across rotation, replaced atomically at the authenticated session boundary. */
class SessionViewModels : ViewModel(), ViewModelStoreOwner {
    override val viewModelStore = ViewModelStore()
    private var identity: String? = null
    var userId: Long? = null
        private set

    fun bind(sessionId: String?, authenticatedUserId: Long?): Boolean {
        val next = sessionId?.let { "$authenticatedUserId:$it" }
        if (identity == next) return false
        viewModelStore.clear() // cancels old ViewModel work before any new-account state is exposed
        identity = next
        userId = authenticatedUserId
        return true
    }

    fun <T : ViewModel> get(type: Class<T>, factory: () -> ViewModelProvider.Factory): T =
        ViewModelProvider(this, factory())[type]

    override fun onCleared() { viewModelStore.clear() }
}
