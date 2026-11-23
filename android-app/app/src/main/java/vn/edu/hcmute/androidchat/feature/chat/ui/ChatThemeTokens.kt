package vn.edu.hcmute.androidchat.feature.chat.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import vn.edu.hcmute.androidchat.ui.theme.AppStatusColors
import vn.edu.hcmute.androidchat.ui.theme.resolveWallpaperBackground

/** Existing CHAT token API, now resolved from the single app MaterialTheme (including dialogs). */
internal object ChatStitchTokens {
    val BrandBlue: Color @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.primary
    val SoftBlueContainer: Color @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.primaryContainer
    val ChatSurfaceBackground: Color @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.background
    val CardWhite: Color @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.surfaceContainerLow
    val TextPrimary: Color @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.onSurface
    val TextSecondary: Color @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.onSurfaceVariant
    val TextMuted: Color @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.onSurfaceVariant
    val OnlineGreen: Color @Composable @ReadOnlyComposable get() = AppStatusColors.success
    val AlertRed: Color @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.error
    @Composable @ReadOnlyComposable
    fun wallpaperBackground(argb: Long?): Color = resolveWallpaperBackground(argb, MaterialTheme.colorScheme)
}
