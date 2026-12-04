package vn.edu.hcmute.androidchat.feature.auth.session

import java.io.IOException

/** A failed refresh does not invalidate the cached user or escape a UI coroutine. */
suspend fun AuthTokenProvider.accessTokenForUi(onFailure: (IOException) -> Unit = {}): String? = try {
    accessToken()
} catch (failure: IOException) {
    onFailure(failure)
    null
}
