package vn.edu.hcmute.androidchat.feature.media.push

import android.content.Context

object NotificationVisibility {
    @Volatile var foreground: Boolean = false
    @Volatile var conversationId: Long? = null
}

internal class NotificationDelivery(context: Context) {
    private val prefs = context.getSharedPreferences("notification_delivery", Context.MODE_PRIVATE)

    fun claim(owner: Long, eventId: String): Boolean = synchronized(lock) {
        if (eventId.isBlank()) return@synchronized true
        val key = "$owner:$eventId"
        val seen = prefs.getStringSet("events", emptySet()).orEmpty()
        if (key in seen) return@synchronized false
        prefs.edit().putStringSet("events", (seen.toList().takeLast(511) + key).toSet()).commit()
    }

    companion object { private val lock = Any() }
}
