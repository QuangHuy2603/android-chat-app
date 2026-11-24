package vn.edu.hcmute.androidchat.qa

import android.os.Bundle
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import vn.edu.hcmute.androidchat.feature.auth.data.*
import vn.edu.hcmute.androidchat.feature.auth.session.AuthSessionManager
import vn.edu.hcmute.androidchat.feature.media.data.*
import vn.edu.hcmute.androidchat.feature.chat.data.*
import vn.edu.hcmute.androidchat.feature.chat.model.MessageType
import vn.edu.hcmute.androidchat.feature.chat.model.WsConnectionState
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.UUID

/** Explicit A71/localhost QA integration. Does not launch or fake an Android picker UI. */
class Phase8MediaDeviceTest {
    private fun hash(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes)
        .joinToString("") { "%02x".format(it) }

    @Test fun contentResolverProductionRepositoryUploadChatAndDownload() = runBlocking {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        assertEquals(0, android.os.Process.myUid() / 100000)
        val store = KeystoreAuthSessionStore(context)
        val credentials = requireNotNull(store.read()) { "QA login required" }
        assertEquals("Expected established synthetic QA user", 11L, credentials.user.id)
        assertTrue(credentials.user.email.orEmpty().endsWith("@example.invalid"))
        // Instrumentation startup force-stops the target and drops old transient URI grants.
        // Ask the separate provider-owner test activity for four fresh exact grants after startup.
        fun fixtureAccess(operation: String) {
            context.startActivity(android.content.Intent().setClassName("vn.edu.hcmute.androidchat.test",
                "vn.edu.hcmute.androidchat.qa.Phase8QaActivity")
                .putExtra("operation", operation).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
        }
        val session = AuthSessionManager(store, AuthHttpApi(UrlConnectionAuthTransport(BASE, true)))
        val token = requireNotNull(session.accessToken())
        fun get(path: String): Pair<Int, ByteArray> {
            val c = URL(BASE + path).openConnection() as HttpURLConnection
            try {
                c.connectTimeout = 10000; c.readTimeout = 15000; c.instanceFollowRedirects = false
                c.setRequestProperty("Authorization", "Bearer $token")
                val status = c.responseCode
                return status to (if (status in 200..299) c.inputStream else c.errorStream).use { it.readBytes() }
            } finally { c.disconnect() }
        }
        val conversations = get("/conversations")
        assertEquals(200, conversations.first)
        val list = JSONObject(String(conversations.second)).getJSONArray("items")
        assertTrue((0 until list.length()).any {
            val c = list.getJSONObject(it)
            c.getLong("id") == 6L && c.getLong("peerUserId") == 9L && c.getString("name") == "QA PC Peer"
        })
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val ws = OkHttpChatWebSocketClient(scope = scope)
        try {
            fixtureAccess("grant")
            withTimeout(5000) {
                while (context.checkUriPermission(Phase8FixtureProvider.uri("QA7_test_image.jpg"), android.os.Process.myPid(),
                    android.os.Process.myUid(), android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) != android.content.pm.PackageManager.PERMISSION_GRANTED) delay(50)
            }
            ws.connect("ws://127.0.0.1:18080/ws/chat", token)
            withTimeout(15000) { ws.connectionState.first { it == WsConnectionState.CONNECTED } }
            val repository = StreamMediaRepository(AndroidMediaSource(context.contentResolver),
                HttpMediaUploadService(URL("$BASE/media/upload")) { requireNotNull(session.accessToken()) })
            val results = JSONArray()
            for ((name, mime) in Phase8FixtureProvider.TYPES) {
                val uri = Phase8FixtureProvider.uri(name)
                val expected = instrumentation.context.assets.open("phase8/$name").use { it.readBytes() }
                val selected = repository.select(uri.toString())
                try {
                    assertEquals(name, selected.name); assertEquals(mime, selected.mimeType)
                    assertEquals(expected.size.toLong(), selected.byteSize)
                    val progress = mutableListOf<Long>()
                    val upload = repository.upload(selected, 6L) { progress.add(it) }
                    assertEquals(0L, progress.first()); assertEquals(expected.size.toLong(), progress.last())
                    assertTrue(progress.zipWithNext().all { (a,b) -> a <= b })
                    val clientId = UUID.randomUUID().toString()
                    val ack = async(start = CoroutineStart.UNDISPATCHED) {
                        withTimeout(15000) { ws.events.first { it is ChatServerEvent.MessageAck && it.clientMessageId == clientId } as ChatServerEvent.MessageAck }
                    }
                    assertTrue(ws.sendMessage(clientId, 6L, "QA8-MEDIA-$name", if (mime.startsWith("image/")) MessageType.IMAGE else MessageType.FILE,
                        mediaRef = upload.mediaId, metadataJson = JSONObject().put("fileName", name).put("mimeType", mime).put("byteSize", expected.size).toString()))
                    val accepted = ack.await()
                    assertEquals("ACCEPTED", accepted.status)
                    val metadata = get("/media/${upload.mediaId}")
                    assertEquals(200, metadata.first)
                    val json = JSONObject(String(metadata.second))
                    assertEquals(mime, json.getString("mimeType")); assertEquals(expected.size.toLong(), json.getLong("byteSize"))
                    val downloaded = get("/media/${upload.mediaId}/download")
                    assertEquals(200, downloaded.first); assertEquals(hash(expected), hash(downloaded.second))
                    val result = JSONObject().put("name", name).put("mimeType", mime).put("bytes", expected.size)
                        .put("mediaId", upload.mediaId).put("messageId", accepted.messageId)
                        .put("sha256", hash(expected)).put("downloadSha256", hash(downloaded.second))
                        .put("progressMonotonic", true).put("temporaryUri", !selected.hasPersistedReadPermission)
                    results.put(result)
                    instrumentation.sendStatus(0, Bundle().apply { putString("phase8_media", result.toString()) })
                } finally { repository.release(selected) }
            }
            assertEquals(4, results.length())
            // Unknown URI is denied rather than resolving arbitrary paths.
            try {
                repository.select("content://${Phase8FixtureProvider.AUTHORITY}/fixture/not-a-fixture.txt")
                fail("Unexpected access outside exact URI grants")
            } catch (_: java.lang.SecurityException) { /* Android enforces no grant. */ }
        } finally { ws.disconnect(); scope.cancel(); fixtureAccess("cleanup") }
    }
    companion object { private const val BASE = "http://127.0.0.1:18080" }
}
