package vn.edu.hcmute.androidchat.feature.contacts.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/** Only public lookup references are persisted; profile text/avatar are always revalidated. */
data class RecentContactRef(val id: Long, val username: String)
const val MAX_RECENT_CONTACTS = 12
fun visitedContacts(previous: List<RecentContactRef>, selected: RecentContactRef): List<RecentContactRef> =
    (listOf(selected) + previous).filter { it.id > 0 && it.username.matches(Regex("[a-z0-9_]{3,24}")) }
        .distinctBy { it.id }.take(MAX_RECENT_CONTACTS)

interface RecentContactHistory {
    suspend fun read(ownerUserId: Long): List<RecentContactRef>
    suspend fun visit(ownerUserId: Long, selected: RecentContactRef)
    suspend fun remove(ownerUserId: Long, targetUserId: Long)
}

class PreferencesRecentContactHistory(context: Context) : RecentContactHistory {
    private val prefs = context.applicationContext.getSharedPreferences("recent_search_contacts", Context.MODE_PRIVATE)
    private val mutex = Mutex()
    private fun key(owner: Long): String { require(owner > 0); return "user_$owner" }
    private fun readStored(owner: Long): List<RecentContactRef> = try {
        val array = JSONArray(prefs.getString(key(owner), "[]"))
        (0 until minOf(array.length(), MAX_RECENT_CONTACTS)).map { array.getJSONObject(it) }
            .map { RecentContactRef(it.getLong("id"), it.getString("username")) }
            .filter { it.id > 0 && it.username.matches(Regex("[a-z0-9_]{3,24}")) }.distinctBy { it.id }
    } catch (_: org.json.JSONException) { emptyList() }
    private fun writeStored(owner: Long, refs: List<RecentContactRef>) {
        val array = JSONArray()
        refs.forEach { array.put(JSONObject().put("id", it.id).put("username", it.username)) }
        check(prefs.edit().putString(key(owner), array.toString()).commit()) { "Recent history write failed" }
    }
    override suspend fun read(ownerUserId: Long) = withContext(Dispatchers.IO) {
        mutex.withLock { readStored(ownerUserId) }
    }
    override suspend fun visit(ownerUserId: Long, selected: RecentContactRef) = withContext(Dispatchers.IO) {
        mutex.withLock { writeStored(ownerUserId, visitedContacts(readStored(ownerUserId), selected)) }
    }
    override suspend fun remove(ownerUserId: Long, targetUserId: Long) = withContext(Dispatchers.IO) {
        mutex.withLock { writeStored(ownerUserId, readStored(ownerUserId).filterNot { it.id == targetUserId }) }
    }
}
