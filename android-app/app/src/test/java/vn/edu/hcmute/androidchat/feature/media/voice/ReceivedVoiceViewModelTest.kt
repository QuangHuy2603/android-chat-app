package vn.edu.hcmute.androidchat.feature.media.voice

import java.nio.file.Files
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.Assert.*
import org.junit.Test

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class ReceivedVoiceViewModelTest {
    private class Player : VoicePlayback {
        var plays = 0; var pauses = 0; var resumes = 0
        override fun play(path: String, onCompleted: () -> Unit) { plays++ }
        override fun pause() { pauses++ }
        override fun resume() { resumes++ }
        override fun stop() = Unit
        override fun currentPositionMs() = 1700L
    }

    @Test fun pauseAndResumeDoNotDownloadOrRestartTheReceivedVoice() = runTest {
        val player = Player()
        val dispatcher = StandardTestDispatcher(testScheduler)
        val vm = ReceivedVoiceViewModel(player, dispatcher, dispatcher)
        val file = Files.createTempFile("received-voice", ".m4a").toFile().apply { writeBytes(byteArrayOf(1)) }
        try {
            vm.toggle("m1") { file }; advanceUntilIdle()
            vm.toggle("m1") { error("Paused voice must not download again") }
            assertFalse(vm.state.value.playing)
            assertEquals(1700L, vm.positionMs())
            vm.toggle("m1") { error("Resumed voice must reuse its player") }
            assertTrue(vm.state.value.playing)
            assertEquals(1, player.plays); assertEquals(1, player.pauses); assertEquals(1, player.resumes)
            vm.stop()
        } finally { file.delete() }
    }

    @Test fun slowCancelledDownloadCannotReplaceTheNextVoice() = runTest {
        val player = Player()
        val dispatcher = StandardTestDispatcher(testScheduler)
        val vm = ReceivedVoiceViewModel(player, dispatcher, dispatcher)
        val slow = CompletableDeferred<java.io.File?>()
        val file = Files.createTempFile("received-voice", ".m4a").toFile().apply { writeBytes(byteArrayOf(1)) }
        try {
            vm.toggle("old") { withContext(NonCancellable) { slow.await() } }; runCurrent()
            vm.toggle("new") { file }; runCurrent()
            slow.complete(file); advanceUntilIdle()
            assertEquals("new", vm.state.value.messageId)
            assertEquals(1, player.plays)
            vm.stop()
        } finally { file.delete() }
    }
}
