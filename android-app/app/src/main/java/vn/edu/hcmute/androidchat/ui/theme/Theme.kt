package vn.edu.hcmute.androidchat.ui.theme

import android.os.Build
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.view.WindowCompat
import android.content.res.Configuration
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ProvidedValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.util.Locale
import vn.edu.hcmute.androidchat.feature.settings.model.AppLanguage
import vn.edu.hcmute.androidchat.feature.settings.model.localeTagOrNull

internal val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF55B8FF), onPrimary = Color(0xFF003352),
    primaryContainer = Color(0xFF174F79), onPrimaryContainer = Color(0xFFD7EDFF),
    secondary = Color(0xFFA6C9E4), onSecondary = Color(0xFF123449),
    secondaryContainer = Color(0xFF29495F), onSecondaryContainer = Color(0xFFD0E8FA),
    tertiary = Color(0xFF84D3DF), onTertiary = Color(0xFF00363D),
    tertiaryContainer = Color(0xFF07505A), onTertiaryContainer = Color(0xFFA2EFF9),
    background = Color(0xFF101B2B), onBackground = Color(0xFFEAF4FF),
    surface = Color(0xFF1B2B3C), onSurface = Color(0xFFEAF4FF),
    surfaceVariant = Color(0xFF304556), onSurfaceVariant = Color(0xFFB9CDDD),
    surfaceDim = Color(0xFF101B2B), surfaceBright = Color(0xFF35495D),
    surfaceContainerLowest = Color(0xFF0A1522), surfaceContainerLow = Color(0xFF172638),
    surfaceContainer = Color(0xFF1B2B3C), surfaceContainerHigh = Color(0xFF233548),
    surfaceContainerHighest = Color(0xFF2C4054), surfaceTint = Color(0xFF55B8FF),
    outline = Color(0xFF8AA4BA), outlineVariant = Color(0xFF425B70),
    inverseSurface = Color(0xFFE3EFF9), inverseOnSurface = Color(0xFF14293A),
    inversePrimary = Color(0xFF0067AE), scrim = Color.Black,
    error = Color(0xFFFFB4AB), onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A), onErrorContainer = Color(0xFFFFDAD6)
)

internal val LightColorScheme = lightColorScheme(
    primary = Color(0xFF0067AE), onPrimary = Color.White,
    primaryContainer = Color(0xFFD5EBFF), onPrimaryContainer = Color(0xFF102D45),
    secondary = Color(0xFF3D607A), onSecondary = Color.White,
    secondaryContainer = Color(0xFFD8EAF8), onSecondaryContainer = Color(0xFF142F42),
    tertiary = Color(0xFF006875), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFA5EEFA), onTertiaryContainer = Color(0xFF002F36),
    background = Color(0xFFF6F9FC), onBackground = Color(0xFF14293A),
    surface = Color.White, onSurface = Color(0xFF14293A),
    surfaceVariant = Color(0xFFDFEAF3), onSurfaceVariant = Color(0xFF4D6375),
    surfaceDim = Color(0xFFD4E1EC), surfaceBright = Color.White,
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF0F6FB),
    surfaceContainer = Color(0xFFEAF2F9), surfaceContainerHigh = Color(0xFFE3EDF5),
    surfaceContainerHighest = Color(0xFFDCE7F1), surfaceTint = Color(0xFF0067AE),
    outline = Color(0xFF70889B), outlineVariant = Color(0xFFBDCFDD),
    inverseSurface = Color(0xFF223648), inverseOnSurface = Color(0xFFEDF5FC),
    inversePrimary = Color(0xFF83C8FF), scrim = Color.Black,
    error = Color(0xFFBA1A1A), onError = Color.White,
    errorContainer = Color(0xFFFFDAD6), onErrorContainer = Color(0xFF410002)
)

@Composable
fun AndroidChatTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    appLanguage: AppLanguage = AppLanguage.SYSTEM,
    content: @Composable () -> Unit
) {
    val baseContext = LocalContext.current
    val baseConfiguration = LocalConfiguration.current
    val activityResultRegistryOwner = LocalActivityResultRegistryOwner.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val backPressedDispatcherOwner = LocalOnBackPressedDispatcherOwner.current
    val localeTag = appLanguage.localeTagOrNull()
    val localeConfiguration = remember(baseConfiguration, localeTag) {
        Configuration(baseConfiguration).apply {
            localeTag?.let { setLocale(Locale.forLanguageTag(it)) }
        }
    }
    val localizedContext = remember(baseContext, localeConfiguration, localeTag) {
        if (localeTag == null) baseContext
        else baseContext.createConfigurationContext(localeConfiguration)
    }
    val providedValues = buildList<ProvidedValue<*>> {
        add(LocalContext provides localizedContext)
        add(LocalConfiguration provides localeConfiguration)
        activityResultRegistryOwner?.let { add(LocalActivityResultRegistryOwner provides it) }
        add(LocalLifecycleOwner provides lifecycleOwner)
        backPressedDispatcherOwner?.let { add(LocalOnBackPressedDispatcherOwner provides it) }
    }

    CompositionLocalProvider(*providedValues.toTypedArray()) {
        val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

        val view = LocalView.current
        if (!view.isInEditMode) {
            SideEffect {
                findThemeActivity(view.context)?.window?.let { window ->
                    applyThemeWindow(window, view, darkTheme, colorScheme.background)
                }
            }
        }

        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography
        ) {
            CompositionLocalProvider(LocalContentColor provides colorScheme.onBackground) { content() }
        }
    }
}

private fun findThemeActivity(context: Context): Activity? = when (context) {
    is Activity -> context
    is ContextWrapper -> findThemeActivity(context.baseContext)
    else -> null
}

/** Shared by startup preloading and live Compose theme changes. Only changes this app window. */
internal fun applyThemeWindow(window: android.view.Window, view: android.view.View, dark: Boolean, background: Color) {
    window.decorView.setBackgroundColor(background.toArgb())
    window.statusBarColor = android.graphics.Color.TRANSPARENT
    window.navigationBarColor = android.graphics.Color.TRANSPARENT
    if (Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced = false
    WindowCompat.getInsetsController(window, view).apply {
        isAppearanceLightStatusBars = !dark
        isAppearanceLightNavigationBars = !dark
    }
}
