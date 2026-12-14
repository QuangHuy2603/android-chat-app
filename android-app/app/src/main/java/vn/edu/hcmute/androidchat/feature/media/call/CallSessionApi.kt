package vn.edu.hcmute.androidchat.feature.media.call

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import vn.edu.hcmute.androidchat.feature.auth.session.AuthTokenProvider
import java.net.HttpURLConnection
import java.net.URI
import java.time.Instant

data class CallSessionSnapshot(
    val callId: String,
    val callerId: Long,
    val calleeId: Long?,
    val conversationId: Long,
    val media: CallMedia,
    val mode: String,
    val state: String,
    val participantIds: Set<Long>,
    val activeParticipantIds: Set<Long>,
    val revision: Long,
    val expiresAt: String?,
    val declinedParticipantIds: Set<Long> = emptySet(),
    val callerName: String? = null,
    val connectedAt: String? = null
) {
    fun isTerminal(now: Instant = Instant.now()): Boolean = state in setOf("ENDED", "DECLINED", "EXPIRED") ||
        (state == "RINGING" && expiresAt?.let { runCatching { Instant.parse(it) <= now }.getOrDefault(true) } == true)

    companion object {
        fun parse(raw: String): CallSessionSnapshot = fromJson(JSONObject(raw))

        fun fromJson(obj: JSONObject): CallSessionSnapshot = CallSessionSnapshot(
            callId = obj.getString("callId"), callerId = obj.getLong("callerId"),
            calleeId = obj.optLong("calleeId").takeIf { it > 0 },
            conversationId = obj.optLong("conversationId"),
            media = if (obj.optString("media").equals("video", true)) CallMedia.VIDEO else CallMedia.AUDIO,
            mode = obj.optString("mode", "DIRECT").uppercase(), state = obj.optString("state").uppercase(),
            participantIds = obj.optJSONArray("participantIds").ids(),
            activeParticipantIds = obj.optJSONArray("activeParticipantIds").ids(),
            revision = obj.optLong("revision"),
            expiresAt = obj.optString("expiresAt").takeIf { it.isNotBlank() && it != "null" },
            declinedParticipantIds = obj.optJSONArray("declinedParticipantIds").ids(),
            callerName = obj.optString("callerName").takeIf { it.isNotBlank() && it != "null" },
            connectedAt = obj.optString("connectedAt").takeIf { it.isNotBlank() && it != "null" }
        )

        private fun JSONArray?.ids(): Set<Long> = if (this == null) emptySet() else
            (0 until length()).mapNotNull { optLong(it).takeIf { id -> id > 0 } }.toSet()
    }
}

interface CallSessionApi {
    suspend fun invite(conversationId: Long, calleeId: Long, media: CallMedia): CallSessionSnapshot
    suspend fun inviteGroup(conversationId: Long, participants: Set<Long>, media: CallMedia): CallSessionSnapshot
    suspend fun answer(callId: String): CallSessionSnapshot
    suspend fun decline(callId: String): CallSessionSnapshot
    suspend fun end(callId: String): CallSessionSnapshot
    suspend fun end(callId: String, reason: String): CallSessionSnapshot = end(callId)
    suspend fun connected(callId: String) {}
    suspend fun heartbeatGroup(callId: String) {}
    suspend fun joinGroup(callId: String): CallSessionSnapshot
    suspend fun leaveGroup(callId: String): CallSessionSnapshot
    suspend fun declineGroup(callId: String): CallSessionSnapshot
    suspend fun get(callId: String): CallSessionSnapshot
    suspend fun active(conversationId: Long? = null): List<CallSessionSnapshot>
    suspend fun members(conversationId: Long): Set<Long> = emptySet()
    suspend fun memberNames(conversationId: Long): Map<Long, String> = emptyMap()
}

class HttpCallSessionApi(baseUrl: String, private val tokens: AuthTokenProvider) : CallSessionApi {
    private val base = baseUrl.trimEnd('/')

    override suspend fun invite(conversationId: Long, calleeId: Long, media: CallMedia) = snapshot("/calls/invite", JSONObject()
        .put("conversationId", conversationId).put("calleeId", calleeId).put("media", media.name.lowercase()))
    override suspend fun inviteGroup(conversationId: Long, participants: Set<Long>, media: CallMedia) = snapshot("/calls/group/invite", JSONObject()
        .put("conversationId", conversationId).put("participantIds", JSONArray(participants.toList())).put("media", media.name.lowercase()))
    override suspend fun answer(callId: String) = snapshot("/calls/answer", JSONObject().put("callId", callId))
    override suspend fun decline(callId: String) = snapshot("/calls/decline", JSONObject().put("callId", callId))
    override suspend fun end(callId: String) = snapshot("/calls/end", JSONObject().put("callId", callId))
    override suspend fun end(callId: String, reason: String) = snapshot("/calls/end", JSONObject().put("callId", callId).put("reason", reason))
    override suspend fun connected(callId: String) { snapshot("/calls/connected", JSONObject().put("callId", callId)) }
    override suspend fun heartbeatGroup(callId: String) { snapshot("/calls/group/${safeId(callId)}/heartbeat", JSONObject()) }
    override suspend fun joinGroup(callId: String) = snapshot("/calls/group/${safeId(callId)}/join", JSONObject())
    override suspend fun leaveGroup(callId: String) = snapshot("/calls/group/${safeId(callId)}/leave", JSONObject())
    override suspend fun declineGroup(callId: String) = snapshot("/calls/group/${safeId(callId)}/decline", JSONObject())
    override suspend fun get(callId: String) = CallSessionSnapshot.parse(request("/calls/${safeId(callId)}", null))
    override suspend fun active(conversationId: Long?): List<CallSessionSnapshot> {
        val array = JSONArray(request("/calls/active" + (conversationId?.let { "?conversationId=$it" } ?: ""), null))
        return (0 until array.length()).map { CallSessionSnapshot.fromJson(array.getJSONObject(it)) }
    }

    override suspend fun members(conversationId: Long): Set<Long> {
        require(conversationId > 0)
        val values = JSONArray(request("/conversations/$conversationId/members", null))
        return (0 until values.length()).mapNotNull { index ->
            val value = values.getJSONObject(index)
            value.optLong("userId").takeIf { it > 0 && value.optString("status") == "ACTIVE" }
        }.toSet()
    }

    override suspend fun memberNames(conversationId: Long): Map<Long, String> {
        val values = JSONArray(request("/conversations/$conversationId/members", null))
        return (0 until values.length()).mapNotNull { index ->
            val value = values.getJSONObject(index)
            val name = value.optString("displayName").takeIf { it.isNotBlank() && it != "null" } ?: return@mapNotNull null
            value.optLong("userId").takeIf { it > 0 }?.let { it to name }
        }.toMap()
    }

    private suspend fun snapshot(path: String, body: JSONObject) = CallSessionSnapshot.parse(request(path, body))
    private fun safeId(id: String): String {
        require(id.matches(Regex("[A-Za-z0-9-]{1,100}")))
        return id
    }

    private suspend fun request(path: String, body: JSONObject?): String = withContext(Dispatchers.IO) {
        var token = tokens.accessToken() ?: error("Sign in again to use calls")
        for(attempt in 0..1) {
            val connection = URI(base + path).toURL().openConnection() as HttpURLConnection
            try {
                connection.connectTimeout = 10_000
                connection.readTimeout = 15_000
                connection.requestMethod = if (body == null) "GET" else "POST"
                connection.setRequestProperty("Authorization", "Bearer $token")
                if (body != null) {
                    connection.doOutput = true
                    connection.setRequestProperty("Content-Type", "application/json")
                    connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
                }
                val status = connection.responseCode
                if(status == 401 && attempt == 0) {
                    connection.disconnect()
                    token = tokens.refreshAfterUnauthorized() ?: error("Sign in again to use calls")
                    continue
                }
                if (status !in 200..299) {
                    val code = connection.errorStream?.bufferedReader()?.use { it.readText().take(4096) }
                        ?.let { runCatching { JSONObject(it).optJSONObject("error")?.optString("code") }.getOrNull() }
                    error(code?.takeIf { it.isNotBlank() } ?: "Call request failed ($status)")
                }
                return@withContext connection.inputStream.bufferedReader().use { it.readText() }
            } finally {
                connection.disconnect()
            }
        }
        error("Call request unauthorized")
    }
}
