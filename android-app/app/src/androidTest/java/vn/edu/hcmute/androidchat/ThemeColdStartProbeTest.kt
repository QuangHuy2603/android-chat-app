package vn.edu.hcmute.androidchat

import android.graphics.drawable.ColorDrawable
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import vn.edu.hcmute.androidchat.feature.auth.data.KeystoreAuthSessionStore
import vn.edu.hcmute.androidchat.feature.settings.data.AuthAppSettingsStore
import vn.edu.hcmute.androidchat.feature.settings.model.*
import vn.edu.hcmute.androidchat.ui.theme.*

/** Explicit multi-process QA probe. Host orchestrator MUST restore the owner's preference in finally. */
class ThemeColdStartProbeTest {
    @get:Rule val rule=createAndroidComposeRule<MainActivity>()
    @Test fun setOrVerifyPreferenceForColdStart() {
        val args=InstrumentationRegistry.getArguments()
        val store=AuthAppSettingsStore(rule.activity)
        val session=KeystoreAuthSessionStore(rule.activity).read()?.session?.id
        val language=runBlocking { store.languagePreference.first() }
        args.getString("setTheme")?.let { value ->
            runBlocking { store.setThemePreference(AppThemePreference.valueOf(value)) }
        }
        val expected=AppThemePreference.valueOf(requireNotNull(args.getString("expectedTheme")))
        assertEquals(expected,runBlocking { store.themePreference.first() })
        val systemDark=rule.activity.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK == android.content.res.Configuration.UI_MODE_NIGHT_YES
        val dark=expected.resolveDarkTheme(systemDark)
        val background=(if(dark) DarkColorScheme else LightColorScheme).background.toArgb()
        rule.waitUntil(10000) { (rule.activity.window.decorView.background as? ColorDrawable)?.color==background }
        val controller = androidx.core.view.WindowCompat.getInsetsController(rule.activity.window,rule.activity.window.decorView)
        assertEquals(!dark,controller.isAppearanceLightStatusBars)
        assertEquals(!dark,controller.isAppearanceLightNavigationBars)
        rule.waitForIdle()
        android.os.SystemClock.sleep(350) // Settle native SystemUI appearance before evidence capture.
        val inst=InstrumentationRegistry.getInstrumentation()
        val image=requireNotNull(inst.uiAutomation.takeScreenshot())
        java.io.File(inst.targetContext.cacheDir,"cold_start_${expected.name.lowercase()}.png").outputStream().use {
            image.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)
        }
        image.recycle()
        assertEquals(session,KeystoreAuthSessionStore(rule.activity).read()?.session?.id)
        assertEquals(language,runBlocking { store.languagePreference.first() })
    }
}
