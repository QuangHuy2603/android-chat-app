package vn.edu.hcmute.androidchat.feature.auth.session

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import vn.edu.hcmute.androidchat.feature.auth.data.AuthHttpException
import vn.edu.hcmute.androidchat.feature.auth.data.AuthNetworkException
import vn.edu.hcmute.androidchat.feature.auth.data.AuthSessionStore
import vn.edu.hcmute.androidchat.feature.auth.data.AuthSessionApi
import vn.edu.hcmute.androidchat.feature.auth.model.AuthCredentials
import vn.edu.hcmute.androidchat.feature.auth.model.Session
import vn.edu.hcmute.androidchat.feature.auth.model.User
import java.time.Instant

class AuthSessionManagerTest {
    @Test fun switchingThreeAccountsKeepsIndependentTokensAndLogoutRemovesOnlySelectedAccount() = runTest {
        val now = Instant.parse("2026-12-13T00:00:00Z").toEpochMilli()
        val saved = mutableMapOf<Long,AuthCredentials>()
        var selected: Long? = null
        val store = object : AuthSessionStore {
            override fun read() = saved[selected]
            override fun write(credentials: AuthCredentials) { saved[credentials.user.id]=credentials; selected=credentials.user.id }
            override fun clear() { saved.remove(selected);selected=null }
            override fun accounts() = saved.values.toList()
            override fun activate(userId: Long): Boolean { if(userId !in saved) return false;selected=userId;return true }
            override fun deactivate() { selected=null }
        }
        val manager=AuthSessionManager(store,FakeAuthSessionApi(now)) { now }
        for(id in 1L..3L) {
            val c=credentials(now,accessExpiry=now+600_000L)
            manager.save(c.copy(user=c.user.copy(id=id),accessToken="access-$id",session=c.session.copy(id="session-$id")))
        }
        assertEquals(3,manager.savedAccounts().size)
        assertTrue(manager.selectAccount(1))
        assertEquals("access-1",manager.accessToken())
        manager.suspendAccount()
        assertNull(manager.accessToken())
        assertEquals(3,manager.savedAccounts().size)
        assertTrue(manager.selectAccount(2))
        assertTrue(manager.logout())
        assertEquals(setOf(1L,3L),manager.savedAccounts().map { it.id }.toSet())
        assertTrue(manager.selectAccount(3))
        assertEquals("access-3",manager.accessToken())
    }
    @Test
    fun expiredAccessTokenRotatesAndPersistsRefreshCredentials() = runTest {
        val now = Instant.parse("2026-11-13T12:00:00Z").toEpochMilli()
        val store = MemorySessionStore(credentials(now, accessExpiry = now - 1L))
        val api = FakeAuthSessionApi(now)
        val manager = AuthSessionManager(store, api) { now }

        val token = manager.accessToken()

        assertEquals("new-access-token", token)
        assertEquals("new-refresh-token", store.credentials?.refreshToken)
        assertEquals(1, api.refreshCalls)
    }

    @Test
    fun logoutRevokesServerSessionAndClearsLocalCredentials() = runTest {
        val now = Instant.parse("2026-11-13T12:00:00Z").toEpochMilli()
        val store = MemorySessionStore(credentials(now, accessExpiry = now + 600_000L))
        val api = FakeAuthSessionApi(now)
        val manager = AuthSessionManager(store, api) { now }

        assertTrue(manager.logout())
        assertNull(store.credentials)
        assertEquals(1, api.logoutCalls)
    }

    @Test
    fun logoutServerFailureKeepsCredentialsForRetry() = runTest {
        val now = Instant.parse("2026-11-13T12:00:00Z").toEpochMilli()
        val originalCredentials = credentials(now, accessExpiry = now + 600_000L)
        val store = MemorySessionStore(originalCredentials)
        val api = object : AuthSessionApi {
            override suspend fun refresh(refreshToken: String): AuthCredentials = error("Unexpected refresh")

            override suspend fun logout(credentials: AuthCredentials): Boolean {
                throw AuthHttpException(503)
            }
        }
        val manager = AuthSessionManager(store, api) { now }

        val failure = runCatching { manager.logout() }.exceptionOrNull()

        assertTrue(failure is AuthHttpException)
        assertEquals(503, (failure as AuthHttpException).statusCode)
        assertEquals(originalCredentials, store.credentials)
    }

    @Test
    fun logoutNetworkFailureKeepsCredentialsForRetry() = runTest {
        val now = Instant.parse("2026-11-13T12:00:00Z").toEpochMilli()
        val originalCredentials = credentials(now, accessExpiry = now + 600_000L)
        val store = MemorySessionStore(originalCredentials)
        val api = object : AuthSessionApi {
            override suspend fun refresh(refreshToken: String): AuthCredentials = error("Unexpected refresh")

            override suspend fun logout(credentials: AuthCredentials): Boolean {
                throw AuthNetworkException("Connection lost", IllegalStateException("socket closed"))
            }
        }
        val manager = AuthSessionManager(store, api) { now }

        val failure = runCatching { manager.logout() }.exceptionOrNull()

        assertTrue(failure is AuthNetworkException)
        assertEquals(originalCredentials, store.credentials)
    }

    @Test
    fun expiredRefreshSessionIsClearedWithoutCallingServer() = runTest {
        val now = Instant.parse("2026-11-13T12:00:00Z").toEpochMilli()
        val store = MemorySessionStore(credentials(now, accessExpiry = now - 1_000L, refreshExpiry = now - 1L))
        val api = FakeAuthSessionApi(now)
        val manager = AuthSessionManager(store, api) { now }

        assertNull(manager.accessToken())
        assertNull(store.credentials)
        assertFalse(api.refreshCalls > 0)
    }

    @Test
    fun unauthorizedRefreshClearsExpiredRefreshSessionWithoutCallingServer() = runTest {
        val now = Instant.parse("2026-11-13T12:00:00Z").toEpochMilli()
        val store = MemorySessionStore(credentials(now, accessExpiry = now - 1_000L, refreshExpiry = now - 1L))
        val api = FakeAuthSessionApi(now)
        val manager = AuthSessionManager(store, api) { now }

        assertNull(manager.refreshAfterUnauthorized())
        assertNull(store.credentials)
        assertEquals(0, api.refreshCalls)
    }

    @Test
    fun unauthorizedRefreshClearsRevokedSessionWithoutCallingServer() = runTest {
        val now = Instant.parse("2026-11-13T12:00:00Z").toEpochMilli()
        val validCredentials = credentials(now, accessExpiry = now - 1L)
        val revokedCredentials = validCredentials.copy(
            session = validCredentials.session.copy(isRevoked = true)
        )
        val store = MemorySessionStore(revokedCredentials)
        val api = FakeAuthSessionApi(now)
        val manager = AuthSessionManager(store, api) { now }

        assertNull(manager.refreshAfterUnauthorized())
        assertNull(store.credentials)
        assertEquals(0, api.refreshCalls)
    }

    @Test
    fun rejectedRefreshTokenClearsLocalCredentials() = runTest {
        val now = Instant.parse("2026-11-13T12:00:00Z").toEpochMilli()
        val store = MemorySessionStore(credentials(now, accessExpiry = now - 1L))
        val api = object : AuthSessionApi {
            var refreshCalls = 0

            override suspend fun refresh(refreshToken: String): AuthCredentials {
                refreshCalls += 1
                throw AuthHttpException(401)
            }

            override suspend fun logout(credentials: AuthCredentials): Boolean = false
        }
        val manager = AuthSessionManager(store, api) { now }

        assertNull(manager.accessToken())
        assertNull(store.credentials)
        assertEquals(1, api.refreshCalls)
    }
}

private class MemorySessionStore(var credentials: AuthCredentials?) : AuthSessionStore {
    override fun read(): AuthCredentials? = credentials
    override fun write(credentials: AuthCredentials) { this.credentials = credentials }
    override fun clear() { credentials = null }
}

private class FakeAuthSessionApi(private val now: Long) : AuthSessionApi {
    var refreshCalls = 0
    var logoutCalls = 0

    override suspend fun refresh(refreshToken: String): AuthCredentials {
        refreshCalls += 1
        return credentials(
            now = now,
            accessExpiry = now + 900_000L,
            refreshExpiry = now + 2_592_000_000L
        ).copy(accessToken = "new-access-token", refreshToken = "new-refresh-token")
    }

    override suspend fun logout(credentials: AuthCredentials): Boolean {
        logoutCalls += 1
        return true
    }
}

private fun credentials(now: Long, accessExpiry: Long, refreshExpiry: Long = now + 2_592_000_000L) =
    AuthCredentials(
        user = User(1L, "huy@example.com", "huydc7", "Huy"),
        session = Session("session-1", accessExpiry, refreshExpiry),
        accessToken = "old-access-token",
        refreshToken = "old-refresh-token"
    )
