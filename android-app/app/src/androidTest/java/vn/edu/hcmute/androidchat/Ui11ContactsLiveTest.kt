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
import vn.edu.hcmute.androidchat.feature.groups.viewmodel.CreateGroupViewModel
import vn.edu.hcmute.androidchat.feature.contacts.viewmodel.ContactsViewModel
import vn.edu.hcmute.androidchat.feature.settings.data.AuthAppSettingsStore
import vn.edu.hcmute.androidchat.feature.settings.model.*
import vn.edu.hcmute.androidchat.qa.Phase8FixtureProvider

/** Real MainActivity/HTTP/PostgreSQL with synthetic accounts. URI injection is NOT system picker E2E. */
class Ui11ContactsLiveTest {
    @get:Rule val compose = createEmptyComposeRule()
    private val inst get() = InstrumentationRegistry.getInstrumentation()
    private val context get() = inst.targetContext
    private lateinit var scenario: ActivityScenario<MainActivity>
    private lateinit var auth: AuthViewModel
    private lateinit var sessions: SessionViewModels
    private val existing = object: ViewModelProvider.Factory {
        override fun <T: androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T = error("Existing model required")
    }
    private fun group() = sessions.get(CreateGroupViewModel::class.java) { existing }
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
        File(context.cacheDir, "ui11_$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG,100,it) }
        bitmap.recycle()
    }
    private fun waitUser(id: Long) {
        compose.waitUntil(20000) { auth.uiState.value.authenticatedUser?.user?.id == id && sessions.userId == id && contacts().uiState.value.hasLoadedConnections }
    }
    private fun login(account: JSONObject) {
        scenario.onActivity { auth.onEmailChanged(account.getString("email"));auth.onPasswordChanged(account.getString("password"));auth.submit() }
        waitUser(account.getLong("userId"))
    }
    private fun logout() {
        tab("PROFILE")
        compose.onNodeWithText("Đăng xuất").performScrollTo().performClick()
        compose.onAllNodesWithText("Đăng xuất").onLast().performClick()
        compose.waitUntil(15000) { auth.uiState.value.authenticatedUser == null && !auth.uiState.value.isLoading }
    }
    private fun openGroup() {
        compose.onNodeWithTag("main_plus").performClick()
        compose.onNodeWithTag("main_create_group").performClick()
    }
    @Test(timeout=180000) fun threeTabsRealFriendGesturesCancelAndConfirmedFixtureMutations() = runBlocking<Unit> {
        val file = File(context.cacheDir,"ui11-private-input.json")
        val input = JSONObject(file.readText());val accounts = input.getJSONArray("accounts")
        val a = accounts.getJSONObject(0);val b = accounts.getJSONObject(1)
        assertTrue(a.getLong("userId") > 26 && a.getString("email").startsWith("ui11_"))
        val store = KeystoreAuthSessionStore(context);val original = store.read()
        val feature = AuthFeature(context,"http://127.0.0.1:18080")
        val settings = AuthAppSettingsStore(context);val theme = settings.themePreference.first();val language = settings.languagePreference.first()
        val result = JSONObject();var started = false
        try {
            settings.setLanguagePreference(AppLanguage.VIETNAMESE);settings.setThemePreference(AppThemePreference.LIGHT)
            feature.repository.login(a.getString("email"),a.getString("password"))
            scenario = ActivityScenario.launch(MainActivity::class.java);started = true;bind();waitUser(a.getLong("userId"))
            tab("CONTACTS")
            compose.waitUntil(15000) { contacts().uiState.value.friends.size == 2 }
            val peer=accounts.getJSONObject(1).getLong("userId");val blocked=accounts.getJSONObject(2).getLong("userId")
            compose.onNodeWithText("Quản lý").assertDoesNotExist();compose.onNodeWithTag("main_tab_CALLS").assertDoesNotExist()
            val tabs=listOf("CHATS","CONTACTS","PROFILE").map { compose.onNodeWithTag("main_tab_$it").fetchSemanticsNode().boundsInRoot }
            assertEquals(tabs[0].width,tabs[1].width,1f);assertEquals(tabs[1].width,tabs[2].width,1f)
            for(id in listOf(peer,blocked)) {
                compose.onNodeWithTag("friend_voice_$id").assertIsDisplayed().assertHasClickAction()
                compose.onNodeWithTag("friend_video_$id").assertIsDisplayed().assertHasClickAction()
            }
            shot("three_tab_footer");shot("contacts_call_icons");shot("contacts_light")
            // Real call buttons are intentionally NOT pressed in MainActivity.
            settings.setThemePreference(AppThemePreference.DARK)
            compose.waitUntil(5000) {
                var dark=false;scenario.onActivity { dark=(it.window.decorView.background as? android.graphics.drawable.ColorDrawable)?.color==vn.edu.hcmute.androidchat.ui.theme.DarkColorScheme.background.toArgbCompat() };dark
            }
            shot("contacts_dark")
            settings.setThemePreference(AppThemePreference.LIGHT);compose.waitForIdle()
            compose.onNodeWithTag("friend_info_$peer").performTouchInput { longClick() }
            compose.onNodeWithTag("friend_menu_$peer").assertIsDisplayed();shot("contacts_long_press")
            compose.onNodeWithText("Hủy kết bạn").performClick();compose.onNodeWithText("Hủy").performClick()
            assertTrue(contacts().uiState.value.friends.any{it.id==peer})
            compose.onNodeWithTag("friend_$peer").performTouchInput { swipeLeft() }
            compose.onNodeWithTag("friend_unfriend_$peer").assertIsDisplayed();compose.onNodeWithTag("friend_block_$peer").assertIsDisplayed()
            shot("contacts_swipe_left")
            compose.onNodeWithTag("friend_$peer").performTouchInput { swipeRight() }
            compose.onNodeWithTag("friend_block_$peer").assertDoesNotExist()
            compose.onNodeWithTag("friend_info_$peer").performClick()
            compose.waitUntil(15000) { compose.onAllNodesWithContentDescription("Quay lại").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithTag("main_bottom_nav").assertDoesNotExist()
            Espresso.pressBack();compose.onNodeWithTag("main_tab_CONTACTS").assertIsSelected()
            compose.onNodeWithTag("friend_info_$peer").performTouchInput { longClick() };Espresso.pressBack()
            compose.onNodeWithTag("friend_menu_$peer").assertDoesNotExist()
            scenario.recreate();bind();waitUser(a.getLong("userId"));compose.onNodeWithTag("main_tab_CONTACTS").assertIsSelected()
            compose.onNodeWithTag("friend_$peer").performTouchInput { swipeLeft() }
            compose.onNodeWithTag("friend_unfriend_$peer").performClick();compose.onNodeWithText("Xác nhận").performClick()
            compose.waitUntil(15000) { contacts().uiState.value.unfriendInProgressId==null && contacts().uiState.value.friends.none{it.id==peer} }
            assertNull(contacts().uiState.value.errorMessage)
            compose.onNodeWithTag("friend_info_$blocked").performTouchInput { longClick() }
            compose.onNodeWithText("Chặn").performClick();compose.onNodeWithText("Hủy").performClick()
            assertTrue(contacts().uiState.value.friends.any{it.id==blocked})
            compose.onNodeWithTag("friend_info_$blocked").performTouchInput { longClick() }
            compose.onNodeWithText("Chặn").performClick();compose.onNodeWithText("Xác nhận").performClick()
            compose.waitUntil(15000) { contacts().uiState.value.blockedUserInProgressId==null && contacts().uiState.value.blockedUsers.any{it.id==blocked} }
            assertNull(contacts().uiState.value.errorMessage)
            result.put("threeTabFooterEqualWidths","PASS").put("lightDarkFriendIcons","PASS").put("longPressBackCancel","PASS")
                .put("swipeLeftRightNoMutation","PASS").put("directChatBack","PASS").put("recreate","PASS")
                .put("confirmedUnfriendAndBlockRealApi","PASS").put("fixtureUserId",a.getLong("userId"))
                .put("unfriendedPeer",peer).put("blockedPeer",blocked).put("realCallButtonsPressed",false)

        } finally {
            if(started)scenario.close()
            runCatching { feature.repository.logout() }
            if(original == null)store.clear() else store.write(original)
            settings.setThemePreference(theme);settings.setLanguagePreference(language)
            result.put("originalSessionRestored",runCatching { feature.repository.restoreSession()?.sessionId == original?.session?.id }.getOrDefault(false))
            result.put("themeLanguageRestored",settings.themePreference.first()==theme && settings.languagePreference.first()==language)
            file.delete();File(context.cacheDir,"ui11-results.json").writeText(result.toString(2))

        }
    }
}
private fun androidx.compose.ui.graphics.Color.toArgbCompat():Int = android.graphics.Color.argb((alpha*255).toInt(),(red*255).toInt(),(green*255).toInt(),(blue*255).toInt())
