package vn.edu.hcmute.androidchat.feature.auth.data

import kotlinx.coroutines.CancellationException
import vn.edu.hcmute.androidchat.feature.auth.model.AuthResult
import vn.edu.hcmute.androidchat.feature.auth.model.User
import vn.edu.hcmute.androidchat.feature.auth.session.AuthSessionManager
import vn.edu.hcmute.androidchat.feature.auth.session.AuthTokenProvider

interface AuthRepository {
    /** Creates an account without installing a local authenticated session. */
    suspend fun register(email: String, password: String, displayName: String, username: String): AuthResult
    suspend fun login(email: String, password: String): AuthResult
    suspend fun logout(): Boolean
    suspend fun currentUser(): User
    suspend fun restoreSession(): AuthResult? = null
    suspend fun updateProfile(displayName: String?, bio: String?): User
    suspend fun selectPreviousAvatar(url:String):User = throw UnsupportedOperationException("Avatar history is unavailable")
    suspend fun uploadAvatar(imageBytes: ByteArray, contentType: String): User =
        throw UnsupportedOperationException("Avatar upload is not supported")
}

class RemoteAuthRepository(
    private val api: AuthHttpApi,
    private val sessionManager: AuthSessionManager
) : AuthRepository {
    override suspend fun register(email: String, password: String, displayName: String, username: String): AuthResult {
        val credentials = api.register(email, password, displayName, username)
        // The existing API returns a session for compatibility. Registration is not login:
        // never persist that session, and revoke it without touching any other local account.
        try {
            api.logout(credentials)
        } catch (exception: CancellationException) {
            throw exception
        } catch (_: Exception) {
            // The account already exists remotely. A cleanup outage must not invite a duplicate
            // registration retry; no registration credentials are installed locally either way.
        }
        return AuthResult(credentials.user, credentials.session.id)
    }

    override suspend fun login(email: String, password: String): AuthResult {
        val credentials = api.login(email, password)
        sessionManager.save(credentials)
        return AuthResult(credentials.user, credentials.session.id)
    }

    override suspend fun logout(): Boolean = sessionManager.logout()

    override suspend fun restoreSession(): AuthResult? {
        val saved = sessionManager.cachedSession() ?: return null
        return try {
            val user = currentUser()
            if (sessionManager.sessionId() != saved.session.id) throw CancellationException("Session changed")
            AuthResult(user, saved.session.id)
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            if (exception is AuthHttpException && exception.statusCode == 401) {
                sessionManager.clearSessionIfCurrent(saved.session.id)
                return null
            }
            val cached = sessionManager.cachedSession() ?: return null
            if (cached.session.id != saved.session.id) throw CancellationException("Session changed")
            AuthResult(cached.user, cached.session.id, isOffline = true)
        }
    }

    override suspend fun currentUser(): User {
        val ownerSessionId = sessionManager.sessionId() ?: throw AuthHttpException(401)
        val user = withAuthorizedRetry { token -> api.currentUser(token) }
        if (!sessionManager.updateCachedUser(ownerSessionId, user)) throw CancellationException("Session changed")
        return user
    }

    override suspend fun updateProfile(displayName: String?, bio: String?): User =
        withAuthorizedRetry { token ->
            api.updateProfile(token, displayName, bio)
        }

    override suspend fun selectPreviousAvatar(url:String):User = withAuthorizedRetry { token -> api.selectPreviousAvatar(token,url) }

    override suspend fun uploadAvatar(imageBytes: ByteArray, contentType: String): User =
        withAuthorizedRetry { token ->
            api.uploadAvatar(token, imageBytes, contentType)
        }

    private suspend inline fun <T> withAuthorizedRetry(block: (String) -> T): T {
        val ownerSessionId = sessionManager.sessionId()
        val token = sessionManager.accessToken() ?: throw AuthHttpException(401)
        return try {
            block(token)
        } catch (exception: AuthHttpException) {
            if (exception.statusCode != 401) throw exception
            if (sessionManager.sessionId() != ownerSessionId) throw kotlinx.coroutines.CancellationException("Session changed")
            val refreshedToken = sessionManager.refreshAfterUnauthorized() ?: throw AuthHttpException(401)
            if (sessionManager.sessionId() != ownerSessionId) throw kotlinx.coroutines.CancellationException("Session changed")
            block(refreshedToken)
        }
    }
}
