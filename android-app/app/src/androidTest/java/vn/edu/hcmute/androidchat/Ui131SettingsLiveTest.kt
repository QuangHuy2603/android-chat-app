package vn.edu.hcmute.androidchat

import android.graphics.Bitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.io.File
import vn.edu.hcmute.androidchat.core.session.SessionViewModels
import vn.edu.hcmute.androidchat.feature.auth.AuthFeature
import vn.edu.hcmute.androidchat.feature.auth.data.KeystoreAuthSessionStore
import vn.edu.hcmute.androidchat.feature.auth.viewmodel.AuthViewModel
import vn.edu.hcmute.androidchat.feature.contacts.viewmodel.ContactsViewModel
import vn.edu.hcmute.androidchat.feature.settings.data.AuthAppSettingsStore
import vn.edu.hcmute.androidchat.feature.settings.model.AppLanguage
import vn.edu.hcmute.androidchat.feature.settings.model.AppThemePreference

/** A71 MainActivity + QA auth/profile APIs. Screenshots never trigger logout; logout checks use demo01 only. */
class Ui131SettingsLiveTest {
    @get:Rule val compose = createEmptyComposeRule()
    private val inst get() = InstrumentationRegistry.getInstrumentation()
    private val context get() = inst.targetContext
    private lateinit var scenario: ActivityScenario<MainActivity>
    private lateinit var auth: AuthViewModel
    private lateinit var sessions: SessionViewModels
    private val existing = object : ViewModelProvider.Factory {
        override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T = error("Existing model required")
    }
    private fun contacts() = sessions.get(ContactsViewModel::class.java) { existing }
    private fun bind() = scenario.onActivity {
        auth = ViewModelProvider(it)[AuthViewModel::class.java]
        sessions = ViewModelProvider(it)[SessionViewModels::class.java]
    }
    private fun shot(name: String) {
        compose.waitForIdle()
        Thread.sleep(500)
        val bitmap = requireNotNull(inst.uiAutomation.takeScreenshot())
        File(context.cacheDir, "ui131_$name.png").outputStream().use {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        bitmap.recycle()
    }
    private fun backHeader() = compose.onNode(hasText("Quay lại") or hasContentDescription("Quay lại")).performClick()
    private fun awaitSelected(tag: String) {
        compose.waitUntil(8000) {
            runCatching { compose.onNodeWithTag(tag).assertIsSelected(); true }.getOrDefault(false)
        }
    }
    private fun awaitTitle(text: String) {
        compose.waitUntil(8000) {
            runCatching { compose.onNodeWithTag("appearance_language_title").assertTextEquals(text); true }.getOrDefault(false)
        }
    }

    @Test(timeout = 180000) fun settingsNavigationAppearancePrivacyDraftCancelAndConfirmedLogout() = runBlocking<Unit> {
        val inputFile = File(context.cacheDir, "ui131-private-input.json")
        val input = JSONObject(inputFile.readText())
        val account = input.getJSONObject("demo")
        val sessionStore = KeystoreAuthSessionStore(context)
        val originalSession = sessionStore.read()
        val appSettings = AuthAppSettingsStore(context)
        val originalTheme = appSettings.themePreference.first()
        val originalLanguage = appSettings.languagePreference.first()
        val feature = AuthFeature(context, "http://127.0.0.1:18080")
        val results = JSONObject()
        var started = false
        var temporaryLoginInstalled = false
        try {
            appSettings.setThemePreference(AppThemePreference.LIGHT)
            appSettings.setLanguagePreference(AppLanguage.VIETNAMESE)
            feature.repository.login(account.getString("email"), account.getString("password"))
            temporaryLoginInstalled = true
            val savedBefore = feature.repository.currentUser()
            scenario = ActivityScenario.launch(MainActivity::class.java)
            started = true
            bind()
            compose.waitUntil(20000) {
                !auth.uiState.value.isRestoringSession && auth.uiState.value.authenticatedUser?.user?.id == account.getLong("userId")
            }
            compose.waitUntil(15000) { sessions.userId == account.getLong("userId") && contacts().uiState.value.hasLoadedConnections }

            compose.onNodeWithTag("main_tab_PROFILE").performClick()
            compose.onNodeWithTag("profile_username").assertTextEquals(savedBefore.username)
            compose.onNodeWithTag("profile_v1_name").assertTextEquals(savedBefore.displayName.ifBlank { savedBefore.username })
            compose.onNodeWithTag("profile_settings").performClick()
            compose.onNodeWithTag("settings_screen").assertIsDisplayed()
            compose.onNodeWithTag("settings_user_name").assertTextEquals(savedBefore.displayName.ifBlank { savedBefore.username })
            compose.onNodeWithTag("main_bottom_nav").assertDoesNotExist()
            listOf("settings_entry_avatar", "settings_entry_bio", "settings_entry_privacy", "settings_entry_appearance_language")
                .forEach { compose.onNodeWithTag(it).assertHasClickAction() }
            listOf("settings_entry_qr", "settings_entry_account")
                .forEach { compose.onNodeWithTag(it).assertHasNoClickAction() }
            listOf("Đổi ảnh bìa", "Ví của tôi", "Cho phép bạn bè xem nhật ký", "Cài đặt chung")
                .forEach { compose.onNodeWithText(it).assertDoesNotExist() }
            shot("settings_top")

            compose.onNodeWithTag("settings_logout").assertIsDisplayed()
            shot("settings_bottom_logout")

            compose.onNodeWithTag("settings_entry_appearance_language").performScrollTo().performClick()
            compose.onNodeWithTag("appearance_language_screen").assertIsDisplayed()
            shot("appearance_language")
            compose.onNodeWithTag("settings_theme_dark").performClick()
            awaitSelected("settings_theme_dark")
            compose.onNodeWithTag("settings_language_english").performClick()
            awaitSelected("settings_language_english")
            awaitTitle("Appearance and language")

            // Recreate the actual app Activity; the selected controls must reload from DataStore.
            scenario.recreate()
            bind()
            compose.waitUntil(20000) {
                !auth.uiState.value.isRestoringSession && auth.uiState.value.authenticatedUser?.user?.id == account.getLong("userId")
            }
            compose.onNodeWithTag("appearance_language_screen").assertIsDisplayed()
            awaitSelected("settings_theme_dark")
            awaitSelected("settings_language_english")
            compose.onNodeWithTag("settings_back").performClick()
            compose.onNodeWithTag("settings_screen").assertIsDisplayed()
            shot("settings_dark")
            compose.onNodeWithTag("settings_entry_appearance_language").performScrollTo().performClick()
            compose.onNodeWithTag("settings_theme_light").performClick()
            awaitSelected("settings_theme_light")
            compose.onNodeWithTag("settings_language_vietnamese").performClick()
            awaitSelected("settings_language_vietnamese")
            awaitTitle("Giao diện và ngôn ngữ")
            compose.waitForIdle()
            compose.onNodeWithTag("settings_back").performClick()

            compose.onNodeWithTag("settings_entry_privacy").performScrollTo()
            shot("privacy_entry")
            compose.onNodeWithTag("settings_entry_privacy").performClick()
            compose.onNodeWithTag("privacy_screen").assertIsDisplayed()
            compose.onNodeWithText("Quyền riêng tư số điện thoại").assertIsDisplayed()
            backHeader()
            compose.onNodeWithTag("settings_screen").assertIsDisplayed()

            // The existing profile editor stages avatar/name/bio drafts; Back discards them with no server mutation.
            compose.onNodeWithTag("settings_entry_avatar").performScrollTo().performClick()
            compose.onNodeWithTag("settings_edit_profile").assertIsDisplayed()
            scenario.onActivity {
                auth.onProfileDisplayNameChanged("UI131 unsubmitted draft")
                auth.onProfileBioChanged("UI131 unsubmitted bio")
                auth.uploadAvatar(byteArrayOf(0x51, 0x41, 0x31), "image/png")
            }
            compose.waitForIdle()
            assertNotNull(auth.uiState.value.pendingAvatar)
            val unchangedBeforeBack = feature.repository.currentUser()
            assertEquals(savedBefore.displayName, unchangedBeforeBack.displayName)
            assertEquals(savedBefore.bio, unchangedBeforeBack.bio)
            assertEquals(savedBefore.avatarUrl, unchangedBeforeBack.avatarUrl)
            compose.onNodeWithTag("settings_back").performClick()
            compose.onNodeWithTag("settings_screen").assertIsDisplayed()
            assertNull(auth.uiState.value.pendingAvatar)
            val unchangedAfterBack = feature.repository.currentUser()
            assertEquals(savedBefore.displayName, unchangedAfterBack.displayName)
            assertEquals(savedBefore.bio, unchangedAfterBack.bio)
            assertEquals(savedBefore.avatarUrl, unchangedAfterBack.avatarUrl)
            compose.onNodeWithTag("settings_entry_bio").performScrollTo().performClick()
            compose.onNodeWithTag("profile_display_name").assertIsDisplayed()
            compose.onNodeWithTag("settings_back").performClick()
            compose.onNodeWithTag("settings_screen").assertIsDisplayed()
            backHeader()
            compose.onNodeWithTag("main_tab_PROFILE").assertIsSelected()
            results.put("settingsDisplayNameAndThreeTabBack", "PASS")
                .put("previewRowsInert", "PASS")
                .put("appearanceLanguageDataStoreAndLiveTheme", "PASS")
                .put("privacyNavigation", "PASS")
                .put("avatarBioDraftBackNoServerMutation", "PASS")

            val qaSessionId = auth.uiState.value.authenticatedUser?.sessionId
            compose.onNodeWithTag("profile_settings").performClick()
            compose.onNodeWithTag("settings_logout").assertIsDisplayed().performClick()
            compose.onNodeWithText("Bạn có chắc muốn đăng xuất?").assertIsDisplayed()
            compose.onNodeWithText("Hủy").performClick()
            assertEquals(qaSessionId, auth.uiState.value.authenticatedUser?.sessionId)
            compose.onNodeWithTag("settings_logout").assertIsDisplayed().performClick()
            compose.onAllNodesWithText("Đăng xuất").onLast().performClick()
            compose.waitUntil(20000) { auth.uiState.value.authenticatedUser == null && !auth.uiState.value.isLoading }
            compose.onNodeWithTag("main_bottom_nav").assertDoesNotExist()
            compose.onNodeWithTag("profile_v1_content").assertDoesNotExist()
            compose.onNodeWithTag("settings_screen").assertDoesNotExist()
            results.put("logoutCancelKeepsQaSession", "PASS")
                .put("logoutConfirmClearsSessionAndLeavesProfile", "PASS")
            temporaryLoginInstalled = false
        } finally {
            if (started) scenario.close()
            if (temporaryLoginInstalled) runCatching { feature.repository.logout() }
            if (originalSession == null) sessionStore.clear() else sessionStore.write(originalSession)
            appSettings.setThemePreference(originalTheme)
            appSettings.setLanguagePreference(originalLanguage)
            inputFile.delete()
            results.put("originalSessionRestored", runCatching {
                feature.repository.restoreSession()?.sessionId == originalSession?.session?.id
            }.getOrDefault(false))
                .put("themeLanguageRestored", appSettings.themePreference.first() == originalTheme && appSettings.languagePreference.first() == originalLanguage)
            File(context.cacheDir, "ui131-results.json").writeText(results.toString(2))
        }
    }
}
