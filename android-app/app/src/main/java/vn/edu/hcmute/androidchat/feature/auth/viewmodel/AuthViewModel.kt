package vn.edu.hcmute.androidchat.feature.auth.viewmodel

import android.app.Application
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import vn.edu.hcmute.androidchat.BuildConfig
import vn.edu.hcmute.androidchat.R
import vn.edu.hcmute.androidchat.feature.auth.data.AuthRepository
import vn.edu.hcmute.androidchat.feature.auth.data.AuthSessionStore
import vn.edu.hcmute.androidchat.feature.auth.data.SessionEvents
import vn.edu.hcmute.androidchat.feature.auth.data.SessionStore
import vn.edu.hcmute.androidchat.feature.auth.data.StoredAuthSession
import vn.edu.hcmute.androidchat.feature.auth.data.authHttpClient

class AuthViewModel(
    private val repository: AuthRepository,
    private val sessionStore: SessionStore,
    private val sessionEvents: SessionEvents,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : ViewModel() {

    // Used by AuthViewModelFactory for the default application dependencies.
    constructor(application: Application) : this(
        createDefaultDependencies(application)
    )

    private constructor(deps: Triple<AuthRepository, SessionStore, SessionEvents>) : this(
        repository = deps.first,
        sessionStore = deps.second,
        sessionEvents = deps.third
    )

    private val _uiState = MutableStateFlow(AuthUiState(isCheckingSession = true))
    val uiState = _uiState.asStateFlow()

    init {
        // Read Keystore session on background thread to prevent cold start UI jank
        viewModelScope.launch(ioDispatcher) {
            val session = sessionStore.currentSession()
            _uiState.update {
                it.copy(
                    session = session,
                    isAuthenticated = session != null,
                    isCheckingSession = false
                )
            }
        }

        viewModelScope.launch {
            sessionEvents.expired.collect {
                _uiState.update {
                    it.copy(
                        session = null,
                        isAuthenticated = false,
                        isLoading = false,
                        errorRes = R.string.auth_error_session_expired,
                        errorMessage = null
                    )
                }
            }
        }
    }

    fun authenticate(email: String, password: String, displayName: String?, isRegister: Boolean) {
        if (_uiState.value.isLoading) return

        val trimmedEmail = email.trim()
        if (!EMAIL_REGEX.matches(trimmedEmail)) {
            _uiState.update { it.copy(errorRes = R.string.auth_error_invalid_email, errorMessage = null) }
            return
        }
        if (password.length !in 8..128) {
            _uiState.update { it.copy(errorRes = R.string.auth_error_password_length, errorMessage = null) }
            return
        }
        if (isRegister && displayName.isNullOrBlank()) {
            _uiState.update { it.copy(errorRes = R.string.auth_error_display_name_required, errorMessage = null) }
            return
        }
        if (isRegister && displayName!!.trim().length > 80) {
            _uiState.update { it.copy(errorRes = R.string.auth_error_display_name_too_long, errorMessage = null) }
            return
        }

        _uiState.update { it.copy(isLoading = true, errorRes = null, errorMessage = null) }
        viewModelScope.launch(ioDispatcher) {
            try {
                val session = if (isRegister) {
                    repository.register(trimmedEmail, password, displayName!!.trim())
                } else {
                    repository.login(trimmedEmail, password)
                }
                _uiState.update {
                    it.copy(session = session, isAuthenticated = true, isLoading = false, errorRes = null, errorMessage = null)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorRes = if (error is java.net.ConnectException || error is java.net.UnknownHostException) {
                            R.string.auth_error_network
                        } else null,
                        errorMessage = error.message
                    )
                }
            }
        }
    }

    fun logout() {
        if (_uiState.value.isLoading) return
        viewModelScope.launch(ioDispatcher) {
            _uiState.update { it.copy(isLoading = true) }
            val serverRevoked = try {
                repository.logout()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                false
            }
            _uiState.update {
                it.copy(
                    session = null,
                    isAuthenticated = false,
                    isLoading = false,
                    errorRes = if (serverRevoked) null else R.string.auth_error_logout_remote,
                    errorMessage = null
                )
            }
        }
    }

    fun dismissError() {
        _uiState.update { it.copy(errorRes = null, errorMessage = null) }
    }

    companion object {
        private val EMAIL_REGEX = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

        private fun createDefaultDependencies(
            application: Application
        ): Triple<AuthRepository, SessionStore, SessionEvents> {
            val store = AuthSessionStore(application)
            val events = SessionEvents()
            val client = authHttpClient(store, events, BuildConfig.AUTH_API_BASE_URL)
            val repo = AuthRepository(client, store, BuildConfig.AUTH_API_BASE_URL)
            return Triple(repo, store, events)
        }
    }
}

data class AuthUiState(
    val session: StoredAuthSession? = null,
    val isAuthenticated: Boolean = false,
    val isCheckingSession: Boolean = false,
    val isLoading: Boolean = false,
    @param:StringRes val errorRes: Int? = null,
    val errorMessage: String? = null
)

class AuthViewModelFactory(private val application: Application) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (!modelClass.isAssignableFrom(AuthViewModel::class.java)) {
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
        @Suppress("UNCHECKED_CAST")
        return AuthViewModel(application) as T
    }
}
