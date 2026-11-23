package vn.edu.hcmute.androidchat.feature.chat.data

import android.content.Context
import java.time.ZonedDateTime

/** Device-local presentation preferences. No credentials or peer profile fields. */
data class DirectConversationSettings(
    val alias:String="", val muteUntil:Long=0, val callAlerts:Boolean=true,
    val hidden:Boolean=false, val deleted:Boolean=false
) {
    fun messagesEnabled(now:Long=System.currentTimeMillis()) = !hidden && (muteUntil==0L || muteUntil<=now)
}

enum class MuteDuration { HOUR, FOUR_HOURS, MORNING, FOREVER;
    fun until(now:ZonedDateTime=ZonedDateTime.now()):Long = when(this) {
        HOUR -> now.plusHours(1).toInstant().toEpochMilli()
        FOUR_HOURS -> now.plusHours(4).toInstant().toEpochMilli()
        MORNING -> now.withHour(8).withMinute(0).withSecond(0).withNano(0).let { if(it<=now)it.plusDays(1)else it }.toInstant().toEpochMilli()
        FOREVER -> Long.MAX_VALUE
    }
}

interface DirectConversationStore {
    fun get(owner:Long,id:Long):DirectConversationSettings
    fun set(owner:Long,id:Long,value:DirectConversationSettings)
}

class DirectConversationPreferences(context:Context):DirectConversationStore {
    private val prefs=context.applicationContext.getSharedPreferences("direct_conversation_settings",Context.MODE_PRIVATE)
    private fun key(owner:Long,id:Long):String {require(owner>0 && id>0);return "$owner:$id:"}
    override fun get(owner:Long,id:Long):DirectConversationSettings {
        val k=key(owner,id)
        return DirectConversationSettings(prefs.getString(k+"alias","").orEmpty(),prefs.getLong(k+"mute",0),prefs.getBoolean(k+"calls",true),prefs.getBoolean(k+"hidden",false),prefs.getBoolean(k+"deleted",false))
    }
    override fun set(owner:Long,id:Long,value:DirectConversationSettings) {
        val k=key(owner,id)
        prefs.edit().putString(k+"alias",value.alias.trim().take(80)).putLong(k+"mute",value.muteUntil)
            .putBoolean(k+"calls",value.callAlerts).putBoolean(k+"hidden",value.hidden).putBoolean(k+"deleted",value.deleted).apply()
    }
}
