package vn.edu.hcmute.androidchat.feature.auth.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import vn.edu.hcmute.androidchat.BuildConfig
import java.io.IOException

data class AuthResponse(
    val accessToken: String,
    val tokenType: String,
    val expiresIn: Long,
    val refreshToken: String,
    val userId: Long,
    val email: String,
    val displayName: String
)

data class AuthUserDto(
    val id: Long,
    val email: String,
    val displayName: String
)

/**
 * AUTH HTTP repository; manages registration, login, logout, profile fetching,
 * and token persistence via SessionStore.
 */
open class AuthRepository(
    private val client: OkHttpClient,
    private val sessionStore: SessionStore,
    private val baseUrl: String = BuildConfig.AUTH_API_BASE_URL.trimEnd('/')
) {

    open suspend fun login(email: String, password: String): StoredAuthSession =
        authenticate("/auth/login", email, password, null)

    open suspend fun register(email: String, password: String, displayName: String): StoredAuthSession =
        authenticate("/auth/register", email, password, displayName)

    open suspend fun logout(): Boolean = withContext(Dispatchers.IO) {
        val refreshToken = sessionStore.refreshToken()
        val success = if (!refreshToken.isNullOrBlank()) {
            val payload = JSONObject().put("refreshToken", refreshToken).toString()
            val request = Request.Builder()
                .url("$baseUrl/auth/logout")
                .post(payload.toRequestBody(JSON_MEDIA_TYPE))
                .build()
            try {
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@use false
                    val body = response.body?.string().orEmpty()
                    JSONObject(body).optBoolean("success", false)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                false
            }
        } else {
            true
        }
        sessionStore.clear()
        success
    }

    open suspend fun currentUser(): AuthUserDto = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("$baseUrl/users/me")
            .get()
            .build()
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val message = parseErrorMessage(body, "Failed to fetch user profile (${response.code})")
                throw IOException(message)
            }
            val json = JSONObject(body)
            AuthUserDto(
                id = json.getLong("id"),
                email = json.getString("email"),
                displayName = json.getString("displayName")
            )
        }
    }

    private suspend fun authenticate(
        path: String,
        email: String,
        password: String,
        displayName: String?
    ): StoredAuthSession {
        val payload = JSONObject().put("email", email).put("password", password).apply {
            if (displayName != null) put("displayName", displayName)
        }.toString()

        val request = Request.Builder()
            .url("$baseUrl$path")
            .post(payload.toRequestBody(JSON_MEDIA_TYPE))
            .build()

        val response = withContext(Dispatchers.IO) {
            client.newCall(request).execute().use { result ->
                val responseBody = result.body?.string().orEmpty()
                if (!result.isSuccessful) {
                    val message = parseErrorMessage(responseBody, "Authentication request failed (${result.code})")
                    throw IOException(message)
                }
                val root = JSONObject(responseBody)
                val user = root.getJSONObject("user")
                AuthResponse(
                    accessToken = root.getString("accessToken"),
                    tokenType = root.optString("tokenType", "Bearer"),
                    expiresIn = root.getLong("expiresIn"),
                    refreshToken = root.getString("refreshToken"),
                    userId = user.getLong("id"),
                    email = user.getString("email"),
                    displayName = user.getString("displayName")
                )
            }
        }

        return StoredAuthSession(
            accessToken = response.accessToken,
            refreshToken = response.refreshToken,
            userId = response.userId,
            email = response.email,
            displayName = response.displayName
        ).also(sessionStore::save)
    }

    private fun parseErrorMessage(body: String, fallback: String): String =
        runCatching {
            JSONObject(body).getJSONObject("error").getString("message")
        }.getOrDefault(fallback)

    companion object {
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
