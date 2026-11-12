package vn.edu.hcmute.androidchat.feature.auth.data

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import okhttp3.Authenticator
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.Route
import org.json.JSONObject

/** Central 401 signal shared by HTTP requests and the signed-in application shell. */
class SessionEvents {
    private val mutableExpired = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val expired = mutableExpired.asSharedFlow()

    fun notifyExpired() {
        mutableExpired.tryEmit(Unit)
    }
}

class AuthInterceptor(
    private val sessionStore: SessionStore
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val originalRequest = chain.request()
        val path = originalRequest.url.encodedPath

        // Auth endpoints use their own credentials and must not inherit a stale session token.
        if (path.endsWith("/auth/login") || path.endsWith("/auth/register") ||
            path.endsWith("/auth/refresh") || path.endsWith("/auth/logout")
        ) {
            return chain.proceed(originalRequest)
        }

        val token = sessionStore.accessToken()
        val request = if (!token.isNullOrBlank() && originalRequest.header("Authorization") == null) {
            originalRequest.newBuilder()
                .header("Authorization", "Bearer $token")
                .build()
        } else {
            originalRequest
        }

        return chain.proceed(request)
    }
}

/**
 * Automatically intercepts 401 Unauthorized responses on protected requests,
 * performs silent rotation of access and refresh tokens, and retries original requests.
 *
 * Unauthenticated endpoints (login, register, refresh) and requests lacking a Bearer token
 * are deliberately ignored to prevent bad credential errors from clearing active sessions.
 */
class TokenAuthenticator(
    private val sessionStore: SessionStore,
    private val sessionEvents: SessionEvents,
    private val baseUrl: String,
    private val refreshClient: OkHttpClient = OkHttpClient()
) : Authenticator {

    override fun authenticate(route: Route?, response: Response): Request? {
        val originalRequest = response.request
        val path = originalRequest.url.encodedPath
        val requestAuth = originalRequest.header("Authorization")

        // 1. Only authenticate requests that originally carried a Bearer token.
        // Ignore unauthenticated endpoints (login, register, refresh) and non-Bearer calls.
        if (requestAuth == null || !requestAuth.startsWith("Bearer ", ignoreCase = true) ||
            path.endsWith("/auth/login") || path.endsWith("/auth/register") ||
            path.endsWith("/auth/refresh") || path.endsWith("/auth/logout")
        ) {
            return null
        }

        synchronized(this) {
            val currentSession = sessionStore.currentSession() ?: run {
                sessionEvents.notifyExpired()
                return null
            }

            val requestToken = requestAuth.substringAfter(' ').trim()

            // If another thread has already refreshed the token, retry with the new token immediately
            if (currentSession.accessToken != requestToken) {
                // Do not clear a newer session because an older in-flight request failed.
                if (responseCount(response) >= 3) return null
                return originalRequest.newBuilder()
                    .header("Authorization", "Bearer ${currentSession.accessToken}")
                    .build()
            }

            // Prevent retry loops only when the current stored token itself was rejected.
            if (responseCount(response) >= 2) {
                sessionStore.clear()
                sessionEvents.notifyExpired()
                return null
            }

            // Perform token rotation
            val refreshed = performTokenRefresh(currentSession.refreshToken)
            return if (refreshed != null) {
                val (newAccessToken, newRefreshToken) = refreshed
                sessionStore.updateTokens(newAccessToken, newRefreshToken)
                originalRequest.newBuilder()
                    .header("Authorization", "Bearer $newAccessToken")
                    .build()
            } else {
                sessionStore.clear()
                sessionEvents.notifyExpired()
                null
            }
        }
    }

    private fun performTokenRefresh(refreshToken: String): Pair<String, String>? {
        val payload = JSONObject().put("refreshToken", refreshToken).toString()
        val request = Request.Builder()
            .url("${baseUrl.trimEnd('/')}/auth/refresh")
            .post(payload.toRequestBody(JSON_MEDIA_TYPE))
            .build()

        return try {
            refreshClient.newCall(request).execute().use { res ->
                if (!res.isSuccessful) return null
                val body = res.body?.string().orEmpty()
                val json = JSONObject(body)
                val newAccess = json.getString("accessToken")
                val newRefresh = json.getString("refreshToken")
                Pair(newAccess, newRefresh)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun responseCount(response: Response): Int {
        var count = 1
        var prior = response.priorResponse
        while (prior != null) {
            count++
            prior = prior.priorResponse
        }
        return count
    }

    companion object {
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}

fun authHttpClient(
    sessionStore: SessionStore,
    sessionEvents: SessionEvents,
    baseUrl: String
): OkHttpClient =
    OkHttpClient.Builder()
        .addInterceptor(AuthInterceptor(sessionStore))
        .authenticator(TokenAuthenticator(sessionStore, sessionEvents, baseUrl))
        .build()
