package vn.edu.hcmute.androidchat.feature.media.voice

import androidx.lifecycle.ViewModel
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ReceivedVoiceState(val messageId: String? = null, val playing: Boolean = false,
    val loading: Boolean = false, val failed: Boolean = false)

class ReceivedVoiceViewModel(private val playback: VoicePlayback,
    dispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
    private val playbackDispatcher: CoroutineDispatcher = Dispatchers.IO) : ViewModel() {
    private val scope = CoroutineScope(SupervisorJob() + dispatcher)
    private val mutable = MutableStateFlow(ReceivedVoiceState())
    val state = mutable.asStateFlow()
    @Volatile private var generation = 0L
    private val playbackLock = Any()
    private var loading: Job? = null

    fun toggle(messageId: String, loadFile: suspend () -> File?) {
        val current = mutable.value
        if (current.messageId == messageId && !current.loading && !current.failed) {
            runCatching {
                synchronized(playbackLock) { if (current.playing) playback.pause() else playback.resume() }
                mutable.value = current.copy(playing = !current.playing)
            }.onFailure { stop(); mutable.value = ReceivedVoiceState(failed = true) }
            return
        }
        stop()
        val request = generation
        mutable.value = ReceivedVoiceState(messageId, loading = true)
        loading = scope.launch {
            try {
                val file = loadFile() ?: error("Voice file unavailable")
                if (request != generation) return@launch
                require(file.length() > 0)
                withContext(playbackDispatcher) {
                    synchronized(playbackLock) {
                        if (request == generation) playback.play(file.absolutePath) {
                            if (request == generation) mutable.value = ReceivedVoiceState()
                        }
                    }
                }
                if (request == generation) mutable.value = ReceivedVoiceState(messageId, playing = true)
            } catch (cancel: CancellationException) { throw cancel }
            catch (_: Exception) { if (request == generation) { playback.stop(); mutable.value = ReceivedVoiceState(failed = true) } }
        }
    }

    fun positionMs() = playback.currentPositionMs()
    fun durationMs() = playback.totalDurationMs()
    fun stop() {
        generation++
        loading?.cancel()
        synchronized(playbackLock) { playback.stop() }
        mutable.value = ReceivedVoiceState()
    }

    override fun onCleared() { stop(); scope.cancel() }
}
