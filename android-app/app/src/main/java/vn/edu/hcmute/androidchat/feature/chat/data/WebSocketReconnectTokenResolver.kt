package vn.edu.hcmute.androidchat.feature.chat.data

/** Resolves a current token for reconnects without falling back to an expired token. */
internal class WebSocketReconnectTokenResolver(
    private val accessTokenProvider: (suspend () -> String?)?,
    private val refreshAccessToken: (suspend () -> String?)?
) {
    @Volatile
    private var initialToken: String? = null

    fun setInitialToken(token: String?) {
        initialToken = token
    }

    suspend fun resolve(forceRefresh: Boolean): String? {
        if (forceRefresh) {
            return when {
                refreshAccessToken != null -> refreshAccessToken.invoke()
                accessTokenProvider != null -> null
                else -> initialToken
            }
        }
        return accessTokenProvider?.invoke() ?: if (accessTokenProvider == null) initialToken else null
    }
}
