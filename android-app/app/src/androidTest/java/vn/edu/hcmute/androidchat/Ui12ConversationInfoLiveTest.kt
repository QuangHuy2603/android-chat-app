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
class Ui12ConversationInfoLiveTest {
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
        File(context.cacheDir, "ui12_$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG,100,it) }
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
        compose.onNodeWithText("Đăng xuất").performScrollTo().performClick()
        compose.onAllNodesWithText("Đăng xuất").onLast().performClick()
        compose.waitUntil(15000) { auth.uiState.value.authenticatedUser == null && !auth.uiState.value.isLoading }
    }
    private fun openGroup() {
        compose.onNodeWithTag("main_plus").performClick()
        compose.onNodeWithTag("main_create_group").performClick()
    }
    @Test(timeout=180000) fun existingDirectInfoPreviewBackDraftAndAccountIsolation() = runBlocking<Unit> {
        val file = File(context.cacheDir,"ui12-private-input.json")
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
            tab("CHATS")
            compose.waitUntil(20000) { chats().uiState.value.conversations.any { it.peerUserId==19L } }
            val direct=chats().uiState.value.conversations.first { it.peerUserId==19L }
            compose.onNodeWithText("Tất cả").performClick()
            compose.onNodeWithText(direct.title).performScrollTo().performClick()
            compose.waitUntil(15000) { room().uiState.value.conversationId==direct.id && !room().uiState.value.isLoading && room().uiState.value.messages.isNotEmpty() }
            val before=room().uiState.value.messages.associate { it.localId to it.content }
            compose.onNodeWithTag("direct_chat_title").assertTextEquals(direct.title)
            compose.onNodeWithTag("chat_voice").assertIsDisplayed();compose.onNodeWithTag("chat_video").assertIsDisplayed()
            compose.onNodeWithContentDescription("Tìm kiếm tin nhắn").assertDoesNotExist()
            compose.onNodeWithContentDescription("Hình nền chat").assertDoesNotExist()
            shot("chat_topbar_light")
            compose.onNodeWithTag("chat_composer").performTextReplacement("UI12 unsent QA draft")
            Espresso.closeSoftKeyboard()
            compose.onNodeWithTag("direct_chat_info_entry").performClick()
            compose.onNodeWithTag("conversation_info_screen").assertIsDisplayed()
            compose.onNodeWithTag("main_bottom_nav").assertDoesNotExist()
            compose.onNodeWithTag("info_peer_name").assertTextEquals(direct.title)
            compose.onNodeWithTag("info_edit").assertIsNotEnabled()
            compose.onAllNodes(hasClickAction()).assertCountEquals(2)
            shot("conversation_info_top")
            compose.onNodeWithTag("info_media").performScrollTo();shot("conversation_info_media")
            for(tag in listOf("info_common_groups","info_add_group","info_notifications","info_classify","info_translate","info_hide","info_protect","info_report")) {
                compose.onNodeWithTag("info_content").performScrollToNode(hasTestTag(tag))
                compose.onNodeWithTag(tag).assertIsNotEnabled().assertHasNoClickAction()
                compose.onNodeWithTag(tag).performTouchInput { click() }
            }
            shot("conversation_info_bottom")
            compose.onNodeWithTag("info_back").performClick()
            assertEquals(direct.id,room().uiState.value.conversationId)
            assertEquals("UI12 unsent QA draft",room().uiState.value.draftText)
            assertTrue(room().uiState.value.messages.associate { it.localId to it.content }.entries.containsAll(before.entries))
            settings.setThemePreference(AppThemePreference.DARK)
            compose.waitUntil(5000) {
                var dark=false;scenario.onActivity { dark=(it.window.decorView.background as? android.graphics.drawable.ColorDrawable)?.color==vn.edu.hcmute.androidchat.ui.theme.DarkColorScheme.background.toArgbCompat() };dark
            }
            shot("chat_topbar_dark");compose.onNodeWithTag("direct_chat_info_entry").performClick();shot("conversation_info_dark")
            scenario.recreate();bind();waitUser(17L)
            compose.onNodeWithTag("conversation_info_screen").assertIsDisplayed();compose.onNodeWithTag("info_peer_name").assertTextEquals(direct.title)
            Espresso.pressBack();compose.onNodeWithTag("direct_chat_topbar").assertIsDisplayed()
            assertEquals(direct.id,room().uiState.value.conversationId);assertEquals("UI12 unsent QA draft",room().uiState.value.draftText)
            compose.onNodeWithTag("direct_chat_info_entry").performClick()
            scenario.onActivity { auth.logout() }
            compose.waitUntil(15000) { auth.uiState.value.authenticatedUser==null && !auth.uiState.value.isLoading }
            login(b)
            compose.onNodeWithTag("conversation_info_screen").assertDoesNotExist()
            assertEquals(0L,room().uiState.value.conversationId);assertEquals("",room().uiState.value.draftText)
            result.put("directId",direct.id).put("peerId",19).put("topbarAndPreviewLightDark","PASS")
                .put("previewRowsDisabledNoAction","PASS").put("headerHardwareBackDraftMessages","PASS")
                .put("infoRecreate","PASS").put("logoutToOtherAccountIsolation","PASS").put("callMediaStarted",false)

        } finally {
            if(started)scenario.close()
            runCatching { feature.repository.logout() }
            if(original == null)store.clear() else store.write(original)
            settings.setThemePreference(theme);settings.setLanguagePreference(language)
            result.put("originalSessionRestored",runCatching { feature.repository.restoreSession()?.sessionId == original?.session?.id }.getOrDefault(false))
            result.put("themeLanguageRestored",settings.themePreference.first()==theme && settings.languagePreference.first()==language)
            file.delete();File(context.cacheDir,"ui12-results.json").writeText(result.toString(2))

        }
    }
}
private fun androidx.compose.ui.graphics.Color.toArgbCompat():Int = android.graphics.Color.argb((alpha*255).toInt(),(red*255).toInt(),(green*255).toInt(),(blue*255).toInt())
