package vn.edu.hcmute.androidchat.backend.media

import com.google.auth.oauth2.GoogleCredentials
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.messaging.AndroidConfig
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.MessagingErrorCode
import com.google.firebase.messaging.MulticastMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import java.time.Instant
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import org.slf4j.LoggerFactory
import java.io.File

interface PushNotificationSender {
    suspend fun sendToUsers(
        userIds: Set<Long>,
        title: String,
        body: String,
        data: Map<String, String>
    )
}

object NoopPushNotificationSender : PushNotificationSender {
    override suspend fun sendToUsers(
        userIds: Set<Long>,
        title: String,
        body: String,
        data: Map<String, String>
    ) = Unit
}

/**
 * Dispatches FCM data notifications via Firebase Admin SDK when credentials exist.
 * Safe no-op in unit tests or when `FIREBASE_CREDENTIALS_PATH` / `GOOGLE_APPLICATION_CREDENTIALS` is unset.
 */
class FirebaseAdminPushSender(
    private val registry: PushTokenRegistry,
    private val credentialsPath: String?
) : PushNotificationSender {

    private val logger = LoggerFactory.getLogger("FcmPushService")

    @Volatile
    private var initializedApp: FirebaseApp? = null

    @Volatile
    private var initAttempted: Boolean = false

    fun isConfigured(): Boolean = getOrInitMessaging() != null

    override suspend fun sendToUsers(
        userIds: Set<Long>,
        title: String,
        body: String,
        data: Map<String, String>
    ) {
        if (userIds.isEmpty()) return
        val messaging = getOrInitMessaging() ?: return
        val deviceTokens = registry.activeTokensForUsers(userIds)
            .map { it.token }
            .filter { it.isNotBlank() && !it.startsWith("android-local-") }
            .distinct()
        if (deviceTokens.isEmpty()) return

        val payloadData = buildMap {
            putAll(data)
            put("title", title)
            put("body", body)
        }

        withContext(Dispatchers.IO) {
            deviceTokens.chunked(500).forEach { batch ->
                val message = MulticastMessage.builder()
                    .addAllTokens(batch)
                    .putAllData(payloadData)
                    .setAndroidConfig(
                        AndroidConfig.builder()
                            .setPriority(AndroidConfig.Priority.HIGH)
                            .setTtl(if (data["type"] in setOf("call.invite", "call.group.invite")) {
                                data["expiresAt"]?.let { runCatching { java.time.Duration.between(Instant.now(), Instant.parse(it)).toMillis().coerceIn(1, 30_000) }.getOrNull() } ?: 30_000
                            } else 86_400_000)
                            .build()
                    )
                    .build()

                var response: com.google.firebase.messaging.BatchResponse? = null
                for (attempt in 0..2) {
                    response = runCatching { messaging.sendEachForMulticast(message) }.getOrNull()
                    if (response != null) break
                    if (attempt < 2) delay(250L * (attempt + 1))
                }
                val delivered = response ?: run {
                    logger.warn("FCM transport failed after bounded retries")
                    return@forEach
                }

                delivered.responses.forEachIndexed { idx, sendResp ->
                    if (!sendResp.isSuccessful) {
                        val code = sendResp.exception?.messagingErrorCode
                        if (code == MessagingErrorCode.UNREGISTERED || code == MessagingErrorCode.INVALID_ARGUMENT) {
                            registry.removeTokenByValue(batch[idx])
                        }
                    }
                }
            }
        }
    }

    private fun getOrInitMessaging(): FirebaseMessaging? {
        val existing = initializedApp
        if (existing != null) {
            return runCatching { FirebaseMessaging.getInstance(existing) }.getOrNull()
        }
        if (initAttempted) return null
        synchronized(this) {
            initializedApp?.let { app ->
                return runCatching { FirebaseMessaging.getInstance(app) }.getOrNull()
            }
            if (initAttempted) return null
            initAttempted = true

            val path = credentialsPath?.trim()?.takeIf { it.isNotEmpty() } ?: return null
            val credFile = File(path)
            if (!credFile.isFile || !credFile.canRead()) {
                logger.info("FCM disabled: credentials file not found at {}", path)
                return null
            }

            return runCatching {
                val appName = "android-chat-fcm"
                val app = FirebaseApp.getApps().firstOrNull { it.name == appName }
                    ?: credFile.inputStream().use { stream ->
                        val options = FirebaseOptions.builder()
                            .setCredentials(GoogleCredentials.fromStream(stream))
                            .build()
                        FirebaseApp.initializeApp(options, appName)
                    }
                initializedApp = app
                logger.info("FCM Admin SDK initialized from {}", credFile.name)
                FirebaseMessaging.getInstance(app)
            }.onFailure { err ->
                logger.warn("Failed to initialize Firebase Admin SDK: {}", err.message)
            }.getOrNull()
        }
    }
}

suspend fun dispatchOfflinePushEvent(
    sender: PushNotificationSender,
    offlineUserIds: Set<Long>,
    eventType: String,
    payload: JsonElement
) {
    if (offlineUserIds.isEmpty()) return
    val obj = payload as? JsonObject ?: return
    val eventData = mutableMapOf("type" to eventType)
    val targets: Set<Long>
    val title: String
    val body: String
    when {
        eventType in setOf("friend_request.created", "friend_request.updated") -> {
            val requestId = obj["requestId"]?.jsonPrimitive?.content ?: return
            val status = obj["status"]?.jsonPrimitive?.content ?: return
            val actor = obj["actorUserId"]?.jsonPrimitive?.longOrNull ?: return
            targets = offlineUserIds - actor
            eventData["eventId"] = "friend-request:$requestId:$status"
            eventData["requestId"] = requestId
            eventData["status"] = status
            title = "Lời mời kết bạn"
            body = when (status) {
                "PENDING" -> "Bạn có lời mời kết bạn mới"
                "ACCEPTED" -> "Lời mời kết bạn đã được chấp nhận"
                "REJECTED" -> "Lời mời kết bạn đã bị từ chối"
                else -> "Lời mời kết bạn đã được thu hồi"
            }
        }
        eventType == "message.created" -> {
            if (obj["type"]?.jsonPrimitive?.content == "SYSTEM") return
            val messageId = obj["id"]?.jsonPrimitive?.longOrNull ?: return
            val conversationId = obj["conversationId"]?.jsonPrimitive?.longOrNull ?: return
            targets = offlineUserIds - listOfNotNull(obj["senderId"]?.jsonPrimitive?.longOrNull).toSet()
            eventData["eventId"] = "message:$messageId"
            eventData["messageId"] = messageId.toString()
            eventData["conversationId"] = conversationId.toString()
            eventData["messageType"] = obj["type"]?.jsonPrimitive?.content.orEmpty()
            val senderName = obj["senderName"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() && it != "null" }
            val conversationTitle = obj["conversationTitle"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() && it != "null" }
            senderName?.let { eventData["senderName"] = it }
            conversationTitle?.let { eventData["conversationTitle"] = it }
            title = senderName ?: conversationTitle ?: "Tin nhắn mới"
            val messageType = obj["type"]?.jsonPrimitive?.content.orEmpty()
            val metadata = obj["metadata"] as? JsonObject
            val imageCount = (metadata?.get("imageCount")?.jsonPrimitive?.content?.toIntOrNull() ?: 1).coerceAtLeast(1)
            val many = imageCount > 1
            val action = when (messageType) {
                "IMAGE" -> if (many) "đã gửi nhiều ảnh" else "đã gửi 1 ảnh"
                "VIDEO" -> "đã gửi 1 video"
                else -> null
            }
            eventData["messageType"] = messageType
            if (messageType == "IMAGE") eventData["imageCount"] = imageCount.toString()
            body = if (action != null) "${senderName.orEmpty()} $action".trim().replaceFirstChar { it.titlecase() }
                else if (messageType == "FILE") obj["content"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }?.take(180) ?: "Tệp đính kèm"
                else "Bạn có tin nhắn mới"
        }
        eventType in setOf("call.invite", "call.group.invite", "call.accepted", "call.declined", "call.ended", "call.group.joined", "call.group.left", "call.group.declined") -> {
            val callId = obj["callId"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() } ?: return
            val revision = obj["revision"]?.jsonPrimitive?.longOrNull ?: 1
            targets = if (eventType in setOf("call.invite", "call.group.invite")) {
                offlineUserIds - listOfNotNull(obj["callerId"]?.jsonPrimitive?.longOrNull).toSet()
            } else offlineUserIds
            eventData["eventId"] = "call:$callId:$revision"
            eventData["callId"] = callId
            eventData["revision"] = revision.toString()
            eventData["media"] = obj["media"]?.jsonPrimitive?.content ?: "audio"
            eventData["mode"] = obj["mode"]?.jsonPrimitive?.content ?: "DIRECT"
            eventData["state"] = obj["state"]?.jsonPrimitive?.content.orEmpty()
            obj["calleeId"]?.jsonPrimitive?.longOrNull?.let { eventData["calleeId"] = it.toString() }
            obj["callerId"]?.jsonPrimitive?.longOrNull?.let { eventData["callerId"] = it.toString() }
            obj["outcome"]?.jsonPrimitive?.content?.let { eventData["outcome"] = it }
            obj["conversationId"]?.jsonPrimitive?.longOrNull?.let { eventData["conversationId"] = it.toString() }
            obj["expiresAt"]?.jsonPrimitive?.content?.takeIf { it != "null" }?.let { eventData["expiresAt"] = it }
            val callerName = obj["callerName"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() && it != "null" }
            callerName?.let { eventData["callerName"] = it }
            title = callerName ?: if (eventData["media"] == "video") "Cuộc gọi video" else "Cuộc gọi thoại"
            body = if (eventType.endsWith("invite")) "Bạn có cuộc gọi đến" else "Trạng thái cuộc gọi đã thay đổi"
        }
        else -> return
    }
    for (userId in targets) {
        sender.sendToUsers(setOf(userId), title, body, eventData + ("recipientUserId" to userId.toString()))
    }
}
