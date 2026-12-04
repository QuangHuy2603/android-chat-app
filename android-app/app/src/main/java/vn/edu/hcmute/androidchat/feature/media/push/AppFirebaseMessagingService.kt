package vn.edu.hcmute.androidchat.feature.media.push

import android.content.Context
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import vn.edu.hcmute.androidchat.R
import vn.edu.hcmute.androidchat.feature.auth.data.KeystoreAuthSessionStore

/**
 * Handles Firebase Cloud Messaging token refreshes and background/terminated push payloads.
 */
class AppFirebaseMessagingService : FirebaseMessagingService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        val trimmed = token.trim()
        if (trimmed.isBlank()) return

        getSharedPreferences("device_push_registrar", Context.MODE_PRIVATE)
            .edit()
            .putString("last_token", trimmed)
            .apply()

        val activeRegistrar = DevicePushRegistrar.activeInstance
        if (activeRegistrar != null) {
            activeRegistrar.cacheTokenLocally(trimmed)
            serviceScope.launch {
                runCatching { activeRegistrar.registerToken(trimmed, enabled = true) }
            }
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val data = message.data
        val payloadType = data["type"].orEmpty()
        val notifier = ChatNotificationManager(applicationContext)
        val owner = KeystoreAuthSessionStore(applicationContext).read()?.user?.id ?: return
        val recipient = data["recipientUserId"]?.toLongOrNull() ?: return
        if (owner != recipient) return
        if (payloadType in setOf("call.accepted", "call.ended", "call.declined", "call.expired", "call.group.ended")) {
            data["callId"]?.let { notifier.cancelNotification(it.hashCode()) }
            if (data["calleeId"]?.toLongOrNull() == owner && (data["state"] == "EXPIRED" || data["outcome"] == "MISSED")) {
                data["callId"]?.let { notifier.showMissedCallNotification(it, data["callerName"].orEmpty(),
                    data["conversationId"]?.toLongOrNull(), data["media"].equals("video", true), owner) }
            }
            return
        }

        if (payloadType == "call.invite" || payloadType == "call.group.invite") {
            val callId = data["callId"].orEmpty()
            if (callId.isBlank()) return
            val callerName = data["callerName"]?.takeIf { it.isNotBlank() }
                ?: data["title"] ?: message.notification?.title ?: getString(R.string.stable_notification_calls)
            val conversationId = data["conversationId"]?.toLongOrNull()
            val isVideo = data["media"].equals("video", ignoreCase = true)
            notifier.showIncomingCallNotification(
                callId = callId,
                callerName = callerName,
                conversationId = conversationId,
                isVideo = isVideo,
                recipientUserId = recipient,
                expiresAt = data["expiresAt"],
                eventId = data["eventId"] ?: "call:$callId"
            )
            return
        }

        if (payloadType in setOf("friend_request.created", "friend_request.updated")) {
            val requestId = data["requestId"] ?: return
            val status = data["status"] ?: return
            notifier.showFriendRequestNotification(requestId, status,
                data["eventId"] ?: "friend-request:$requestId:$status", recipient)
            return
        }
        if (payloadType != "message.created") return
        val conversationId = data["conversationId"]?.toLongOrNull() ?: 0L
        val title = data["senderName"]?.takeIf { it.isNotBlank() }
            ?: data["conversationTitle"]?.takeIf { it.isNotBlank() }
            ?: data["title"] ?: message.notification?.title ?: getString(R.string.stable_notification_new_message)
        val mediaType = runCatching { vn.edu.hcmute.androidchat.feature.chat.model.MessageType.valueOf(data["messageType"].orEmpty()) }.getOrNull()
        val body = if (mediaType == vn.edu.hcmute.androidchat.feature.chat.model.MessageType.IMAGE || mediaType == vn.edu.hcmute.androidchat.feature.chat.model.MessageType.VIDEO) {
            vn.edu.hcmute.androidchat.feature.chat.model.ChatMessageFormatter.preview(
                requireNotNull(mediaType), null,
                org.json.JSONObject().put("imageCount", data["imageCount"]?.toIntOrNull() ?: 1).toString(),
                data["senderName"]
            )
        } else data["body"] ?: message.notification?.body ?: getString(R.string.stable_notification_new_message)
        if (conversationId > 0L) {
            notifier.showMessageNotification(
                conversationId = conversationId,
                senderName = title,
                messagePreview = body,
                recipientUserId = recipient,
                eventId = data["eventId"] ?: message.messageId
            )
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }
}
