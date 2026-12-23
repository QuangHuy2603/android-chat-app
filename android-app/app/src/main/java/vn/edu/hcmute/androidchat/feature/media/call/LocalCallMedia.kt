package vn.edu.hcmute.androidchat.feature.media.call

import android.content.Context
import org.webrtc.AudioSource
import org.webrtc.AudioTrack
import org.webrtc.Camera2Enumerator
import org.webrtc.Camera1Enumerator
import org.webrtc.CameraEnumerator
import org.webrtc.CameraVideoCapturer
import org.webrtc.DefaultVideoDecoderFactory
import org.webrtc.DefaultVideoEncoderFactory
import org.webrtc.EglBase
import org.webrtc.MediaConstraints
import org.webrtc.PeerConnectionFactory
import org.webrtc.SurfaceTextureHelper
import org.webrtc.VideoCapturer
import org.webrtc.VideoSource
import org.webrtc.VideoTrack
import org.webrtc.audio.JavaAudioDeviceModule

class LocalCallMedia(context: Context, private val video: Boolean) {
    private val appContext = context.applicationContext
    val eglBase: EglBase = EglBase.create()
    internal val eglContext: EglBase.Context = CallEglContexts.register(eglBase)
    private val audioModule: JavaAudioDeviceModule
    val factory: PeerConnectionFactory
    private val audioSource: AudioSource
    val audioTrack: AudioTrack
    private var videoSource: VideoSource? = null
    private var capturer: VideoCapturer? = null
    private var texture: SurfaceTextureHelper? = null
    var videoTrack: VideoTrack? = null
        private set
    private var closed = false
    private var cameraRunning = false

    init {
        require(hasCallPermissions(appContext, if (video) CallMedia.VIDEO else CallMedia.AUDIO))
        NativeWebRtcRuntime.initialize(appContext)
        audioModule = JavaAudioDeviceModule.builder(appContext).createAudioDeviceModule()
        factory = PeerConnectionFactory.builder().setAudioDeviceModule(audioModule)
            .setVideoEncoderFactory(DefaultVideoEncoderFactory(eglBase.eglBaseContext, true, true))
            .setVideoDecoderFactory(DefaultVideoDecoderFactory(eglBase.eglBaseContext)).createPeerConnectionFactory()
        audioSource = factory.createAudioSource(MediaConstraints())
        audioTrack = factory.createAudioTrack("group_audio", audioSource)
        if (video) {
            try {
                val enumerator: CameraEnumerator = if (Camera2Enumerator.isSupported(appContext)) Camera2Enumerator(appContext) else Camera1Enumerator(true)
                val camera = enumerator.deviceNames.firstOrNull { enumerator.isFrontFacing(it) }
                    ?: enumerator.deviceNames.firstOrNull() ?: error("Camera unavailable")
                val capture = enumerator.createCapturer(camera, null) ?: error("Camera unavailable")
                capturer = capture
                val helper = SurfaceTextureHelper.create("GroupCamera", eglBase.eglBaseContext)
                texture = helper
                val source = factory.createVideoSource(capture.isScreencast)
                videoSource = source
                capture.initialize(helper, appContext, source.capturerObserver)
                videoTrack = factory.createVideoTrack("group_video", source)
                setCameraEnabled(true)
            } catch (failure: Exception) {
                close()
                throw failure
            }
        }
    }

    @Synchronized fun setMicEnabled(enabled: Boolean) {
        if (closed) return
        audioTrack.setEnabled(enabled)
        audioModule.setMicrophoneMute(!enabled)
    }

    @Synchronized fun setCameraEnabled(enabled: Boolean) {
        if (closed || !video) return
        videoTrack?.setEnabled(enabled)
        if (enabled && !cameraRunning) {
            capturer?.startCapture(640, 480, 15)
            cameraRunning = true
        } else if (!enabled && cameraRunning) {
            capturer?.stopCapture()
            cameraRunning = false
        }
    }

    @Synchronized fun switchCamera(onDone: ((Boolean) -> Unit)? = null) {
        if (closed) return
        val handler = if (onDone == null) null else object : CameraVideoCapturer.CameraSwitchHandler {
            override fun onCameraSwitchDone(isFrontCamera: Boolean) { onDone(isFrontCamera) }
            override fun onCameraSwitchError(errorDescription: String?) = Unit
        }
        (capturer as? CameraVideoCapturer)?.switchCamera(handler)
    }

    @Synchronized fun close() {
        if (closed) return
        closed = true
        NativeWebRtcRuntime.execute { disposeNative() }
    }

    private fun disposeNative() {
        CallVideoSinks.retire(videoTrack)
        runCatching { capturer?.stopCapture() }
        runCatching { capturer?.dispose() }
        runCatching { texture?.dispose() }
        runCatching { videoTrack?.dispose() }
        videoTrack = null
        runCatching { videoSource?.dispose() }
        runCatching { audioTrack.dispose() }
        runCatching { audioSource.dispose() }
        runCatching { factory.dispose() }
        runCatching { audioModule.release() }
        CallEglContexts.retire(eglContext)
    }
}
