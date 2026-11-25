package vn.edu.hcmute.androidchat

import android.graphics.drawable.ColorDrawable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.core.view.WindowCompat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import vn.edu.hcmute.androidchat.feature.auth.data.KeystoreAuthSessionStore
import vn.edu.hcmute.androidchat.feature.settings.data.AuthAppSettingsStore
import vn.edu.hcmute.androidchat.feature.settings.model.*
import vn.edu.hcmute.androidchat.ui.theme.*
import androidx.compose.ui.graphics.toArgb

/** Real App Root + real preferences; no logout or sensitive functional mutations. */
class ThemeRootDeviceTest {
    @get:Rule val rule=createAndroidComposeRule<MainActivity>()
    @Test(timeout = 90000) fun liveSwitchAndRecreatedRootRetainPreferenceAndSession() {
        val context=rule.activity.applicationContext
        val store=AuthAppSettingsStore(context)
        val original=runBlocking { store.themePreference.first() }
        val originalLanguage=runBlocking { store.languagePreference.first() }
        val originalSession=KeystoreAuthSessionStore(context).read()?.session?.id
        try {
            for(choice in listOf(AppThemePreference.DARK,AppThemePreference.LIGHT,AppThemePreference.SYSTEM)) {
                val activityBefore=rule.activity
                runBlocking { store.setThemePreference(choice) }
                val systemDark=rule.activity.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK == android.content.res.Configuration.UI_MODE_NIGHT_YES
                val dark=choice.resolveDarkTheme(systemDark)
                val expected=(if(dark) DarkColorScheme else LightColorScheme).background.toArgb()
                rule.waitUntil(10000) { (rule.activity.window.decorView.background as? ColorDrawable)?.color==expected }
                assertSame("Theme switch must not recreate Activity",activityBefore,rule.activity)
                val bars=WindowCompat.getInsetsController(rule.activity.window,rule.activity.window.decorView)
                assertEquals(!dark,bars.isAppearanceLightStatusBars)
                assertEquals(!dark,bars.isAppearanceLightNavigationBars)
                rule.activityRule.scenario.recreate()
                rule.waitUntil(10000) { (rule.activity.window.decorView.background as? ColorDrawable)?.color==expected }
                assertEquals(choice,runBlocking { AuthAppSettingsStore(rule.activity).themePreference.first() })
                assertEquals(originalSession,KeystoreAuthSessionStore(context).read()?.session?.id)
                assertEquals(originalLanguage,runBlocking { store.languagePreference.first() })
            }
        } finally {
            val requestedRestore = androidx.test.platform.app.InstrumentationRegistry.getArguments().getString("restoreTheme")
            val restore = requestedRestore?.let { AppThemePreference.valueOf(it) } ?: original
            runBlocking { store.setThemePreference(restore) }
            assertEquals(restore, runBlocking { store.themePreference.first() })
            java.io.File(context.cacheDir, "theme-root-preference.json").writeText(
                org.json.JSONObject().put("originalObserved",original.name).put("restored",restore.name)
                    .put("languagePreserved", originalLanguage == runBlocking { store.languagePreference.first() })
                    .put("sessionPreserved", originalSession == KeystoreAuthSessionStore(context).read()?.session?.id).toString())
        }
    }
}
