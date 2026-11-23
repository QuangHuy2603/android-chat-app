package vn.edu.hcmute.androidchat.feature.media.debug

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import vn.edu.hcmute.androidchat.feature.settings.data.AuthAppSettingsStore
import vn.edu.hcmute.androidchat.feature.settings.model.resolveDarkTheme
import vn.edu.hcmute.androidchat.ui.theme.AndroidChatTheme

/** Debug hosts share existing app preferences; no independent theme state or persistence. */
@Composable
internal fun DebugAppTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val store = remember(context.applicationContext) { AuthAppSettingsStore(context) }
    val theme by store.themePreference.collectAsState(initial = null)
    val language by store.languagePreference.collectAsState(initial = null)
    val resolvedTheme = theme ?: return
    val resolvedLanguage = language ?: return
    AndroidChatTheme(darkTheme = resolvedTheme.resolveDarkTheme(isSystemInDarkTheme()), appLanguage = resolvedLanguage, content = content)
}
