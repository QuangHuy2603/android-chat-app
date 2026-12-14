package vn.edu.hcmute.androidchat.feature.media.call

import android.content.Context
import android.media.AudioManager
import android.media.Ringtone
import android.media.RingtoneManager
import android.media.ToneGenerator
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import vn.edu.hcmute.androidchat.feature.chat.data.DirectConversationPreferences

/** Only the resumed call screen owns tones; background alerts belong to notifications. */
internal class CallTonePlayer(context: Context) {
    private val app = context.applicationContext
    private val audio = app.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val vibrator = app.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
    private val handler = Handler(Looper.getMainLooper())
    private var ringtone: Ringtone? = null
    private var ringback: ToneGenerator? = null
    private var active = false

    fun start(incoming: Boolean) {
        stop()
        active = true
        runCatching {
            if (incoming) {
                if (audio.ringerMode == AudioManager.RINGER_MODE_NORMAL) {
                    ringtone = RingtoneManager.getRingtone(app, RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE))
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) ringtone?.isLooping = true
                    ringtone?.play()
                    // Older devices do not expose Ringtone.isLooping.
                    handler.post(object : Runnable {
                        override fun run() {
                            if (!active) return
                            if (ringtone?.isPlaying == false) ringtone?.play()
                            handler.postDelayed(this, 1000)
                        }
                    })
                }
                if (audio.ringerMode != AudioManager.RINGER_MODE_SILENT && vibrator.hasVibrator()) {
                    val pattern = longArrayOf(0, 500, 1500)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) vibrator.vibrate(VibrationEffect.createWaveform(pattern, 0))
                    else { @Suppress("DEPRECATION") vibrator.vibrate(pattern, 0) }
                }
            } else {
                ringback = ToneGenerator(AudioManager.STREAM_VOICE_CALL, 35)
                handler.post(object : Runnable {
                    override fun run() {
                        if (!active) return
                        ringback?.startTone(ToneGenerator.TONE_SUP_RINGTONE, 1000)
                        handler.postDelayed(this, 4000)
                    }
                })
            }
        }.onFailure { stop() }
        // Never leave a tone running if an expiry snapshot is delayed or lost.
        handler.postDelayed({ stop() }, 30_000)
    }

    fun stop() {
        active = false
        handler.removeCallbacksAndMessages(null)
        runCatching { ringtone?.stop() }; ringtone = null
        runCatching { ringback?.stopTone(); ringback?.release() }; ringback = null
        runCatching { vibrator.cancel() }
    }
}

@Composable
internal fun CallToneEffect(callId: String?, conversationId: Long?, localId: Long?, incoming: Boolean, outgoing: Boolean) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(callId, conversationId, localId, incoming, outgoing, lifecycle) {
        val player = CallTonePlayer(context)
        fun update() {
            val allowed = localId != null && conversationId != null &&
                DirectConversationPreferences(context).get(localId, conversationId).callsEnabled()
            if (callId != null && (incoming || outgoing) && allowed && lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) player.start(incoming)
            else player.stop()
        }
        val observer = LifecycleEventObserver { _, _ -> update() }
        lifecycle.addObserver(observer)
        update()
        onDispose { lifecycle.removeObserver(observer); player.stop() }
    }
}
