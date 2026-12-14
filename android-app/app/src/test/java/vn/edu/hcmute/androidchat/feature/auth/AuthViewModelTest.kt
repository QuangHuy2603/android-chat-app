package vn.edu.hcmute.androidchat.feature.auth

import kotlinx.coroutines.Dispatchers
import vn.edu.hcmute.androidchat.feature.auth.data.AuthHttpException
import vn.edu.hcmute.androidchat.feature.auth.data.AuthRepository
import vn.edu.hcmute.androidchat.feature.auth.data.AuthNetworkException
import vn.edu.hcmute.androidchat.feature.auth.model.AuthResult
import vn.edu.hcmute.androidchat.feature.auth.model.User
import vn.edu.hcmute.androidchat.feature.auth.validation.AuthValidation
import vn.edu.hcmute.androidchat.feature.auth.viewmodel.AuthFormMode
import vn.edu.hcmute.androidchat.feature.auth.viewmodel.AuthViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.assertNotNull
import org.junit.Test

class AuthViewModelTest {
    @Test fun passwordChangeValidatesConfirmationAndRequiresSignInAgain() {
        val repo=FakeAuthRepository()
        val vm=authenticatedViewModel(repo)
        vm.onCurrentPasswordChanged("old-password-123")
        vm.onNewPasswordChanged("new-password-123")
        vm.onConfirmPasswordChanged("does-not-match")
        vm.changePassword()
        assertEquals("password_mismatch",vm.uiState.value.validationError)
        assertEquals(0,repo.passwordChanges)
        vm.onConfirmPasswordChanged("new-password-123")
        vm.changePassword()
        assertEquals(1,repo.passwordChanges)
        assertNull(vm.uiState.value.authenticatedUser)
        assertEquals("",vm.uiState.value.currentPassword)
        assertEquals("password_changed_success",vm.uiState.value.securityNotice)
    }
    @Test fun recoveryDoesNotAuthenticateAndClearsSecretsAfterReset() {
        val repo=FakeAuthRepository()
        val vm=AuthViewModel(repo,Dispatchers.Unconfined)
        vm.beginRecovery();vm.onEmailChanged("test@example.com");vm.requestRecovery()
        assertEquals("recovery-test",vm.uiState.value.recoveryId)
        vm.onRecoveryCodeChanged("123456")
        vm.onNewPasswordChanged("new-password-123");vm.onConfirmPasswordChanged("new-password-123")
        vm.resetPassword()
        assertEquals(1,repo.passwordResets)
        assertFalse(vm.uiState.value.recoveringPassword)
        assertNull(vm.uiState.value.authenticatedUser)
        assertEquals("",vm.uiState.value.recoveryCode)
    }
    @Test fun accountTransitionCleansUpBeforeSelectingAndClearsPreviousProfile() {
        val repo=FakeAuthRepository()
        var cleaned=false
        val vm=AuthViewModel(repo,Dispatchers.Unconfined,beforeAccountChange={cleaned=true})
        vm.onEmailChanged("test@example.com");vm.onPasswordChanged("strong-password-123");vm.submit()
        vm.uploadAvatar(byteArrayOf(1),"image/jpeg")
        vm.selectAccount(2)
        assertTrue(cleaned)
        assertEquals(2L,vm.uiState.value.authenticatedUser!!.user.id)
        assertNull(vm.uiState.value.pendingAvatar)
        assertEquals("Second",vm.uiState.value.profileDisplayName)
    }
    @Test fun offlineAccountStaysAuthenticatedUntilBackgroundValidationSucceeds() = kotlinx.coroutines.test.runTest {
        val repository = FakeAuthRepository()
        val offline = repository.loginResult.copy(isOffline = true)
        repository.restoredResult = offline
        val vm = AuthViewModel(repository, kotlinx.coroutines.test.UnconfinedTestDispatcher(testScheduler))
        assertEquals(offline, vm.uiState.value.authenticatedUser)
        assertFalse(vm.uiState.value.isRestoringSession)
        repository.restoredResult = offline.copy(user = offline.user.copy(displayName = "Updated online"), isOffline = false)
        testScheduler.advanceUntilIdle()
        assertEquals("Updated online", vm.uiState.value.authenticatedUser!!.user.displayName)
        assertFalse(vm.uiState.value.authenticatedUser!!.isOffline)
    }

    @Test fun offlineValidationOfRevokedSessionReturnsToLogin() = kotlinx.coroutines.test.runTest {
        val repository = FakeAuthRepository().apply { restoredResult = loginResult.copy(isOffline = true) }
        val vm = AuthViewModel(repository, kotlinx.coroutines.test.UnconfinedTestDispatcher(testScheduler))
        assertNotNull(vm.uiState.value.authenticatedUser)
        repository.restoredResult = null
        testScheduler.advanceUntilIdle()
        assertNull(vm.uiState.value.authenticatedUser)
    }

    @Test
    fun validationMatchesBackendEmailUsernameAndPasswordRules() {
        assertNull(AuthValidation.emailError(" Huy@example.com "))
        assertEquals("invalid_email", AuthValidation.emailError("not-an-email"))
        assertNull(AuthValidation.passwordError("strong-pass-123"))
        assertEquals("password_too_short", AuthValidation.passwordError("short"))
        assertNull(AuthValidation.passwordError("é".repeat(36)))
        assertEquals("password_too_long", AuthValidation.passwordError("é".repeat(37)))
        assertNull(AuthValidation.usernameError("huy_dc7"))
        assertEquals("invalid_username", AuthValidation.usernameError("ab"))
    }

    @Test
    fun invalidLoginIsRejectedBeforeRepositoryCall() {
        val repository = FakeAuthRepository()
        val viewModel = AuthViewModel(repository, Dispatchers.Unconfined)

        viewModel.onEmailChanged("bad")
        viewModel.onPasswordChanged("short")
        viewModel.submit()

        assertEquals("invalid_email", viewModel.uiState.value.validationError)
        assertEquals(0, repository.loginCalls)
        assertFalse(viewModel.uiState.value.isLoading)
    }

    @Test
    fun loginSuccessClearsPasswordAndEmitsAuthenticatedUser() {
        val repository = FakeAuthRepository()
        val viewModel = AuthViewModel(repository, Dispatchers.Unconfined)
        val result = AuthResult(User(7L, "huy@example.com", "huydc7", "Huy"), "session-1")
        repository.loginResult = result

        viewModel.onEmailChanged("huy@example.com")
        viewModel.onPasswordChanged("strong-password-123")
        viewModel.submit()

        assertEquals(1, repository.loginCalls)
        assertEquals(result, viewModel.uiState.value.authenticatedUser)
        assertEquals("", viewModel.uiState.value.password)
        assertFalse(viewModel.uiState.value.isLoading)
        assertFalse(viewModel.uiState.value.isRestoringSession)
    }

    @Test
    fun invalidCredentialsAreShownWithoutAuthenticating() {
        val repository = FakeAuthRepository().apply {
            loginFailure = AuthHttpException(401)
        }
        val viewModel = AuthViewModel(repository, Dispatchers.Unconfined)
        viewModel.onEmailChanged("huy@example.com")
        viewModel.onPasswordChanged("strong-password-123")

        viewModel.submit()

        assertEquals("invalid_credentials", viewModel.uiState.value.errorMessage)
        assertNull(viewModel.uiState.value.authenticatedUser)
        assertFalse(viewModel.uiState.value.isLoading)
    }

    @Test
    fun registerSuccessReturnsToLoginWithoutAuthenticatingAndPrefillsOnlyEmail() {
        val repository = FakeAuthRepository()
        val viewModel = AuthViewModel(repository, Dispatchers.Unconfined)
        viewModel.setMode(AuthFormMode.REGISTER)
        viewModel.onEmailChanged(" huy@example.com ")
        viewModel.onPasswordChanged("strong-password-123")
        viewModel.onUsernameChanged("huy_dc7")
        viewModel.onDisplayNameChanged("Huy")

        viewModel.submit()

        assertEquals(1, repository.registerCalls)
        assertEquals(0, repository.loginCalls)
        assertNull(viewModel.uiState.value.authenticatedUser)
        assertEquals(AuthFormMode.LOGIN, viewModel.uiState.value.mode)
        assertEquals("huy@example.com", viewModel.uiState.value.email)
        assertTrue(viewModel.uiState.value.registrationSucceeded)
        assertEquals("", viewModel.uiState.value.password)
        assertFalse(viewModel.uiState.value.isLoading)
    }

    @Test
    fun registerModeValidatesProfileFieldsAndKeepsFormStateWhenModeChanges() {
        val repository = FakeAuthRepository()
        val viewModel = AuthViewModel(repository, Dispatchers.Unconfined)
        viewModel.setMode(AuthFormMode.REGISTER)
        viewModel.onEmailChanged("huy@example.com")
        viewModel.onPasswordChanged("strong-password-123")
        viewModel.submit()

        assertEquals("invalid_username", viewModel.uiState.value.validationError)
        assertEquals("huy@example.com", viewModel.uiState.value.email)
        assertEquals(AuthFormMode.REGISTER, viewModel.uiState.value.mode)
        assertEquals(0, repository.registerCalls)
    }

    @Test
    fun restoredSessionOpensAccountWithoutShowingLoginForm() {
        val repository = FakeAuthRepository().apply {
            restoredResult = AuthResult(User(5L, "saved@example.com", "saved_user", "Saved User"), "saved-session")
        }
        val viewModel = AuthViewModel(repository, Dispatchers.Unconfined)

        assertFalse(viewModel.uiState.value.isRestoringSession)
        assertEquals(repository.restoredResult, viewModel.uiState.value.authenticatedUser)
        assertEquals("Saved User", viewModel.uiState.value.profileDisplayName)
    }

    @Test
    fun profileChangesAreValidatedAndSavedThroughRepository() {
        val repository = FakeAuthRepository()
        val viewModel = AuthViewModel(repository, Dispatchers.Unconfined)
        viewModel.onEmailChanged("test@example.com")
        viewModel.onPasswordChanged("strong-password-123")
        viewModel.submit()
        viewModel.onProfileDisplayNameChanged("Updated Name")
        viewModel.onProfileBioChanged("AUTH owner")

        viewModel.saveProfile()

        assertEquals("Updated Name", viewModel.uiState.value.authenticatedUser?.user?.displayName)
        assertEquals("AUTH owner", viewModel.uiState.value.authenticatedUser?.user?.bio)
        assertTrue(viewModel.uiState.value.profileSaved)
        assertEquals(1, repository.profileUpdateCalls)
    }

    @Test
    fun invalidProfileFieldsAreRejectedBeforeRepositoryCall() {
        val repository = FakeAuthRepository()
        val viewModel = authenticatedViewModel(repository)

        viewModel.onProfileDisplayNameChanged("   ")
        viewModel.saveProfile()

        assertEquals("invalid_display_name", viewModel.uiState.value.validationError)
        assertEquals(0, repository.profileUpdateCalls)

        viewModel.onProfileDisplayNameChanged("Valid Name")
        viewModel.onProfileBioChanged("b".repeat(161))
        viewModel.saveProfile()

        assertEquals("bio_too_long", viewModel.uiState.value.validationError)
        assertEquals(0, repository.profileUpdateCalls)
    }

    @Test
    fun logoutClearsAuthenticatedUserAfterServerRevokesSession() {
        val repository = FakeAuthRepository()
        val viewModel = AuthViewModel(repository, Dispatchers.Unconfined)
        viewModel.onEmailChanged("test@example.com")
        viewModel.onPasswordChanged("strong-password-123")
        viewModel.submit()

        viewModel.logout()

        assertNull(viewModel.uiState.value.authenticatedUser)
        assertEquals("", viewModel.uiState.value.password)
    }

    @Test
    fun logoutFailureKeepsAuthenticatedUserAndShowsFailureState() {
        val repository = FakeAuthRepository().apply { logoutResult = false }
        val viewModel = authenticatedViewModel(repository)

        viewModel.logout()

        assertEquals(repository.loginResult, viewModel.uiState.value.authenticatedUser)
        assertEquals("logout_failed", viewModel.uiState.value.errorMessage)
        assertFalse(viewModel.uiState.value.isLoading)
    }

    @Test
    fun logoutNetworkFailureKeepsAuthenticatedUserAndShowsNetworkError() {
        val repository = FakeAuthRepository().apply {
            logoutFailure = AuthNetworkException("Connection lost", IllegalStateException("socket closed"))
        }
        val viewModel = authenticatedViewModel(repository)

        viewModel.logout()

        assertEquals(repository.loginResult, viewModel.uiState.value.authenticatedUser)
        assertEquals("network_unavailable", viewModel.uiState.value.errorMessage)
        assertFalse(viewModel.uiState.value.isLoading)
    }

    @Test
    fun switchingModesClearsPasswordAndValidationButPreservesEmail() {
        val viewModel = AuthViewModel(FakeAuthRepository(), Dispatchers.Unconfined)
        viewModel.onEmailChanged("bad")
        viewModel.onPasswordChanged("secret-value")
        viewModel.submit()
        viewModel.setMode(AuthFormMode.REGISTER)
        assertEquals("bad", viewModel.uiState.value.email)
        assertEquals("", viewModel.uiState.value.password)
        assertNull(viewModel.uiState.value.validationError)
        viewModel.setMode(AuthFormMode.LOGIN)
        assertEquals(AuthFormMode.LOGIN, viewModel.uiState.value.mode)
    }

    @Test
    fun failedRegistrationStaysOnRegisterWithoutReportingSuccess() {
        val repository = FakeAuthRepository().apply { registerFailure = AuthHttpException(409) }
        val viewModel = AuthViewModel(repository, Dispatchers.Unconfined)
        viewModel.setMode(AuthFormMode.REGISTER)
        viewModel.onEmailChanged("qa@example.invalid")
        viewModel.onPasswordChanged("valid-test-password")
        viewModel.onUsernameChanged("qa_test")
        viewModel.onDisplayNameChanged("QA Test")
        viewModel.submit()
        assertEquals(AuthFormMode.REGISTER, viewModel.uiState.value.mode)
        assertEquals("account_already_exists", viewModel.uiState.value.errorMessage)
        assertFalse(viewModel.uiState.value.isLoading)
        assertFalse(viewModel.uiState.value.registrationSucceeded)
        assertNull(viewModel.uiState.value.authenticatedUser)
        assertEquals(0, repository.loginCalls)
    }

    @Test
    fun inFlightRegistrationCannotSwitchModeOrSubmitTwice() = kotlinx.coroutines.test.runTest {
        val gate = kotlinx.coroutines.CompletableDeferred<Unit>()
        val repository = FakeAuthRepository().apply { registerGate = gate }
        val viewModel = AuthViewModel(repository, Dispatchers.Unconfined)
        viewModel.setMode(AuthFormMode.REGISTER)
        viewModel.onEmailChanged("qa@example.invalid")
        viewModel.onPasswordChanged("valid-test-password")
        viewModel.onUsernameChanged("qa_test")
        viewModel.onDisplayNameChanged("QA Test")
        viewModel.submit()
        assertTrue(viewModel.uiState.value.isLoading)
        viewModel.setMode(AuthFormMode.LOGIN)
        viewModel.submit()
        assertEquals(AuthFormMode.REGISTER, viewModel.uiState.value.mode)
        assertEquals(1, repository.registerCalls)
        gate.complete(Unit)
        assertEquals(AuthFormMode.LOGIN, viewModel.uiState.value.mode)
        assertFalse(viewModel.uiState.value.isLoading)
        assertNull(viewModel.uiState.value.authenticatedUser)
    }

    @Test fun avatarSelectionIsDeferredDiscardedAndCommitsOnlyOnSave() {
        val repo = FakeAuthRepository()
        val vm = authenticatedViewModel(repo)
        val saved = vm.uiState.value.authenticatedUser!!.user
        vm.uploadAvatar(byteArrayOf(1, 2, 3), "image/png")
        assertEquals(0, repo.avatarCalls)
        assertEquals(saved, vm.uiState.value.authenticatedUser!!.user)
        assertNotNull(vm.uiState.value.pendingAvatar)
        vm.onProfileDisplayNameChanged("Draft name")
        vm.discardProfileDraft()
        assertNull(vm.uiState.value.pendingAvatar)
        assertEquals(saved.displayName, vm.uiState.value.profileDisplayName)
        vm.uploadAvatar(byteArrayOf(1), "image/png")
        vm.saveProfile()
        assertEquals(1, repo.avatarCalls)
        assertEquals("/qa-avatar.png", vm.uiState.value.authenticatedUser!!.user.avatarUrl)
        assertNull(vm.uiState.value.pendingAvatar)
        assertTrue(vm.uiState.value.profileSaved)
    }

    @Test fun failedAvatarSaveKeepsPreviewAndOfficialAvatarThenRetries() {
        val repo = FakeAuthRepository().apply { avatarFailure = IllegalStateException("QA failure") }
        val vm = authenticatedViewModel(repo)
        val old = vm.uiState.value.authenticatedUser!!.user
        vm.uploadAvatar(byteArrayOf(1), "image/png")
        vm.saveProfile()
        assertEquals(old, vm.uiState.value.authenticatedUser!!.user)
        assertNotNull(vm.uiState.value.pendingAvatar)
        assertFalse(vm.uiState.value.profileSaved)
        assertNotNull(vm.uiState.value.errorMessage)
        repo.avatarFailure = null
        vm.saveProfile()
        assertEquals(2, repo.avatarCalls)
        assertTrue(vm.uiState.value.profileSaved)
    }

    @Test fun discardCancelsInFlightAndBlocksDoubleSubmitAndLateResponse() = kotlinx.coroutines.test.runTest {
        val gate = kotlinx.coroutines.CompletableDeferred<Unit>()
        val repo = FakeAuthRepository().apply { avatarGate = gate }
        val vm = authenticatedViewModel(repo)
        vm.uploadAvatar(byteArrayOf(1), "image/png")
        vm.saveProfile(); vm.saveProfile()
        assertEquals(1, repo.avatarCalls)
        vm.discardProfileDraft()
        gate.complete(Unit)
        assertTrue(repo.avatarCancelled)
        assertNull(vm.uiState.value.authenticatedUser!!.user.avatarUrl)
        assertNull(vm.uiState.value.pendingAvatar)
        assertFalse(vm.uiState.value.profileSaved)
    }

    @Test fun logoutDuringPendingUploadClearsDraftAndNextAccountCannotReceiveIt() = kotlinx.coroutines.test.runTest {
        val gate = kotlinx.coroutines.CompletableDeferred<Unit>()
        val repo = FakeAuthRepository().apply { avatarGate = gate }
        val vm = authenticatedViewModel(repo)
        vm.uploadAvatar(byteArrayOf(1), "image/png"); vm.saveProfile(); vm.logout()
        assertNull(vm.uiState.value.authenticatedUser)
        assertNull(vm.uiState.value.pendingAvatar)
        repo.loginResult = AuthResult(User(2L, "other@example.invalid", "qa_other", "Other"), "session-B")
        vm.onEmailChanged("other@example.invalid"); vm.onPasswordChanged("valid-password-123"); vm.submit()
        gate.complete(Unit)
        assertEquals(2L, vm.uiState.value.authenticatedUser!!.user.id)
        assertNull(vm.uiState.value.authenticatedUser!!.user.avatarUrl)
        assertEquals("Other", vm.uiState.value.profileDisplayName)
    }

    @Test fun nonCooperativeOldResponseIsFencedAfterLogoutAndRelogin() = kotlinx.coroutines.test.runTest {
        val repo = FakeAuthRepository().apply { avatarGate = kotlinx.coroutines.CompletableDeferred(); ignoreAvatarCancellation = true }
        val vm = authenticatedViewModel(repo)
        vm.uploadAvatar(byteArrayOf(1), "image/png"); vm.saveProfile(); vm.logout()
        repo.loginResult = AuthResult(User(2L, "other@example.invalid", "other", "Other"), "session-B")
        vm.onEmailChanged("other@example.invalid");vm.onPasswordChanged("valid-password-123");vm.submit()
        repo.avatarGate!!.complete(Unit)
        assertEquals(2L, vm.uiState.value.authenticatedUser!!.user.id)
        assertNull(vm.uiState.value.authenticatedUser!!.user.avatarUrl)
        assertFalse(vm.uiState.value.profileSaved)
    }

    @Test fun validationPrecedesAvatarUploadAndCommitLockPrecedesCoroutineDispatch() = kotlinx.coroutines.test.runTest {
        val repo = FakeAuthRepository().apply { restoredResult = loginResult; avatarGate = kotlinx.coroutines.CompletableDeferred() }
        val vm = AuthViewModel(repo, kotlinx.coroutines.test.StandardTestDispatcher(testScheduler))
        testScheduler.runCurrent()
        vm.uploadAvatar(byteArrayOf(1), "image/png")
        vm.onProfileDisplayNameChanged("");vm.saveProfile()
        testScheduler.runCurrent()
        assertEquals(0,repo.avatarCalls)
        assertNotNull(vm.uiState.value.validationError)
        vm.onProfileDisplayNameChanged("Test");vm.saveProfile();vm.saveProfile()
        assertTrue(vm.uiState.value.isLoading)
        assertEquals(0,repo.avatarCalls)
        testScheduler.runCurrent()
        assertEquals(1,repo.avatarCalls)
        repo.avatarGate!!.complete(Unit)
        testScheduler.advanceUntilIdle()
        assertTrue(vm.uiState.value.profileSaved)
    }

    private fun authenticatedViewModel(repository: FakeAuthRepository): AuthViewModel {
        val viewModel = AuthViewModel(repository, Dispatchers.Unconfined)
        viewModel.onEmailChanged("test@example.com")
        viewModel.onPasswordChanged("strong-password-123")
        viewModel.submit()
        return viewModel
    }
}

private class FakeAuthRepository : AuthRepository {
    var passwordChanges=0
    var passwordResets=0
    override suspend fun changePassword(currentPassword: String,newPassword: String) { passwordChanges++ }
    override suspend fun forgotPassword(email: String)="recovery-test"
    override suspend fun resetPassword(recoveryId: String,code: String,newPassword: String) { passwordResets++ }
    override suspend fun selectAccount(userId: Long)=loginResult.copy(user=loginResult.user.copy(id=userId,displayName="Second"),sessionId="second-session")
    var loginCalls = 0
    var registerCalls = 0
    var registerFailure: Throwable? = null
    var registerGate: kotlinx.coroutines.CompletableDeferred<Unit>? = null
    var avatarCalls = 0
    var avatarFailure: Throwable? = null
    var avatarGate: kotlinx.coroutines.CompletableDeferred<Unit>? = null
    var avatarCancelled = false
    var ignoreAvatarCancellation = false
    override suspend fun uploadAvatar(imageBytes: ByteArray, contentType: String): User {
        avatarCalls++
        val owner = loginResult.user
        try { if(ignoreAvatarCancellation) kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) { avatarGate?.await() } else avatarGate?.await() } catch (e: kotlinx.coroutines.CancellationException) { avatarCancelled = true; throw e }
        avatarFailure?.let { throw it }
        return owner.copy(avatarUrl = "/qa-avatar.png").also { loginResult = loginResult.copy(user = it) }
    }
    var profileUpdateCalls = 0
    var loginResult = AuthResult(User(1L, "test@example.com", "test_user", "Test"), "test-session")
    var loginFailure: Throwable? = null
    var restoredResult: AuthResult? = null
    var logoutResult = true
    var logoutFailure: Throwable? = null

    override suspend fun register(email: String, password: String, displayName: String, username: String): AuthResult {
        registerCalls += 1
        registerGate?.await()
        registerFailure?.let { throw it }
        return loginResult
    }

    override suspend fun login(email: String, password: String): AuthResult {
        loginCalls += 1
        loginFailure?.let { throw it }
        return loginResult
    }

    override suspend fun logout(): Boolean {
        logoutFailure?.let { throw it }
        return logoutResult
    }

    override suspend fun currentUser() = loginResult.user

    override suspend fun restoreSession() = restoredResult

    override suspend fun updateProfile(displayName: String?, bio: String?): User {
        profileUpdateCalls += 1
        val user = loginResult.user.copy(
            displayName = displayName ?: loginResult.user.displayName,
            bio = if (bio == null) loginResult.user.bio else bio.ifEmpty { null }
        )
        loginResult = loginResult.copy(user = user)
        return user
    }
}
