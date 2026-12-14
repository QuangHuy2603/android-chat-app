package vn.edu.hcmute.androidchat.feature.media.call

import org.junit.Assert.*
import org.junit.Test

class CameraStateMessageTest {
    @Test fun acceptsOnlyCameraStateMessages() {
        assertEquals(true, CameraStateMessage.decode(CameraStateMessage.encode(true)))
        assertEquals(false, CameraStateMessage.decode(CameraStateMessage.encode(false)))
        listOf("", "camera:unknown", "camera:on:off", "END", "camera:ON").forEach {
            assertNull(CameraStateMessage.decode(it))
        }
    }
}
