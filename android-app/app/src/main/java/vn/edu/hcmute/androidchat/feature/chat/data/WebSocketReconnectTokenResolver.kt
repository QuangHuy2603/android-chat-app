package vn.edu.hcmute.androidchat.feature.chat.data

/** Resolves a current token for reconnects without falling back to an expired token. */
internal class WebSocketReconnectTokenResolver(
    private var accessTokenProvider: (suspend () -> String?)?,
    private var refreshAccessToken: (suspend () -> String?)?
) {
    fun updateProviders(access: suspend () -> String?, refresh: suspend () -> String?) {
        accessTokenProvider = access
        refreshAccessToken = refresh
    }
    @Volatile
    private var initialToken: String? = null

    fun setInitialToken(token: String?) {
        initialToken = token
    }

    suspend fun resolve(forceRefresh: Boolean): String? {
        val access = accessTokenProvider
        val refresh = refreshAccessToken
        if (forceRefresh) {
            return when {
                refresh != null -> refresh.invoke()
                access != null -> null
                else -> initialToken
            }
        }
        return access?.invoke() ?: if (access == null) initialToken else null
    }
}
