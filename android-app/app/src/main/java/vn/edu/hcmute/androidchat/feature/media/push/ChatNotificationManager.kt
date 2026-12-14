package vn.edu.hcmute.androidchat.feature.media.push

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import vn.edu.hcmute.androidchat.R
import java.time.Instant

class ChatNotificationManager(private val context: Context) {

    fun ensureChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return

        val messagesChannel = NotificationChannel(
            CHANNEL_MESSAGES,
            context.getString(R.string.stable_notification_messages),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.stable_notification_new_message)
            enableVibration(true)
        }

        val callsChannel = NotificationChannel(
            CHANNEL_CALLS,
            context.getString(R.string.stable_notification_calls),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.stable_notification_calls)
            enableVibration(true)
            setSound(android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_RINGTONE),
                android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                    .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
        }

        manager.createNotificationChannel(NotificationChannel(CHANNEL_FRIEND_REQUESTS,
            context.getString(R.string.ui09_friend_requests), NotificationManager.IMPORTANCE_HIGH))
        manager.createNotificationChannel(messagesChannel)
        manager.createNotificationChannel(callsChannel)
        // A new incoming-only channel is needed: Android does not update an existing channel sound.
        val oldCalls = manager.getNotificationChannel(CHANNEL_CALLS)
        manager.createNotificationChannel(NotificationChannel(CHANNEL_INCOMING_CALLS,
            context.getString(R.string.stable_notification_calls),
            if (oldCalls?.importance == NotificationManager.IMPORTANCE_NONE) NotificationManager.IMPORTANCE_NONE else NotificationManager.IMPORTANCE_HIGH
        ).apply {
            enableVibration(true)
            setSound(android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_RINGTONE),
                android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_NOTIFICATION_RINGTONE).build())
        })
    }

    fun hasNotificationPermission(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                return false
            }
        }
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    @SuppressLint("MissingPermission")
    fun showMessageNotification(
        conversationId: Long,
        senderName: String,
        messagePreview: String,
        notificationId: Int = conversationId.toInt(),
        eventId: String? = null,
        recipientUserId: Long? = null
    ): Boolean {
        val owner=vn.edu.hcmute.androidchat.feature.auth.data.KeystoreAuthSessionStore(context).read()?.user?.id ?: return false
        if (recipientUserId != null && recipientUserId != owner) return false
        if (eventId != null && !NotificationDelivery(context).claim(owner, eventId)) return false
        if (NotificationVisibility.foreground && NotificationVisibility.conversationId == conversationId) return false
        if(!vn.edu.hcmute.androidchat.feature.chat.data.DirectConversationPreferences(context).get(owner,conversationId).messagesEnabled())return false
        if (!hasNotificationPermission()) return false
        ensureChannels()

        val pendingIntent = createLaunchPendingIntent(
            requestCode = notificationId,
            conversationId = conversationId,
            callId = null
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_MESSAGES)
            .setSmallIcon(android.R.drawable.stat_notify_chat)
            .setContentTitle(senderName.ifBlank { context.getString(R.string.stable_notification_new_message) })
            .setContentText(messagePreview)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        NotificationManagerCompat.from(context).notify(notificationId, notification)
        return true
    }

    @SuppressLint("MissingPermission")
    fun showIncomingCallNotification(
        callId: String,
        callerName: String,
        conversationId: Long? = null,
        isVideo: Boolean = false,
        notificationId: Int = callId.hashCode(),
        expiresAt: String? = null,
        recipientUserId: Long? = null,
        eventId: String = "call:$callId"
    ): Boolean {
        val owner=vn.edu.hcmute.androidchat.feature.auth.data.KeystoreAuthSessionStore(context).read()?.user?.id ?: return false
        if (recipientUserId != null && recipientUserId != owner) return false
        if (expiresAt != null && runCatching { Instant.parse(expiresAt) <= Instant.now() }.getOrDefault(true)) return false
        if (!NotificationDelivery(context).claim(owner, eventId)) return false
        if (NotificationVisibility.foreground) return false
        if(conversationId!=null && conversationId>0) {
            val local=vn.edu.hcmute.androidchat.feature.chat.data.DirectConversationPreferences(context).get(owner,conversationId)
            if(!local.callsEnabled())return false
        }
        if (!hasNotificationPermission()) return false
        ensureChannels()

        val pendingIntent = createLaunchPendingIntent(
            requestCode = notificationId,
            conversationId = conversationId,
            callId = callId
        )

        val callTypeLabel = context.getString(if (isVideo) R.string.stable_notification_incoming_video else R.string.stable_notification_incoming_audio)
        val notification = NotificationCompat.Builder(context, CHANNEL_INCOMING_CALLS)
            .setSmallIcon(android.R.drawable.sym_call_incoming)
            .setContentTitle(callDisplayName(owner, conversationId, callerName).ifBlank { callTypeLabel })
            .setContentText(callTypeLabel)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setSound(android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_RINGTONE))
            .setVibrate(longArrayOf(0, 500, 1500))
            .setAutoCancel(true)
            .setOngoing(true)
            .setTimeoutAfter(expiresAt?.let { runCatching { (Instant.parse(it).toEpochMilli() - System.currentTimeMillis()).coerceAtLeast(1) }.getOrDefault(30_000) } ?: 30_000)
            .setContentIntent(pendingIntent)
            .build()

        NotificationManagerCompat.from(context).notify(notificationId, notification)
        return true
    }

    private fun callDisplayName(owner: Long, conversationId: Long?, fallback: String): String =
        conversationId?.takeIf { it > 0 }?.let {
            vn.edu.hcmute.androidchat.feature.chat.data.DirectConversationPreferences(context).get(owner, it)
                .alias.takeIf(String::isNotBlank)
        } ?: fallback

    @SuppressLint("MissingPermission")
    fun showMissedCallNotification(callId: String, callerName: String, conversationId: Long?, isVideo: Boolean,
        recipientUserId: Long?): Boolean {
        val owner = vn.edu.hcmute.androidchat.feature.auth.data.KeystoreAuthSessionStore(context).read()?.user?.id ?: return false
        if (recipientUserId != owner || !hasNotificationPermission()) return false
        if (conversationId != null && conversationId > 0) {
            val settings = vn.edu.hcmute.androidchat.feature.chat.data.DirectConversationPreferences(context).get(owner, conversationId)
            if (!settings.callsEnabled()) return false
        }
        if (!NotificationDelivery(context).claim(owner, "missed-call:$callId")) return false
        ensureChannels()
        cancelNotification(callId.hashCode())
        val notification = NotificationCompat.Builder(context, CHANNEL_CALLS)
            .setSmallIcon(android.R.drawable.sym_call_missed)
            .setContentTitle(callDisplayName(owner, conversationId, callerName).ifBlank { context.getString(R.string.stable_notification_calls) })
            .setContentText(context.getString(if (isVideo) R.string.call_missed_video else R.string.call_missed_audio))
            .setCategory(NotificationCompat.CATEGORY_MISSED_CALL).setAutoCancel(true)
            .setContentIntent(createLaunchPendingIntent(callId.hashCode(), conversationId, null)).build()
        NotificationManagerCompat.from(context).notify("missed-call", callId.hashCode(), notification)
        return true
    }

    @SuppressLint("MissingPermission")
    fun showFriendRequestNotification(requestId: String, status: String, eventId: String, recipientUserId: Long): Boolean {
        val owner = vn.edu.hcmute.androidchat.feature.auth.data.KeystoreAuthSessionStore(context).read()?.user?.id ?: return false
        if (owner != recipientUserId || !hasNotificationPermission()) return false
        if (!NotificationDelivery(context).claim(owner, eventId)) return false
        ensureChannels()
        val text = when (status) {
            "PENDING" -> R.string.friend_notification_new
            "ACCEPTED" -> R.string.friend_notification_accepted
            "REJECTED" -> R.string.friend_notification_rejected
            "CANCELED" -> R.string.friend_notification_canceled
            else -> return false
        }
        val id = "friend-request:$requestId".hashCode()
        val notification = NotificationCompat.Builder(context, CHANNEL_FRIEND_REQUESTS)
            .setSmallIcon(android.R.drawable.stat_notify_chat)
            .setContentTitle(context.getString(R.string.ui09_friend_requests))
            .setContentText(context.getString(text))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(createLaunchPendingIntent(id, null, null, recipientUserId))
            .build()
        NotificationManagerCompat.from(context).notify("friend-request", id, notification)
        return true
    }

    fun cancelNotification(notificationId: Int) {
        NotificationManagerCompat.from(context).cancel(notificationId)
    }

    fun cancelConversationNotification(conversationId: Long) {
        cancelNotification(conversationId.toInt())
    }

    private fun createLaunchPendingIntent(
        requestCode: Int,
        conversationId: Long?,
        callId: String?,
        friendRequestsUserId: Long? = null
    ): PendingIntent {
        val intent = (context.packageManager.getLaunchIntentForPackage(context.packageName)
            ?: Intent(Intent.ACTION_MAIN).setPackage(context.packageName)).apply {
            if (friendRequestsUserId != null) putExtra(EXTRA_FRIEND_REQUESTS_USER_ID, friendRequestsUserId)
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (conversationId != null && conversationId > 0L) {
                putExtra(EXTRA_CONVERSATION_ID, conversationId)
            }
            if (!callId.isNullOrBlank()) {
                putExtra(EXTRA_CALL_ID, callId)
            }
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    companion object {
        const val CHANNEL_FRIEND_REQUESTS = "friend_requests"
        const val EXTRA_FRIEND_REQUESTS_USER_ID = "extra_friend_requests_user_id"
        const val CHANNEL_MESSAGES = "chat_messages"
        const val CHANNEL_CALLS = "chat_calls"
        const val CHANNEL_INCOMING_CALLS = "chat_incoming_calls_v2"
        const val EXTRA_CONVERSATION_ID = "extra_conversation_id"
        const val EXTRA_CALL_ID = "extra_call_id"
    }
}
