package vn.edu.hcmute.androidchat.feature.auth.session

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import vn.edu.hcmute.androidchat.feature.auth.data.AuthHttpException
import vn.edu.hcmute.androidchat.feature.auth.data.AuthSessionApi
import vn.edu.hcmute.androidchat.feature.auth.data.AuthSessionStore
import vn.edu.hcmute.androidchat.feature.auth.model.AuthCredentials

class AuthSessionManager internal constructor(
    private val store: AuthSessionStore,
    private val api: AuthSessionApi,
    private val currentTimeMillis: () -> Long = System::currentTimeMillis
) : AuthTokenProvider {
    private val refreshMutex = Mutex()
    private val _sessionInvalidated = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val sessionInvalidated: SharedFlow<Unit> = _sessionInvalidated.asSharedFlow()

    override suspend fun accessToken(): String? = refreshMutex.withLock {
        val credentials = readStore() ?: return@withLock null
        if (credentials.session.isRevoked) {
            clearStore()
            _sessionInvalidated.tryEmit(Unit)
            return@withLock null
        }
        if (credentials.session.refreshTokenExpiresAtEpochMillis <= currentTimeMillis()) {
            clearStore()
            _sessionInvalidated.tryEmit(Unit)
            return@withLock null
        }
        if (credentials.session.accessTokenExpiresAtEpochMillis > currentTimeMillis() + TOKEN_REFRESH_SKEW_MS) {
            return@withLock credentials.accessToken
        }
        refreshLocked(credentials)
    }

    override suspend fun refreshAfterUnauthorized(): String? = refreshMutex.withLock {
        val credentials = readStore() ?: return@withLock null
        if (
            credentials.session.isRevoked ||
            credentials.session.refreshTokenExpiresAtEpochMillis <= currentTimeMillis()
        ) {
            clearStore()
            _sessionInvalidated.tryEmit(Unit)
            return@withLock null
        }
        refreshLocked(credentials)
    }

    suspend fun save(credentials: AuthCredentials) = refreshMutex.withLock { writeStore(credentials) }

    suspend fun clearSession() = refreshMutex.withLock { clearStore() }

    suspend fun cachedSession(): AuthCredentials? = refreshMutex.withLock {
        val credentials = readStore() ?: return@withLock null
        if (credentials.session.isRevoked || credentials.session.refreshTokenExpiresAtEpochMillis <= currentTimeMillis()) {
            clearStore()
            return@withLock null
        }
        credentials
    }

    suspend fun updateCachedUser(ownerSessionId: String, user: vn.edu.hcmute.androidchat.feature.auth.model.User): Boolean = refreshMutex.withLock {
        val credentials = readStore() ?: return@withLock false
        if (credentials.session.id != ownerSessionId || credentials.user.id != user.id) return@withLock false
        writeStore(credentials.copy(user = user))
        true
    }

    suspend fun clearSessionIfCurrent(ownerSessionId: String) = refreshMutex.withLock {
        if (readStore()?.session?.id == ownerSessionId) clearStore()
    }

    suspend fun sessionId(): String? = refreshMutex.withLock { readStore()?.session?.id }

    suspend fun savedAccounts(): List<vn.edu.hcmute.androidchat.feature.auth.model.User> = refreshMutex.withLock {
        withContext(Dispatchers.IO) { store.accounts() }.filter {
            !it.session.isRevoked && it.session.refreshTokenExpiresAtEpochMillis > currentTimeMillis()
        }.map { it.user }
    }

    suspend fun selectAccount(userId: Long): Boolean = refreshMutex.withLock {
        withContext(Dispatchers.IO) { store.activate(userId) }
    }

    suspend fun suspendAccount() = refreshMutex.withLock { withContext(Dispatchers.IO) { store.deactivate() } }

    suspend fun logout(): Boolean = refreshMutex.withLock {
        var credentials = readStore() ?: return@withLock true
        if (credentials.session.refreshTokenExpiresAtEpochMillis <= currentTimeMillis()) {
            clearStore()
            return@withLock true
        }
        if (credentials.session.accessTokenExpiresAtEpochMillis <= currentTimeMillis() + TOKEN_REFRESH_SKEW_MS) {
            val accessToken = refreshLocked(credentials) ?: return@withLock true
            credentials = readStore()?.takeIf { it.accessToken == accessToken } ?: return@withLock false
        }
        try {
            val revoked = api.logout(credentials)
            if (revoked) clearStore()
            revoked
        } catch (exception: AuthHttpException) {
            if (exception.statusCode != 401) throw exception
            clearStore()
            true
        }
    }

    private suspend fun refreshLocked(credentials: AuthCredentials): String? = try {
        val refreshed = api.refresh(credentials.refreshToken)
        writeStore(refreshed)
        refreshed.accessToken
    } catch (exception: AuthHttpException) {
        if (exception.statusCode == 401) {
            clearStore()
            _sessionInvalidated.tryEmit(Unit)
            null
        } else {
            throw exception
        }
    }

    private suspend fun readStore(): AuthCredentials? = withContext(Dispatchers.IO) { store.read() }

    private suspend fun writeStore(credentials: AuthCredentials) = withContext(Dispatchers.IO) {
        store.write(credentials)
    }

    private suspend fun clearStore() = withContext(Dispatchers.IO) { store.clear() }

    private companion object {
        const val TOKEN_REFRESH_SKEW_MS = 30_000L
    }
}
