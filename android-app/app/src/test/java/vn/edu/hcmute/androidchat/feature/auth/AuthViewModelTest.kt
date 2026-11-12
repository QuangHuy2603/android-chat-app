package vn.edu.hcmute.androidchat.feature.auth

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import vn.edu.hcmute.androidchat.R
import vn.edu.hcmute.androidchat.feature.auth.data.AuthRepository
import vn.edu.hcmute.androidchat.feature.auth.data.SessionEvents
import vn.edu.hcmute.androidchat.feature.auth.data.SessionStore
import vn.edu.hcmute.androidchat.feature.auth.data.StoredAuthSession
import vn.edu.hcmute.androidchat.feature.auth.viewmodel.AuthViewModel
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class AuthViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var fakeStore: FakeSessionStore
    private lateinit var fakeEvents: SessionEvents
    private lateinit var fakeRepository: FakeAuthRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        fakeStore = FakeSessionStore()
        fakeEvents = SessionEvents()
        fakeRepository = FakeAuthRepository(fakeStore)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun initializesWithStoredSessionIfPresent() = runTest(testDispatcher) {
        val existingSession = StoredAuthSession(
            accessToken = "access_123",
            refreshToken = "refresh_456",
            userId = 99L,
            email = "user@example.com",
            displayName = "User Test"
        )
        fakeStore.save(existingSession)

        val viewModel = AuthViewModel(fakeRepository, fakeStore, fakeEvents, testDispatcher)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isCheckingSession)
        assertTrue(state.isAuthenticated)
        assertEquals(99L, state.session?.userId)
        assertEquals("user@example.com", state.session?.email)
    }

    @Test
    fun initializesUnauthenticatedWhenNoSession() = runTest(testDispatcher) {
        val viewModel = AuthViewModel(fakeRepository, fakeStore, fakeEvents, testDispatcher)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isCheckingSession)
        assertFalse(state.isAuthenticated)
        assertNull(state.session)
    }

    @Test
    fun validatesInvalidEmailBeforeNetworkCall() = runTest(testDispatcher) {
        val viewModel = AuthViewModel(fakeRepository, fakeStore, fakeEvents, testDispatcher)
        advanceUntilIdle()

        viewModel.authenticate("invalid-email", "password123", null, isRegister = false)
        advanceUntilIdle()

        assertEquals(R.string.auth_error_invalid_email, viewModel.uiState.value.errorRes)
        assertFalse(viewModel.uiState.value.isLoading)
        assertEquals(0, fakeRepository.loginCallCount)
    }

    @Test
    fun validatesShortPasswordBeforeNetworkCall() = runTest(testDispatcher) {
        val viewModel = AuthViewModel(fakeRepository, fakeStore, fakeEvents, testDispatcher)
        advanceUntilIdle()

        viewModel.authenticate("valid@example.com", "short", null, isRegister = false)
        advanceUntilIdle()

        assertEquals(R.string.auth_error_password_length, viewModel.uiState.value.errorRes)
        assertFalse(viewModel.uiState.value.isLoading)
        assertEquals(0, fakeRepository.loginCallCount)
    }

    @Test
    fun validatesBlankDisplayNameOnRegister() = runTest(testDispatcher) {
        val viewModel = AuthViewModel(fakeRepository, fakeStore, fakeEvents, testDispatcher)
        advanceUntilIdle()

        viewModel.authenticate("valid@example.com", "password123", "   ", isRegister = true)
        advanceUntilIdle()

        assertEquals(R.string.auth_error_display_name_required, viewModel.uiState.value.errorRes)
        assertFalse(viewModel.uiState.value.isLoading)
        assertEquals(0, fakeRepository.registerCallCount)
    }

    @Test
    fun successfulLoginUpdatesStateToAuthenticated() = runTest(testDispatcher) {
        val viewModel = AuthViewModel(fakeRepository, fakeStore, fakeEvents, testDispatcher)
        advanceUntilIdle()

        viewModel.authenticate("valid@example.com", "password123", null, isRegister = false)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state.isAuthenticated)
        assertFalse(state.isLoading)
        assertNull(state.errorRes)
        assertNull(state.errorMessage)
        assertNotNull(state.session)
        assertEquals(1, fakeRepository.loginCallCount)
    }

    @Test
    fun failedLoginUpdatesStateWithError() = runTest(testDispatcher) {
        fakeRepository.loginFailure = IOException("Invalid credentials (401)")
        val viewModel = AuthViewModel(fakeRepository, fakeStore, fakeEvents, testDispatcher)
        advanceUntilIdle()

        viewModel.authenticate("valid@example.com", "wrongpassword", null, isRegister = false)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isAuthenticated)
        assertFalse(state.isLoading)
        assertEquals("Invalid credentials (401)", state.errorMessage)
    }

    @Test
    fun sessionEventsExpiredSetsUnauthenticated() = runTest(testDispatcher) {
        val existingSession = StoredAuthSession(
            accessToken = "access_123",
            refreshToken = "refresh_456",
            userId = 99L,
            email = "user@example.com",
            displayName = "User Test"
        )
        fakeStore.save(existingSession)

        val viewModel = AuthViewModel(fakeRepository, fakeStore, fakeEvents, testDispatcher)
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.isAuthenticated)

        fakeEvents.notifyExpired()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isAuthenticated)
        assertNull(state.session)
        assertEquals(R.string.auth_error_session_expired, state.errorRes)
    }

    @Test
    fun logoutClearsSession() = runTest(testDispatcher) {
        val existingSession = StoredAuthSession(
            accessToken = "access_123",
            refreshToken = "refresh_456",
            userId = 99L,
            email = "user@example.com",
            displayName = "User Test"
        )
        fakeStore.save(existingSession)

        val viewModel = AuthViewModel(fakeRepository, fakeStore, fakeEvents, testDispatcher)
        advanceUntilIdle()

        viewModel.logout()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isAuthenticated)
        assertNull(state.session)
        assertEquals(1, fakeRepository.logoutCallCount)
    }
}

private class FakeSessionStore : SessionStore {
    private var session: StoredAuthSession? = null

    override fun accessToken(): String? = session?.accessToken
    override fun refreshToken(): String? = session?.refreshToken
    override fun currentSession(): StoredAuthSession? = session

    override fun save(session: StoredAuthSession) {
        this.session = session
    }

    override fun updateTokens(newAccessToken: String, newRefreshToken: String) {
        session = session?.copy(accessToken = newAccessToken, refreshToken = newRefreshToken)
    }

    override fun clear() {
        session = null
    }
}

private class FakeAuthRepository(
    private val store: SessionStore
) : AuthRepository(client = OkHttpClient(), sessionStore = store, baseUrl = "http://localhost") {

    var loginCallCount = 0
    var registerCallCount = 0
    var logoutCallCount = 0
    var loginFailure: Exception? = null

    override suspend fun login(email: String, password: String): StoredAuthSession {
        loginCallCount++
        loginFailure?.let { throw it }
        val s = StoredAuthSession(
            accessToken = "at_$email",
            refreshToken = "rt_$email",
            userId = 42L,
            email = email,
            displayName = "Logged In User"
        )
        store.save(s)
        return s
    }

    override suspend fun register(email: String, password: String, displayName: String): StoredAuthSession {
        registerCallCount++
        val s = StoredAuthSession(
            accessToken = "at_$email",
            refreshToken = "rt_$email",
            userId = 43L,
            email = email,
            displayName = displayName
        )
        store.save(s)
        return s
    }

    override suspend fun logout(): Boolean {
        logoutCallCount++
        store.clear()
        return true
    }
}
