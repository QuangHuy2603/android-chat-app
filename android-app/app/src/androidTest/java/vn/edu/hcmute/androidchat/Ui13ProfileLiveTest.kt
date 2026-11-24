package vn.edu.hcmute.androidchat

import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.io.File
import vn.edu.hcmute.androidchat.core.session.SessionViewModels
import vn.edu.hcmute.androidchat.feature.auth.AuthFeature
import vn.edu.hcmute.androidchat.feature.auth.data.KeystoreAuthSessionStore
import vn.edu.hcmute.androidchat.feature.auth.viewmodel.AuthViewModel
import vn.edu.hcmute.androidchat.feature.auth.ui.decodeScaledBitmapBytes
import vn.edu.hcmute.androidchat.feature.chat.viewmodel.ChatRoomViewModel
import vn.edu.hcmute.androidchat.feature.chat.viewmodel.ChatListViewModel
import vn.edu.hcmute.androidchat.feature.contacts.viewmodel.ContactsViewModel
import vn.edu.hcmute.androidchat.feature.settings.data.AuthAppSettingsStore
import vn.edu.hcmute.androidchat.feature.settings.model.*
import vn.edu.hcmute.androidchat.qa.Phase8FixtureProvider

/** Real existing QA direct only. No send, media, call or relationship mutation. */
class Ui13ProfileLiveTest {
    @get:Rule val compose = createEmptyComposeRule()
    private val inst get() = InstrumentationRegistry.getInstrumentation()
    private val context get() = inst.targetContext
    private lateinit var scenario: ActivityScenario<MainActivity>
    private lateinit var auth: AuthViewModel
    private lateinit var sessions: SessionViewModels
    private val existing = object: ViewModelProvider.Factory {
        override fun <T: androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T = error("Existing model required")
    }
    private fun room() = sessions.get(ChatRoomViewModel::class.java) { existing }
    private fun chats() = sessions.get(ChatListViewModel::class.java) { existing }
    private fun contacts() = sessions.get(ContactsViewModel::class.java) { existing }
    private fun bind() = scenario.onActivity {
        auth = ViewModelProvider(it)[AuthViewModel::class.java]
        sessions = ViewModelProvider(it)[SessionViewModels::class.java]
    }
    private fun tab(name: String) = compose.onNodeWithTag("main_tab_$name").performClick()
    private fun shot(name: String) {
        compose.waitForIdle()
        Thread.sleep(650) // Let system popup/dialog windows finish their animation before capture.
        val bitmap = requireNotNull(inst.uiAutomation.takeScreenshot())
        File(context.cacheDir, "ui131_$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG,100,it) }
        bitmap.recycle()
    }
    private fun waitUser(id: Long) {
        compose.waitUntil(20000) { auth.uiState.value.authenticatedUser?.user?.id == id && sessions.userId == id && contacts().uiState.value.hasLoadedConnections }
    }
    private fun login(account: JSONObject) {
        scenario.onActivity { auth.onEmailChanged(account.getString("email"));auth.onPasswordChanged(account.getString("password"));auth.submit() }
        compose.waitUntil(20000) { auth.uiState.value.authenticatedUser?.user?.email == account.getString("email") && sessions.userId == auth.uiState.value.authenticatedUser?.user?.id }
    }
    private fun logout() {
        tab("PROFILE")
        tab("PROFILE")
        compose.onNodeWithTag("profile_settings").performClick()
        compose.onNodeWithTag("settings_logout").assertIsDisplayed().performClick()
        compose.onAllNodesWithText("Đăng xuất").onLast().performClick()
        compose.waitUntil(15000) { auth.uiState.value.authenticatedUser == null && !auth.uiState.value.isLoading }
    }
    private fun openGroup() {
        compose.onNodeWithTag("main_plus").performClick()
        compose.onNodeWithTag("main_create_group").performClick()
    }
    @Test(timeout=180000) fun profileSavedIdentitySettingsBackLandscapeAndAccountIsolation() = runBlocking<Unit> {
        val file = File(context.cacheDir,"ui131-private-input.json")
        val input = JSONObject(file.readText())
        val a=input.getJSONObject("demoA");val b=input.getJSONObject("demoB")
        val store = KeystoreAuthSessionStore(context);val original = store.read()
        val feature = AuthFeature(context,"http://127.0.0.1:18080")
        val settings = AuthAppSettingsStore(context);val theme = settings.themePreference.first();val language = settings.languagePreference.first()
        val result = JSONObject();var started = false
        try {
            settings.setLanguagePreference(AppLanguage.VIETNAMESE);settings.setThemePreference(AppThemePreference.LIGHT)
            feature.repository.login(a.getString("email"),a.getString("password"))
            scenario = ActivityScenario.launch(MainActivity::class.java);started = true;bind();waitUser(17L)
            val originalSaved=feature.repository.currentUser()
            fun assertProfile(expected:vn.edu.hcmute.androidchat.feature.auth.model.User) {
                compose.onNodeWithTag("profile_username").assertTextEquals(expected.username)
                compose.onNodeWithTag("profile_v1_name").assertTextEquals(expected.displayName.ifBlank{expected.username})
                if(expected.bio.isNullOrBlank()) compose.onNodeWithTag("profile_v1_bio").assertDoesNotExist()
                else compose.onNodeWithTag("profile_v1_bio").assertTextEquals(expected.bio!!)
                compose.onNodeWithTag("main_search_top_bar").assertDoesNotExist()
                compose.onNodeWithTag("main_tab_PROFILE").assertIsSelected()
                val header=compose.onNodeWithTag("profile_topbar").fetchSemanticsNode().boundsInRoot
                val cluster=compose.onNodeWithTag("profile_username_cluster").fetchSemanticsNode().boundsInRoot
                assertEquals(header.center.x,cluster.center.x,1f)
            }
            tab("PROFILE");assertProfile(originalSaved)
            shot("profile_v1_top");shot("profile_v1_light")
            compose.onNodeWithTag("profile_v1_content").performScrollToNode(hasTestTag("profile_personal_info"));shot("profile_v1_personal_info")
            compose.onNodeWithTag("profile_v1_content").performScrollToIndex(4)
            compose.onAllNodes(hasText("Chưa cập nhật") and hasAnyAncestor(hasTestTag("profile_work"))).onLast().assertIsDisplayed()
            shot("profile_v1_work")
            compose.onNodeWithText("Công việc").assertExists();compose.onNodeWithText("Nghề nghiệp").assertIsDisplayed()
            val bar=compose.onNodeWithTag("profile_topbar").fetchSemanticsNode().boundsInRoot
            var originalOrientation=android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            scenario.onActivity { originalOrientation=it.requestedOrientation;it.requestedOrientation=android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE }
            try {
                compose.waitUntil(12000) {context.resources.configuration.orientation==android.content.res.Configuration.ORIENTATION_LANDSCAPE}
                bind();waitUser(17L)
                compose.onNodeWithTag("profile_v1_content").performScrollToIndex(4)
                compose.onAllNodes(hasText("Chưa cập nhật") and hasAnyAncestor(hasTestTag("profile_work"))).onLast().assertIsDisplayed()
                compose.onNodeWithText("Nghề nghiệp").assertIsDisplayed();compose.onNodeWithTag("profile_settings").assertIsDisplayed();compose.onNodeWithTag("main_tab_PROFILE").assertIsSelected()
                scenario.onActivity {it.requestedOrientation=android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT}
                compose.waitUntil(12000) {context.resources.configuration.orientation==android.content.res.Configuration.ORIENTATION_PORTRAIT}
                bind();waitUser(17L)
            } finally {scenario.onActivity {it.requestedOrientation=originalOrientation}}
            compose.onNodeWithTag("profile_settings").performClick()
            compose.onNodeWithTag("main_bottom_nav").assertDoesNotExist()
            compose.onNodeWithTag("settings_screen").assertIsDisplayed()
            compose.onNodeWithTag("settings_user_name").assertTextEquals(originalSaved.displayName)
            compose.onNodeWithTag("settings_entry_information").assertHasClickAction()
            compose.onNodeWithTag("settings_entry_avatar").assertHasClickAction()
            compose.onNodeWithTag("settings_entry_bio").assertHasClickAction()
            compose.onNodeWithTag("settings_entry_qr_preview").assertExists()
            compose.onNodeWithTag("settings_entry_account_preview").assertExists()
            compose.onNodeWithTag("settings_entry_appearance_language").assertHasClickAction()
            compose.onNodeWithText("Đổi ảnh bìa").assertDoesNotExist();compose.onNodeWithText("Ví của tôi").assertDoesNotExist()
            compose.onNodeWithText("Cho phép bạn bè xem nhật ký").assertDoesNotExist();compose.onNodeWithText("Cài đặt chung").assertDoesNotExist()
            shot("settings_top")
            compose.onNodeWithTag("settings_logout").assertIsDisplayed();shot("settings_bottom_logout")
            compose.onNodeWithTag("settings_entry_appearance_language").performScrollTo().performClick()
            compose.onNodeWithTag("appearance_language_screen").assertIsDisplayed()
            compose.onNodeWithTag("settings_theme_system").assertIsDisplayed()
            compose.onNodeWithTag("settings_theme_light").assertIsDisplayed()
            compose.onNodeWithTag("settings_theme_dark").assertIsDisplayed()
            compose.onNodeWithTag("settings_language_system").assertIsDisplayed()
            compose.onNodeWithTag("settings_language_vietnamese").assertIsDisplayed()
            compose.onNodeWithTag("settings_language_english").assertIsDisplayed();shot("appearance_language")
            compose.onNodeWithTag("settings_theme_dark").performClick()
            compose.waitForIdle();assertEquals(AppThemePreference.DARK,settings.themePreference.first())
            compose.onNodeWithTag("settings_language_english").performClick()
            compose.waitForIdle();assertEquals(AppLanguage.ENGLISH,settings.languagePreference.first())
            compose.onNodeWithTag("settings_language_vietnamese").performClick()
            compose.waitForIdle();assertEquals(AppLanguage.VIETNAMESE,settings.languagePreference.first())
            compose.onNodeWithTag("settings_back").performClick()
            compose.onNodeWithTag("settings_screen").assertIsDisplayed();shot("settings_dark")
            compose.onNodeWithTag("settings_entry_appearance_language").performScrollTo().performClick()
            compose.onNodeWithTag("settings_theme_light").performClick()
            compose.waitForIdle();assertEquals(AppThemePreference.LIGHT,settings.themePreference.first())
            compose.onNodeWithTag("settings_back").performClick()
            // Enter the existing profile editor through the Settings introduction row.
            // If this route did not open, the previous settings screen remains visible and this assertion fails.
            compose.onNodeWithTag("settings_entry_bio").performScrollTo().performClick()
            compose.onNodeWithTag("settings_edit_profile").assertIsDisplayed()
            compose.onNodeWithTag("profile_display_name").performTextReplacement("UI13 unsubmitted draft")
            Espresso.closeSoftKeyboard();compose.onNodeWithTag("settings_back").performClick()
            compose.onNodeWithTag("settings_screen").assertIsDisplayed()
            assertEquals(originalSaved.displayName,feature.repository.currentUser().displayName)
            compose.onNodeWithTag("settings_entry_privacy").performScrollTo();shot("privacy_entry")
            compose.onNodeWithTag("settings_entry_privacy").performClick()
            compose.onNodeWithTag("privacy_screen").assertIsDisplayed()
            Espresso.pressBack();compose.onNodeWithTag("settings_screen").assertExists();Espresso.pressBack()
            compose.onNodeWithTag("main_tab_PROFILE").assertIsSelected()
            compose.onNodeWithTag("profile_v1_content").performScrollToIndex(0);shot("profile_v1_after_settings")
            tab("CHATS");compose.onNodeWithTag("main_search_entry").assertIsDisplayed();compose.onNodeWithTag("main_plus").assertIsDisplayed()
            tab("CONTACTS");compose.onNodeWithTag("main_search_entry").assertIsDisplayed();compose.onNodeWithTag("main_plus").assertIsDisplayed()
            tab("PROFILE");compose.onNodeWithTag("profile_settings").performClick()
            val demoSessionBeforeLogout=auth.uiState.value.authenticatedUser?.sessionId
            compose.onNodeWithTag("settings_logout").assertIsDisplayed().performClick()
            compose.onNodeWithText("Bạn có chắc muốn đăng xuất?").assertIsDisplayed()
            compose.onNodeWithText("Hủy").performClick()
            assertEquals(demoSessionBeforeLogout,auth.uiState.value.authenticatedUser?.sessionId)
            compose.onNodeWithTag("settings_logout").assertIsDisplayed().performClick()
            compose.onNodeWithText("Đăng xuất").assertIsDisplayed()
            compose.onAllNodesWithText("Đăng xuất").onLast().performClick()
            compose.waitUntil(15000){auth.uiState.value.authenticatedUser==null && !auth.uiState.value.isLoading}
            login(b);tab("PROFILE");val savedB=feature.repository.currentUser();assertProfile(savedB)
            assertEquals("demo02",savedB.username);assertNull(auth.uiState.value.pendingAvatar)
            result.put("ownerProfilesDemo01Demo02","PASS").put("profileSettingsPrivacyBack","PASS").put("unsubmittedDraftDiscard","PASS")
                .put("landscapeWorkAndFixedChrome","PASS").put("lightDark","PASS").put("chatContactsSearchPreserved","PASS")
            // Dedicated existing synthetic QA owner, never demo01-10, verifies actual old Save behavior via relocated UI.
            scenario.onActivity {auth.logout()};compose.waitUntil(15000){auth.uiState.value.authenticatedUser==null && !auth.uiState.value.isLoading}
            val fixture=input.getJSONObject("fixture");login(fixture)
            tab("PROFILE");compose.onNodeWithTag("profile_settings").performClick()
            compose.onNodeWithTag("settings_entry_avatar").performClick()
            val fixtureBefore=feature.repository.currentUser()
            val fixturePhoto=inst.context.assets.open("phase8/QA7_test_image.png").use{it.readBytes()}
            scenario.onActivity {auth.uploadAvatar(fixturePhoto,"image/png")}
            assertEquals(fixtureBefore.avatarUrl,feature.repository.currentUser().avatarUrl)
            val stamp=System.currentTimeMillis().toString().takeLast(6)
            compose.onNodeWithTag("profile_display_name").performTextReplacement("UI13 QA saved "+stamp)
            compose.onNode(hasSetTextAction() and hasText("Tiểu sử")).performTextReplacement("UI13 QA saved bio\nSecond line "+stamp)
            Espresso.closeSoftKeyboard()
            compose.onNodeWithText("Lưu thay đổi").performScrollTo().performClick()
            compose.waitUntil(20000){auth.uiState.value.profileSaved && !auth.uiState.value.isLoading}
            val fixtureSaved=feature.repository.currentUser()
            assertEquals("UI13 QA saved "+stamp,fixtureSaved.displayName)
            assertEquals("UI13 QA saved bio\nSecond line "+stamp,fixtureSaved.bio)
            assertNotEquals(fixtureBefore.avatarUrl,fixtureSaved.avatarUrl)
            compose.onNodeWithTag("settings_back").performClick()
            compose.onNodeWithTag("settings_back").performClick()
            compose.onNodeWithTag("profile_v1_name").assertTextEquals(fixtureSaved.displayName)
            compose.onNodeWithTag("profile_v1_bio").assertTextEquals(fixtureSaved.bio!!)
            scenario.recreate();bind()
            compose.waitUntil(15000){auth.uiState.value.authenticatedUser?.user?.id==fixture.getLong("userId")}
            compose.onNodeWithTag("profile_v1_name").assertTextEquals(fixtureSaved.displayName)
            result.put("nonDemoFixtureSaveAndHomeRecreate","PASS").put("fixtureUserId",fixture.getLong("userId"))
                .put("fixtureAvatarDeferredSave","PASS").put("fixtureBioSave","PASS").put("fixtureAvatarUrl",fixtureSaved.avatarUrl)
                .put("fixtureSavedDisplayName",fixtureSaved.displayName).put("fixtureSavedBio",fixtureSaved.bio)
                .put("fixtureAvatarSha256",java.security.MessageDigest.getInstance("SHA-256").digest(fixturePhoto).joinToString(""){"%02x".format(it)})

        } finally {
            if(started)scenario.close()
            runCatching { feature.repository.logout() }
            if(original == null)store.clear() else store.write(original)
            settings.setThemePreference(theme);settings.setLanguagePreference(language)
            result.put("originalSessionRestored",runCatching { feature.repository.restoreSession()?.sessionId == original?.session?.id }.getOrDefault(false))
            result.put("themeLanguageRestored",settings.themePreference.first()==theme && settings.languagePreference.first()==language)
            file.delete();File(context.cacheDir,"ui131-results.json").writeText(result.toString(2))

        }
    }
}
private fun androidx.compose.ui.graphics.Color.toArgbCompat():Int = android.graphics.Color.argb((alpha*255).toInt(),(red*255).toInt(),(green*255).toInt(),(blue*255).toInt())
