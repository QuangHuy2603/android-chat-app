package vn.edu.hcmute.androidchat.feature.auth

import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test
import vn.edu.hcmute.androidchat.feature.auth.data.*
import vn.edu.hcmute.androidchat.feature.auth.model.AuthCredentials
import vn.edu.hcmute.androidchat.feature.auth.session.AuthSessionManager

class RemoteAuthRegistrationTest {
    @Test fun registrationDoesNotPersistCredentialsAndRevokesOnlyIssuedSession() = runTest {
        val transport = RegistrationTransport()
        val store = RegistrationStore()
        val api = AuthHttpApi(transport)
        val repository = RemoteAuthRepository(api, AuthSessionManager(store, api))
        val result = repository.register("qa@example.invalid", "valid-test-password", "QA", "qa_test")
        assertEquals(31L, result.user.id)
        assertNull(store.read())
        assertEquals(0, store.writes)
        assertEquals(listOf("/auth/register", "/auth/logout"), transport.paths)
        assertEquals("test-register-access", transport.logoutBearer)
    }

    @Test fun cleanupOutageDoesNotTurnSuccessfulRegistrationIntoDuplicateRetryOrLogin() = runTest {
        val transport = RegistrationTransport(logoutStatus = 503)
        val store = RegistrationStore()
        val api = AuthHttpApi(transport)
        val result = RemoteAuthRepository(api, AuthSessionManager(store, api))
            .register("qa@example.invalid", "valid-test-password", "QA", "qa_test")
        assertEquals(31L, result.user.id)
        assertNull(store.read())
        assertEquals(0, store.writes)
    }

    @Test fun explicitLoginStillInstallsAnAuthenticatedSession() = runTest {
        val transport = RegistrationTransport()
        val store = RegistrationStore()
        val api = AuthHttpApi(transport)
        val repository = RemoteAuthRepository(api, AuthSessionManager(store, api))
        repository.login("qa@example.invalid", "valid-test-password")
        assertEquals(1, store.writes)
        assertEquals(31L, store.read()?.user?.id)
        assertEquals(listOf("/auth/login"), transport.paths)
    }
}

private class RegistrationStore : AuthSessionStore {
    private var credentials: AuthCredentials? = null
    var writes = 0
    override fun read() = credentials
    override fun write(credentials: AuthCredentials) { writes++; this.credentials = credentials }
    override fun clear() { credentials = null }
}

private class RegistrationTransport(private val logoutStatus: Int = 200) : AuthHttpTransport {
    val paths = mutableListOf<String>()
    var logoutBearer: String? = null
    override suspend fun execute(method: String, path: String, body: String?, bearerToken: String?): AuthHttpResponse {
        paths.add(path)
        return when (path) {
            "/auth/register", "/auth/login" -> AuthHttpResponse(if (path.endsWith("register")) 201 else 200, """
                {"user":{"id":31,"email":"qa@example.invalid","username":"qa_test","displayName":"QA"},
                 "sessionId":"qa-register-session","accessToken":"test-register-access",
                 "accessTokenExpiresAt":"2099-01-01T00:00:00Z","refreshToken":"test-register-refresh",
                 "refreshTokenExpiresAt":"2099-02-01T00:00:00Z"}
            """.trimIndent())
            "/auth/logout" -> { logoutBearer = bearerToken; AuthHttpResponse(logoutStatus, "{\"revoked\":true}") }
            else -> error("Unexpected auth endpoint")
        }
    }
}
