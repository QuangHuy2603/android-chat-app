package vn.edu.hcmute.androidchat.feature.media.call

import org.webrtc.VideoSink
import org.webrtc.VideoTrack
import java.util.WeakHashMap

/** Detach renderers before native tracks are freed; late Compose disposal is then harmless. */
internal object CallVideoSinks {
    private val sinks = WeakHashMap<VideoTrack, MutableSet<VideoSink>>()
    private val retired = WeakHashMap<VideoTrack, Boolean>()

    @Synchronized fun attach(track: VideoTrack, sink: VideoSink) {
        if (retired.containsKey(track)) return
        if (sinks.getOrPut(track) { mutableSetOf() }.add(sink)) track.addSink(sink)
    }

    @Synchronized fun detach(track: VideoTrack, sink: VideoSink) {
        if (sinks[track]?.remove(sink) == true) track.removeSink(sink)
    }

    @Synchronized fun retire(track: VideoTrack?) {
        if (track == null || retired.put(track, true) == true) return
        sinks.remove(track)?.forEach { track.removeSink(it) }
    }
}
