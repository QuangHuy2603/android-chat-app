package vn.edu.hcmute.androidchat.feature.auth.viewmodel

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlin.coroutines.coroutineContext
import vn.edu.hcmute.androidchat.feature.auth.data.AuthHttpException
import vn.edu.hcmute.androidchat.feature.auth.data.AuthNetworkException
import vn.edu.hcmute.androidchat.feature.auth.data.AuthRepository
import vn.edu.hcmute.androidchat.feature.auth.model.AuthResult
import vn.edu.hcmute.androidchat.feature.auth.model.User
import vn.edu.hcmute.androidchat.feature.auth.validation.AuthValidation

class PendingAvatar(val bytes: ByteArray, val contentType: String)

enum class AuthFormMode { LOGIN, REGISTER }

data class AuthUiState(
    val savedAccounts: List<User> = emptyList(),
    val recoveringPassword: Boolean = false,
    val recoveryId: String? = null,
    val recoveryCode: String = "",
    val currentPassword: String = "",
    val newPassword: String = "",
    val confirmPassword: String = "",
    val securityNotice: String? = null,
    val mode: AuthFormMode = AuthFormMode.LOGIN,
    val email: String = "",
    val password: String = "",
    val username: String = "",
    val displayName: String = "",
    val isLoading: Boolean = false,
    val isRestoringSession: Boolean = true,
    val errorMessage: String? = null,
    val validationError: String? = null,
    val authenticatedUser: AuthResult? = null,
    val registrationSucceeded: Boolean = false,
    val profileDisplayName: String = "",
    val profileBio: String = "",
    val pendingAvatar: PendingAvatar? = null,
    val previousAvatarUrl:String? = null,
    val profileSaved: Boolean = false
)

class AuthViewModel(
    private val repository: AuthRepository,
    dispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
    private val beforeAccountChange: suspend () -> Unit = {}
) : ViewModel() {
    private val viewModelScope = CoroutineScope(SupervisorJob() + dispatcher)
    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    private var sessionSyncJob: Job? = null
    private var profileJob: Job? = null
    private var profileGeneration = 0L

    fun onCurrentPasswordChanged(value: String) = _uiState.update { it.copy(currentPassword=value,errorMessage=null) }
    fun onNewPasswordChanged(value: String) = _uiState.update { it.copy(newPassword=value,errorMessage=null,validationError=null) }
    fun onConfirmPasswordChanged(value: String) = _uiState.update { it.copy(confirmPassword=value,errorMessage=null,validationError=null) }
    fun onRecoveryCodeChanged(value: String) = _uiState.update { it.copy(recoveryCode=value.filter { c -> c in '0'..'9' }.take(6),errorMessage=null) }
    fun beginRecovery() {
        if (_uiState.value.isLoading) return
        _uiState.update { it.copy(recoveringPassword=true,recoveryId=null,recoveryCode="",password="",newPassword="",confirmPassword="",errorMessage=null,validationError=null,securityNotice=null) }
    }
    fun cancelRecovery() {
        if (_uiState.value.isLoading) return
        _uiState.update { it.copy(recoveringPassword=false,recoveryId=null,recoveryCode="",newPassword="",confirmPassword="",errorMessage=null,validationError=null,securityNotice=null) }
    }
    fun discardPasswordDraft() {
        if (!_uiState.value.isLoading) _uiState.update { it.copy(currentPassword="",newPassword="",confirmPassword="",errorMessage=null,validationError=null,securityNotice=null) }
    }
    private fun validNewPassword(): Boolean {
        val state = _uiState.value
        val error = AuthValidation.passwordError(state.newPassword) ?: "password_mismatch".takeIf { state.newPassword != state.confirmPassword }
        if(error!=null) _uiState.update { it.copy(validationError=error) }
        return error==null
    }
    fun requestRecovery() {
        val state = _uiState.value
        if(state.isLoading) return
        AuthValidation.emailError(state.email)?.let { error -> _uiState.update { it.copy(validationError=error) };return }
        _uiState.update { it.copy(isLoading=true,errorMessage=null,validationError=null) }
        viewModelScope.launch {
            try {
                val id = repository.forgotPassword(state.email)
                _uiState.update { it.copy(isLoading=false,recoveryId=id,recoveryCode="",securityNotice="recovery_sent") }
            } catch(e: CancellationException) { throw e }
            catch(e: Exception) { _uiState.update { it.copy(isLoading=false,errorMessage=e.toSecurityError()) } }
        }
    }
    fun resetPassword() {
        val state = _uiState.value
        val id = state.recoveryId ?: return
        if(state.isLoading || !validNewPassword()) return
        if(state.recoveryCode.length!=6) { _uiState.update { it.copy(errorMessage="invalid_recovery_code") };return }
        _uiState.update { it.copy(isLoading=true,errorMessage=null,validationError=null) }
        viewModelScope.launch {
            try {
                repository.resetPassword(id,state.recoveryCode,state.newPassword)
                _uiState.update { it.copy(isLoading=false,recoveringPassword=false,recoveryId=null,recoveryCode="",newPassword="",confirmPassword="",password="",securityNotice="password_reset_success") }
                refreshAccounts()
            } catch(e: CancellationException) { throw e }
            catch(e: Exception) { _uiState.update { it.copy(isLoading=false,errorMessage=e.toSecurityError()) } }
        }
    }
    fun changePassword() {
        val state = _uiState.value
        if(state.isLoading || state.authenticatedUser==null || !validNewPassword()) return
        if(state.currentPassword.isBlank()) { _uiState.update { it.copy(errorMessage="wrong_current_password") };return }
        sessionSyncJob?.cancel()
        discardProfileDraft()
        _uiState.update { it.copy(isLoading=true,errorMessage=null,validationError=null) }
        viewModelScope.launch {
            try {
                repository.changePassword(state.currentPassword,state.newPassword)
                _uiState.value = AuthUiState(isRestoringSession=false,email=state.authenticatedUser.user.email.orEmpty(),securityNotice="password_changed_success",savedAccounts=repository.savedAccounts())
            } catch(e: CancellationException) { throw e }
            catch(e: Exception) { _uiState.update { it.copy(isLoading=false,errorMessage=e.toSecurityError()) } }
        }
    }
    fun addAccount() {
        if(_uiState.value.isLoading) return
        sessionSyncJob?.cancel(); discardProfileDraft()
        _uiState.update { it.copy(isLoading=true) }
        viewModelScope.launch {
            try {
                beforeAccountChange()
                repository.suspendAccount()
                _uiState.value = AuthUiState(isRestoringSession=false,savedAccounts=repository.savedAccounts())
            } catch(e: CancellationException) { throw e }
            catch(e: Exception) { _uiState.update { it.copy(isLoading=false,errorMessage=e.toUiError()) } }
        }
    }
    fun selectAccount(userId: Long) {
        if(_uiState.value.isLoading || _uiState.value.authenticatedUser?.user?.id==userId) return
        sessionSyncJob?.cancel(); discardProfileDraft()
        _uiState.update { it.copy(isLoading=true) }
        viewModelScope.launch {
            try {
                beforeAccountChange()
                val result = repository.selectAccount(userId)
                _uiState.value = AuthUiState(isRestoringSession=false,authenticatedUser=result,
                    savedAccounts=repository.savedAccounts(),profileDisplayName=result?.user?.displayName.orEmpty(),profileBio=result?.user?.bio.orEmpty(),
                    errorMessage=if(result==null) "saved_account_expired" else null)
                if(result?.isOffline==true) retryOfflineSession(result.sessionId)
            } catch(e: CancellationException) { throw e }
            catch(e: Exception) {
                val restored = runCatching { repository.restoreSession() }.getOrNull()
                _uiState.value = AuthUiState(isRestoringSession=false,authenticatedUser=restored,savedAccounts=repository.savedAccounts(),errorMessage=e.toUiError())
            }
        }
    }
    private suspend fun refreshAccounts() {
        val accounts = repository.savedAccounts()
        _uiState.update { it.copy(savedAccounts=accounts) }
    }
    private fun Exception.toSecurityError(): String = when {
        this is AuthHttpException && errorCode=="WRONG_CURRENT_PASSWORD" -> "wrong_current_password"
        this is AuthHttpException && errorCode=="INVALID_RECOVERY_CODE" -> "invalid_recovery_code"
        this is AuthHttpException && statusCode==429 -> "security_rate_limited"
        this is AuthHttpException && statusCode==503 -> "recovery_unavailable"
        else -> toUiError()
    }

    fun discardProfileDraft() {
        profileGeneration++
        profileJob?.cancel()
        profileJob = null
        _uiState.update { state -> state.copy(
            profileDisplayName = state.authenticatedUser?.user?.displayName.orEmpty(),
            profileBio = state.authenticatedUser?.user?.bio.orEmpty(),
            pendingAvatar = null, previousAvatarUrl=null, profileSaved = false,
            isLoading = if (state.authenticatedUser != null) false else state.isLoading,
            validationError = null, errorMessage = null) }
    }

    init {
        restoreSession()
        observeSessionInvalidation()
    }

    private fun observeSessionInvalidation() {
        viewModelScope.launch {
            repository.sessionInvalidated.collect {
                if (_uiState.value.authenticatedUser == null) return@collect
                sessionSyncJob?.cancel()
                discardProfileDraft()
                runCatching { beforeAccountChange() }
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        authenticatedUser = null,
                        profileDisplayName = "",
                        profileBio = "",
                        pendingAvatar = null,
                        previousAvatarUrl = null,
                        profileSaved = false,
                        errorMessage = "saved_account_expired"
                    )
                }
                refreshAccounts()
            }
        }
    }

    fun onEmailChanged(value: String) = _uiState.update {
        it.copy(email = value, errorMessage = null, validationError = null)
    }

    fun onPasswordChanged(value: String) = _uiState.update {
        it.copy(password = value, errorMessage = null, validationError = null)
    }

    fun onUsernameChanged(value: String) = _uiState.update {
        it.copy(username = value, errorMessage = null, validationError = null)
    }

    fun onDisplayNameChanged(value: String) = _uiState.update {
        it.copy(displayName = value, errorMessage = null, validationError = null)
    }

    fun onProfileDisplayNameChanged(value: String) = _uiState.update {
        it.copy(profileDisplayName = value, errorMessage = null, validationError = null, profileSaved = false)
    }

    fun onProfileBioChanged(value: String) = _uiState.update {
        it.copy(profileBio = value, errorMessage = null, validationError = null, profileSaved = false)
    }

    fun setMode(mode: AuthFormMode) = _uiState.update {
        if (it.isLoading || it.mode == mode) it else it.copy(
            mode = mode, password = "", errorMessage = null, validationError = null,
            registrationSucceeded = false
        )
    }

    fun submit() {
        val submitted = _uiState.value
        if (submitted.isLoading) return

        val validationError = validate(submitted)
        if (validationError != null) {
            _uiState.update { it.copy(validationError = validationError, errorMessage = null) }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, validationError = null, registrationSucceeded = false) }
            try {
                val result = if (submitted.mode == AuthFormMode.REGISTER) {
                    repository.register(
                        email = submitted.email.trim(),
                        password = submitted.password,
                        displayName = submitted.displayName.trim(),
                        username = submitted.username.trim()
                    )
                } else {
                    repository.login(submitted.email.trim(), submitted.password)
                }
                if (submitted.mode == AuthFormMode.REGISTER) {
                    _uiState.update {
                        it.copy(
                            mode = AuthFormMode.LOGIN, email = submitted.email.trim(), password = "",
                            username = "", displayName = "", isLoading = false, isRestoringSession = false,
                            authenticatedUser = null, registrationSucceeded = true,
                            errorMessage = null, validationError = null
                        )
                    }
                    return@launch
                }
                _uiState.update {
                    it.copy(
                        password = "",
                        isLoading = false,
                        isRestoringSession = false,
                        authenticatedUser = result,
                        profileDisplayName = result.user.displayName,
                        profileBio = result.user.bio.orEmpty(),
                        profileSaved = false,
                        errorMessage = null
                    )
                }
                refreshAccounts()
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = exception.toUiError()
                    )
                }
            }
        }
    }

    fun saveProfile() {
        val submitted = _uiState.value
        val currentUser = submitted.authenticatedUser?.user ?: return
        val ownerSessionId = submitted.authenticatedUser.sessionId
        if (submitted.isLoading) return

        AuthValidation.displayNameError(submitted.profileDisplayName)?.let { error ->
            _uiState.update { it.copy(validationError = error, errorMessage = null) }
            return
        }
        AuthValidation.bioError(submitted.profileBio)?.let { error ->
            _uiState.update { it.copy(validationError = error, errorMessage = null) }
            return
        }

        val displayName = submitted.profileDisplayName.trim().takeIf { it != currentUser.displayName }
        val bio = submitted.profileBio.takeIf { it != currentUser.bio.orEmpty() }
        if (displayName == null && bio == null && submitted.pendingAvatar == null && submitted.previousAvatarUrl==null) {
            _uiState.update { it.copy(profileSaved = true, validationError = null, errorMessage = null) }
            return
        }

        val generation = profileGeneration
        // Lock synchronously so two clicks before dispatch cannot create two writes.
        _uiState.update { it.copy(isLoading = true, errorMessage = null, validationError = null, profileSaved = false) }
        profileJob = viewModelScope.launch {
            try {
                var savedUser = currentUser
                if (displayName != null || bio != null) {
                    savedUser = repository.updateProfile(displayName, bio)
                    coroutineContext.ensureActive()
                    if (generation != profileGeneration) return@launch
                    // The text request is already acknowledged; never pretend to roll it back
                    // if the separate, existing avatar endpoint subsequently fails.
                    _uiState.update { state ->
                        if (state.authenticatedUser?.sessionId == ownerSessionId)
                            state.copy(authenticatedUser = state.authenticatedUser.copy(user = savedUser)) else state
                    }
                }
                submitted.pendingAvatar?.let { pending ->
                    coroutineContext.ensureActive()
                    if (generation != profileGeneration || _uiState.value.authenticatedUser?.sessionId != ownerSessionId) return@launch
                    savedUser = repository.uploadAvatar(pending.bytes, pending.contentType)
                }
                submitted.previousAvatarUrl?.let { url ->
                    coroutineContext.ensureActive()
                    if(generation!=profileGeneration || _uiState.value.authenticatedUser?.sessionId!=ownerSessionId)return@launch
                    savedUser=repository.selectPreviousAvatar(url)
                }
                coroutineContext.ensureActive()
                if (generation == profileGeneration) _uiState.update { state ->
                    profileResponseForSession(state, ownerSessionId, savedUser).let { updated ->
                        if (updated !== state) updated.copy(pendingAvatar = null, previousAvatarUrl=null) else state
                    }
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                _uiState.update { if (generation == profileGeneration && it.authenticatedUser?.sessionId == ownerSessionId)
                    it.copy(isLoading = false, errorMessage = exception.toUiError(), profileSaved = false) else it }
            }
        }
    }

    /** Selection is local only. No upload, user/cache update or API request before Save. */
    fun uploadAvatar(imageBytes: ByteArray, contentType: String) {
        if (_uiState.value.authenticatedUser == null || _uiState.value.isLoading || imageBytes.isEmpty()) return
        _uiState.update { it.copy(pendingAvatar = PendingAvatar(imageBytes.copyOf(), contentType), previousAvatarUrl=null,
            profileSaved = false, errorMessage = null, validationError = null) }
    }

    fun selectPreviousAvatar(url:String) {
        if(_uiState.value.isLoading || _uiState.value.authenticatedUser==null)return
        _uiState.update {it.copy(previousAvatarUrl=url,pendingAvatar=null,profileSaved=false)}
    }

    fun logout() {
        if (_uiState.value.isLoading && profileJob?.isActive != true) return
        sessionSyncJob?.cancel()
        discardProfileDraft()
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, validationError = null) }
            try {
                if (!repository.logout()) {
                    _uiState.update {
                        it.copy(isLoading = false, errorMessage = "logout_failed")
                    }
                    _uiState.value.authenticatedUser?.takeIf { it.isOffline }?.let { retryOfflineSession(it.sessionId) }
                    return@launch
                }
                _uiState.update {
                    it.copy(
                        email = "",
                        password = "",
                        isLoading = false,
                        authenticatedUser = null,
                        profileDisplayName = "",
                        profileBio = "",
                        pendingAvatar = null,
                        profileSaved = false,
                        errorMessage = null
                    )
                }
                refreshAccounts()
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                _uiState.update { it.copy(isLoading = false, errorMessage = exception.toUiError()) }
                _uiState.value.authenticatedUser?.takeIf { it.isOffline }?.let { retryOfflineSession(it.sessionId) }
            }
        }
    }

    private fun restoreSession() {
        viewModelScope.launch {
            try {
                val restored = repository.restoreSession()
                val accounts = repository.savedAccounts()
                _uiState.update {
                    it.copy(
                        isRestoringSession = false,
                        savedAccounts = accounts,
                        authenticatedUser = restored,
                        profileDisplayName = restored?.user?.displayName.orEmpty(),
                        profileBio = restored?.user?.bio.orEmpty()
                    )
                }
                if (restored?.isOffline == true) retryOfflineSession(restored.sessionId)
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                _uiState.update {
                    it.copy(
                        isRestoringSession = false,
                        authenticatedUser = null,
                        errorMessage = exception.toUiError()
                    )
                }
            }
        }
    }

    private fun retryOfflineSession(ownerSessionId: String) {
        sessionSyncJob?.cancel()
        sessionSyncJob = viewModelScope.launch {
            var retryDelay = 2_000L
            while (_uiState.value.authenticatedUser?.let { it.sessionId == ownerSessionId && it.isOffline } == true) {
                delay(retryDelay)
                try {
                    val restored = repository.restoreSession()
                    coroutineContext.ensureActive()
                    if (restored != null && restored.sessionId != ownerSessionId) return@launch
                    _uiState.update { state ->
                        val current = state.authenticatedUser
                        if (current == null || current.sessionId != ownerSessionId) state
                        else state.copy(authenticatedUser = restored, errorMessage = null,
                            profileDisplayName = if (state.profileDisplayName == current.user.displayName)
                                restored?.user?.displayName.orEmpty() else state.profileDisplayName,
                            profileBio = if (state.profileBio == current.user.bio.orEmpty())
                                restored?.user?.bio.orEmpty() else state.profileBio)
                    }
                } catch (exception: CancellationException) {
                    throw exception
                } catch (_: Exception) {
                    // Keep the cached account until validation can reach the server.
                }
                retryDelay = (retryDelay * 2).coerceAtMost(30_000L)
            }
        }
    }

    override fun onCleared() {
        viewModelScope.cancel()
        super.onCleared()
    }

    private fun validate(state: AuthUiState): String? {
        AuthValidation.emailError(state.email)?.let { return it }
        AuthValidation.passwordError(state.password)?.let { return it }
        if (state.mode == AuthFormMode.REGISTER) {
            AuthValidation.usernameError(state.username)?.let { return it }
            AuthValidation.displayNameError(state.displayName)?.let { return it }
        }
        return null
    }

    private fun Exception.toUiError(): String = when (this) {
        is AuthHttpException -> when (statusCode) {
            401 -> "invalid_credentials"
            409 -> "account_already_exists"
            503 -> "service_unavailable"
            else -> "request_failed"
        }
        is AuthNetworkException -> "network_unavailable"
        else -> "request_failed"
    }
}


/** Reject late profile responses across logout, re-login or a different authenticated user. */
internal fun profileResponseForSession(state: AuthUiState, ownerSessionId: String, updatedUser: User): AuthUiState {
    val current = state.authenticatedUser ?: return state
    if (current.sessionId != ownerSessionId || current.user.id != updatedUser.id) return state
    return state.copy(authenticatedUser = current.copy(user = updatedUser),
        profileDisplayName = updatedUser.displayName, profileBio = updatedUser.bio.orEmpty(),
        profileSaved = true, isLoading = false)
}
