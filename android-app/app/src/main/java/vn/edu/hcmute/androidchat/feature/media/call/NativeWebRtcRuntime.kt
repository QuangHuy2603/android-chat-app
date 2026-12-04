package vn.edu.hcmute.androidchat.feature.media.call

import android.content.Context
import org.webrtc.PeerConnectionFactory

internal object NativeWebRtcRuntime {
    private var initialized = false
    private val nativeThread = java.util.concurrent.atomic.AtomicReference<Thread>()
    private val executor = java.util.concurrent.Executors.newSingleThreadExecutor { task ->
        Thread(task, "CallNativeLifecycle").also { nativeThread.set(it) }
    }
    private val main by lazy { android.os.Handler(android.os.Looper.getMainLooper()) }
    val isNativeThread: Boolean get() = Thread.currentThread() === nativeThread.get()

    fun execute(block: () -> Unit) { executor.execute(block) }
    fun <T> call(block: () -> T): T = if (isNativeThread) block()
        else executor.submit(java.util.concurrent.Callable { block() }).get()
    fun deliver(block: () -> Unit) { main.post(block) }

    @Synchronized fun initialize(context: Context) {
        if (initialized) return
        PeerConnectionFactory.initialize(PeerConnectionFactory.InitializationOptions.builder(context.applicationContext).createInitializationOptions())
        initialized = true
    }
}
