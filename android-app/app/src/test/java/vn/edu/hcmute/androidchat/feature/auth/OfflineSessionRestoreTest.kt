package vn.edu.hcmute.androidchat.feature.auth

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import vn.edu.hcmute.androidchat.feature.auth.data.*
import vn.edu.hcmute.androidchat.feature.auth.model.*
import vn.edu.hcmute.androidchat.feature.auth.session.AuthSessionManager
import java.io.IOException

class OfflineSessionRestoreTest {
    private val now = 1_800_000_000_000L
    private fun credentials(accessExpiry: Long = now + 600_000L) = AuthCredentials(
        User(31, null, "offline_user", "Cached name"),
        Session("offline-session", accessExpiry, now + 86_400_000L), "access", "refresh"
    )

    @Test fun networkFailureRestoresCachedUserWithoutDeletingCredentials() = runBlocking {
        for (accessExpiry in listOf(now + 600_000L, now - 1)) {
            val saved = credentials(accessExpiry)
            val store = OfflineStore(saved)
            val api = AuthHttpApi(OfflineTransport { throw AuthNetworkException("Offline", IOException()) })
            val repository = RemoteAuthRepository(api, AuthSessionManager(store, api) { now })
            assertEquals(AuthResult(saved.user, saved.session.id, isOffline = true), repository.restoreSession())
            assertEquals(saved, store.read())
        }
    }

    @Test fun serverOutageKeepsSessionAndLaterValidationUpdatesStoredUser() = runBlocking {
        val store = OfflineStore(credentials())
        var online = false
        val api = AuthHttpApi(OfflineTransport {
            if (!online) AuthHttpResponse(503, "")
            else AuthHttpResponse(200, """{"id":31,"username":"offline_user","displayName":"Current name"}""")
        })
        val repository = RemoteAuthRepository(api, AuthSessionManager(store, api) { now })
        assertTrue(repository.restoreSession()!!.isOffline)
        online = true
        val restored = repository.restoreSession()!!
        assertFalse(restored.isOffline)
        assertEquals("Current name", restored.user.displayName)
        assertEquals(restored.user, store.read()!!.user)
    }

    @Test fun revokedRefreshOrLocallyExpiredSessionCannotRestoreOffline() = runBlocking {
        val store = OfflineStore(credentials())
        val api = AuthHttpApi(OfflineTransport { AuthHttpResponse(401, "") })
        val repository = RemoteAuthRepository(api, AuthSessionManager(store, api) { now })
        assertNull(repository.restoreSession())
        assertNull(store.read())
        for (session in listOf(
            credentials().session.copy(refreshTokenExpiresAtEpochMillis = now),
            credentials().session.copy(isRevoked = true)
        )) {
            store.write(credentials().copy(session = session))
            assertNull(repository.restoreSession())
            assertNull(store.read())
        }
    }

    @Test fun lateProfileOrLogoutCannotOverwriteAnotherSession() = runBlocking {
        val store = OfflineStore(credentials())
        val api = AuthHttpApi(OfflineTransport { error("No network expected") })
        val manager = AuthSessionManager(store, api) { now }
        val replacement = credentials().copy(session = credentials().session.copy(id = "another-session"))
        manager.save(replacement)
        assertFalse(manager.updateCachedUser("offline-session", credentials().user.copy(displayName = "Stale")))
        manager.clearSessionIfCurrent("offline-session")
        assertEquals(replacement, store.read())
    }
}

private class OfflineStore(private var saved: AuthCredentials?) : AuthSessionStore {
    override fun read() = saved
    override fun write(credentials: AuthCredentials) { saved = credentials }
    override fun clear() { saved = null }
}

private class OfflineTransport(private val response: () -> AuthHttpResponse) : AuthHttpTransport {
    override suspend fun execute(method: String, path: String, body: String?, bearerToken: String?) = response()
}
