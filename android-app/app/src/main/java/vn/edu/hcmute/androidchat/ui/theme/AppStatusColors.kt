package vn.edu.hcmute.androidchat.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.material3.ColorScheme

/** App-level semantic success roles; derived from the resolved scheme, never device dark-mode state. */
internal object AppStatusColors {
    val success: Color @Composable @ReadOnlyComposable get() =
        if (MaterialTheme.colorScheme.background.luminance() < 0.5f) Color(0xFF81C995) else Color(0xFF176B32)
    val successContainer: Color @Composable @ReadOnlyComposable get() =
        if (MaterialTheme.colorScheme.background.luminance() < 0.5f) Color(0xFF163C25) else Color(0xFFE7F4EA)
    val onSuccessContainer: Color @Composable @ReadOnlyComposable get() =
        if (MaterialTheme.colorScheme.background.luminance() < 0.5f) Color(0xFFB6F2C6) else Color(0xFF0E5124)
}

/** Solid user-selected wallpaper tints keep their hue, while app chrome follows the resolved theme. */
internal fun resolveWallpaperBackground(argb: Long?, scheme: ColorScheme): Color {
    val selected = argb?.let { Color(it) } ?: return scheme.background
    return if (scheme.background.luminance() < 0.5f) {
        selected.copy(alpha = 0.12f).compositeOver(scheme.background)
    } else selected
}
