package vn.edu.hcmute.androidchat.feature.media.call

internal object CameraStateMessage {
    fun encode(enabled: Boolean): String = if (enabled) "camera:on" else "camera:off"
    fun decode(raw: String): Boolean? = when (raw) {
        "camera:on" -> true
        "camera:off" -> false
        else -> null
    }
}
