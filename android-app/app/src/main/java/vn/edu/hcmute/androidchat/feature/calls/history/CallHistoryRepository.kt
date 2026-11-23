package vn.edu.hcmute.androidchat.feature.calls.history

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import org.json.JSONObject
import java.net.URLEncoder
import vn.edu.hcmute.androidchat.feature.auth.data.AuthHttpTransport
import vn.edu.hcmute.androidchat.feature.auth.data.AuthHttpException
import vn.edu.hcmute.androidchat.feature.auth.session.AuthTokenProvider

data class CallHistoryItem(val callId: String, val media: String, val mode: String, val state: String,
    val direction: String, val updatedAt: String, val displayName: String? = null,
    val username: String? = null, val avatarUrl: String? = null)
data class CallHistoryPage(val items: List<CallHistoryItem>, val nextCursor: String? = null,
    val hasMore: Boolean = false, val missedSupported: Boolean = false)
interface CallHistoryRepository {
    suspend fun page(cursor: String? = null, missed: Boolean = false): CallHistoryPage
    suspend fun detail(callId: String): CallHistoryItem
}

class RemoteCallHistoryRepository(private val transport: AuthHttpTransport, private val tokens: AuthTokenProvider) : CallHistoryRepository {
    override suspend fun page(cursor: String?, missed: Boolean): CallHistoryPage {
        val json = get("/calls/history?limit=30&missed=$missed" + (cursor?.let { "&cursor=${encode(it)}" } ?: ""))
        val array = json.getJSONArray("items")
        return CallHistoryPage((0 until array.length()).map { array.getJSONObject(it).item() },
            json.stringOrNull("nextCursor"), json.getBoolean("hasMore"), json.getBoolean("missedSupported"))
    }
    override suspend fun detail(callId: String) = get("/calls/history/${encode(callId)}").item()
    private suspend fun get(path: String): JSONObject {
        val token = tokens.accessToken() ?: throw AuthHttpException(401)
        currentCoroutineContext().ensureActive()
        var response = transport.execute("GET", path, null, token)
        currentCoroutineContext().ensureActive()
        if (response.statusCode == 401) {
            val fresh = tokens.refreshAfterUnauthorized() ?: throw AuthHttpException(401)
            response = transport.execute("GET", path, null, fresh)
            currentCoroutineContext().ensureActive()
        }
        if (response.statusCode !in 200..299) throw AuthHttpException(response.statusCode)
        return JSONObject(response.body)
    }
    private fun JSONObject.item() = CallHistoryItem(getString("callId"), getString("media"), getString("mode"),
        getString("state"), getString("direction"), getString("updatedAt"), stringOrNull("displayName"), stringOrNull("username"), stringOrNull("avatarUrl"))
    private fun JSONObject.stringOrNull(key: String) = if (isNull(key)) null else getString(key)
    private fun encode(value: String) = URLEncoder.encode(value, "UTF-8")
}
