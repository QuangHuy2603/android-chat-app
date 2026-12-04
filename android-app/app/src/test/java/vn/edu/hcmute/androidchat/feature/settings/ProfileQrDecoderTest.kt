package vn.edu.hcmute.androidchat.feature.settings

import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import org.junit.Assert.*
import org.junit.Test
import vn.edu.hcmute.androidchat.feature.settings.qr.decodeQrLuma
import vn.edu.hcmute.androidchat.feature.settings.qr.isProfileQrPayload

class ProfileQrDecoderTest {
    @Test fun generatedProfileCodeDecodesFromCameraLuminance() {
        val payload = "androidchat://profile/104"
        val matrix = QRCodeWriter().encode(payload, BarcodeFormat.QR_CODE, 384, 384)
        val pixels = ByteArray(matrix.width * matrix.height) { i ->
            if (matrix[i % matrix.width, i / matrix.width]) 0.toByte() else 255.toByte()
        }
        val decoded = decodeQrLuma(pixels, matrix.width, matrix.height)
        assertEquals(payload, decoded)
        assertTrue(isProfileQrPayload(decoded!!))
        val rotated = ByteArray(pixels.size)
        for (y in 0 until matrix.height) for (x in 0 until matrix.width) {
            rotated[x * matrix.height + matrix.height - 1 - y] = pixels[y * matrix.width + x]
        }
        assertEquals(payload, decodeQrLuma(rotated, matrix.height, matrix.width))
        assertNull(decodeQrLuma(ByteArray(128 * 128) { 255.toByte() }, 128, 128))
    }

    @Test fun linksMustIdentifyExactlyOnePositiveProfileId() {
        assertTrue(isProfileQrPayload(" androidchat://profile/104 \n"))
        listOf("https://example.test/profile/104", "androidchat://profile/0", "androidchat://profile/-1",
            "androidchat://profile/104/path", "androidchat://profile/104?token=secret",
            "androidchat://profile/9223372036854775808", "androidchat://profile/104\nhttps://example.test").forEach {
            assertFalse(it, isProfileQrPayload(it))
        }
    }
}
