package vn.edu.hcmute.androidchat.feature.media.call

import android.content.Context
import android.graphics.SurfaceTexture
import android.view.TextureView
import org.webrtc.EglBase
import org.webrtc.EglRenderer
import org.webrtc.GlRectDrawer
import org.webrtc.VideoFrame
import org.webrtc.VideoSink
import java.util.concurrent.CountDownLatch
import java.util.concurrent.atomic.AtomicBoolean

/** Texture composition supports overlapping video and rounded PiP without SurfaceView z-order. */
internal class CallVideoTextureView(context: Context, private val sharedContext: EglBase.Context, private val label: String,
    private val onFirstFrame: () -> Unit = {}) :
    TextureView(context), TextureView.SurfaceTextureListener, VideoSink {
    private val renderer = EglRenderer("CallTexture-${System.identityHashCode(this)}")
    private val released = AtomicBoolean(false)
    private val acquired = CallEglContexts.acquire(sharedContext)
    private val firstFrame = AtomicBoolean(false)

    init {
        if (acquired) {
            renderer.init(sharedContext, EglBase.CONFIG_PLAIN, GlRectDrawer())
            surfaceTextureListener = this
        }
    }

    fun setMirror(mirror: Boolean) { if (acquired && !released.get()) renderer.setMirror(mirror) }
    fun resetFirstFrame() { firstFrame.set(false) }
    override fun onFrame(frame: VideoFrame) {
        if (!acquired || released.get()) return
        if (firstFrame.compareAndSet(false, true)) {
            android.util.Log.d("CallWebRtc", "first frame renderer=$label")
            post { if (!released.get()) onFirstFrame() }
        }
        renderer.onFrame(frame)
    }

    override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
        if (released.get()) return
        renderer.createEglSurface(surface)
        onSurfaceTextureSizeChanged(surface, width, height)
    }

    override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {
        if (!released.get() && height > 0) renderer.setLayoutAspectRatio(width.toFloat() / height)
    }

    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
        if (!released.get()) {
            val done = CountDownLatch(1)
            renderer.releaseEglSurface { done.countDown() }
            done.await()
        }
        return true
    }

    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) {}

    fun release() {
        if (!released.compareAndSet(false, true)) return
        surfaceTextureListener = null
        if (acquired) {
            renderer.release()
            CallEglContexts.releaseRenderer(sharedContext)
        }
    }
}
