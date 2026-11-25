package vn.edu.hcmute.androidchat

import androidx.activity.ComponentActivity
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import vn.edu.hcmute.androidchat.feature.auth.model.AuthResult
import vn.edu.hcmute.androidchat.feature.auth.model.User
import vn.edu.hcmute.androidchat.feature.auth.viewmodel.AuthUiState
import vn.edu.hcmute.androidchat.feature.settings.model.AppLanguage
import vn.edu.hcmute.androidchat.feature.settings.model.AppThemePreference
import vn.edu.hcmute.androidchat.feature.settings.ui.AppearanceLanguageScreen
import vn.edu.hcmute.androidchat.feature.settings.ui.SettingsScreen
import vn.edu.hcmute.androidchat.ui.theme.AndroidChatTheme

class Ui131SettingsRenderTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun settingsContainsOnlyRequestedRowsAndLogoutRequiresConfirmation() {
        var logoutCalls = 0
        var backCalls = 0
        var avatarCalls = 0
        var bioCalls = 0
        val owner = AuthResult(User(131,"owner@example.invalid","owner","Demo User 01"),"render-only")
        compose.setContent {
            AndroidChatTheme(appLanguage = AppLanguage.VIETNAMESE) {
                SettingsScreen(
                    displayName = owner.user.displayName,
                    uiState = AuthUiState(authenticatedUser = owner),
                    onBackClick = { backCalls++ },
                    onAvatarClick = { avatarCalls++ },
                    onBioClick = { bioCalls++ },
                    onPrivacyClick = {},
                    onAppearanceLanguageClick = {},
                    onLogout = { logoutCalls++ }
                )
            }
        }

        compose.onNodeWithTag("settings_user_name").assertTextEquals("Demo User 01")
        listOf(
            "Đổi ảnh đại diện", "Cập nhật giới thiệu bản thân", "Mã QR của tôi",
            "Quyền riêng tư", "Quản lý tài khoản", "Giao diện và ngôn ngữ", "Đăng xuất"
        ).forEach { compose.onNodeWithText(it).assertExists() }
        compose.onNodeWithTag("settings_entry_information").assertExists()
        listOf("Đổi ảnh bìa", "Ví của tôi", "Cho phép bạn bè xem nhật ký", "Cài đặt chung")
            .forEach { compose.onNodeWithText(it).assertDoesNotExist() }
        listOf("settings_entry_qr_preview", "settings_entry_account_preview")
            .forEach { compose.onNodeWithTag(it).assertExists() }
        compose.onNodeWithTag("settings_logout").assertIsDisplayed().performClick()
        compose.onNodeWithText("Bạn có chắc muốn đăng xuất?").assertIsDisplayed()
        compose.onNodeWithText("Hủy").performClick()
        assertEquals(0, logoutCalls)

        compose.onNodeWithTag("settings_logout").assertIsDisplayed().performClick()
        compose.onAllNodesWithText("Đăng xuất").onLast().performClick()
        assertEquals(1, logoutCalls)
        compose.onNodeWithTag("settings_back").performClick()
        assertEquals(1, backCalls)
        compose.onNodeWithTag("settings_entry_avatar").performClick()
        compose.onNodeWithTag("settings_entry_bio").performClick()
        assertEquals(1, avatarCalls)
        assertEquals(1, bioCalls)
    }

    @Test fun appearanceLanguageRowsEmitExistingPreferences() {
        var theme by mutableStateOf(AppThemePreference.SYSTEM)
        var language by mutableStateOf(AppLanguage.SYSTEM)
        var backCalls = 0
        compose.setContent {
            AndroidChatTheme(darkTheme = theme == AppThemePreference.DARK, appLanguage = language) {
                AppearanceLanguageScreen(
                    themePreference = theme,
                    onThemePreferenceChanged = { theme = it },
                    languagePreference = language,
                    onLanguagePreferenceChanged = { language = it },
                    onBackClick = { backCalls++ }
                )
            }
        }
        compose.onNodeWithTag("appearance_language_title").assertTextEquals("Giao diện và ngôn ngữ")
        compose.onNodeWithTag("settings_theme_dark").performClick()
        assertEquals(AppThemePreference.DARK, theme)
        compose.onNodeWithTag("settings_language_english").performClick()
        assertEquals(AppLanguage.ENGLISH, language)
        compose.onNodeWithTag("settings_back").performClick()
        assertEquals(1, backCalls)
    }
}
