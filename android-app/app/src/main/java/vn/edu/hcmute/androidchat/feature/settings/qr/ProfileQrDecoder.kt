package vn.edu.hcmute.androidchat.feature.settings.qr

import android.content.ContentResolver
import android.graphics.BitmapFactory
import android.net.Uri
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import java.io.ByteArrayOutputStream

/** Only AndroidChat profile links may enter the authenticated resolver. */
fun isProfileQrPayload(value: String): Boolean {
    val match = Regex("androidchat://profile/([1-9][0-9]*)").matchEntire(value.trim()) ?: return false
    return match.groupValues[1].toLongOrNull()?.let { it > 0 } == true
}

private fun reader() = MultiFormatReader().apply {
    setHints(mapOf(DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE), DecodeHintType.TRY_HARDER to true))
}

internal fun decodeQrLuma(bytes: ByteArray, width: Int, height: Int): String? = runCatching {
    val source = PlanarYUVLuminanceSource(bytes, width, height, 0, 0, width, height, false)
    reader().decodeWithState(BinaryBitmap(HybridBinarizer(source))).text
}.getOrNull()

internal fun decodeQrImage(resolver: ContentResolver, uri: Uri): String? {
    // Bound both encoded input and decoded pixels; gallery images can be very large.
    val bytes = resolver.openInputStream(uri)?.use { input ->
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(16 * 1024)
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            require(output.size() + count <= 32 * 1024 * 1024) { "Image too large" }
            output.write(buffer, 0, count)
        }
        output.toByteArray()
    } ?: return null
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    var sample = 1
    while (bounds.outWidth / sample > 2048 || bounds.outHeight / sample > 2048) sample *= 2
    val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return null
    return try {
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        val source = RGBLuminanceSource(bitmap.width, bitmap.height, pixels)
        runCatching { reader().decodeWithState(BinaryBitmap(HybridBinarizer(source))).text }.getOrNull()
    } finally {
        bitmap.recycle()
    }
}
