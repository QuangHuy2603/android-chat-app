package vn.edu.hcmute.androidchat.feature.media.call

import org.webrtc.EglBase
import java.util.IdentityHashMap

/** Keep the shared EGL owner alive until its last UI renderer has finished releasing. */
internal object CallEglContexts {
    private data class Entry(val egl: EglBase, var renderers: Int = 0, var retired: Boolean = false)
    private val entries = IdentityHashMap<EglBase.Context, Entry>()

    @Synchronized fun register(egl: EglBase): EglBase.Context = egl.eglBaseContext.also {
        entries[it] = Entry(egl)
    }

    @Synchronized fun acquire(context: EglBase.Context): Boolean {
        val entry = entries[context] ?: return false
        if (entry.retired) return false
        entry.renderers++
        return true
    }

    @Synchronized fun releaseRenderer(context: EglBase.Context) {
        val entry = entries[context] ?: return
        entry.renderers--
        releaseIfUnused(context, entry)
    }

    @Synchronized fun retire(context: EglBase.Context?) {
        if (context == null) return
        val entry = entries[context] ?: return
        entry.retired = true
        releaseIfUnused(context, entry)
    }

    private fun releaseIfUnused(context: EglBase.Context, entry: Entry) {
        if (!entry.retired || entry.renderers != 0) return
        entries.remove(context)
        NativeWebRtcRuntime.execute { entry.egl.release() }
    }
}
