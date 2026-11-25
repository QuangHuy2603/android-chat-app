package vn.edu.hcmute.androidchat

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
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
import vn.edu.hcmute.androidchat.feature.chat.viewmodel.ChatListViewModel
import vn.edu.hcmute.androidchat.feature.chat.viewmodel.ChatRoomViewModel
import vn.edu.hcmute.androidchat.feature.contacts.viewmodel.ContactsViewModel
import vn.edu.hcmute.androidchat.feature.settings.data.AuthAppSettingsStore
import vn.edu.hcmute.androidchat.feature.settings.model.AppLanguage

/** Requires host-staged private QA inputs. Does not mutate demo friendships or send messages. */
class Ui04LiveDeviceTest {
    @get:Rule val compose = createEmptyComposeRule()
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var scenario: ActivityScenario<MainActivity>
    private lateinit var auth: AuthViewModel
    private lateinit var sessions: SessionViewModels
    private val denyFactory = object : ViewModelProvider.Factory {
        override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T = error("Expected existing session model")
    }
    private fun contacts() = sessions.get(ContactsViewModel::class.java) { denyFactory }
    private fun list() = sessions.get(ChatListViewModel::class.java) { denyFactory }
    private fun room() = sessions.get(ChatRoomViewModel::class.java) { denyFactory }

    @Test(timeout = 180000) fun liveAccountSwitchAndFixtureFriendsThroughMainActivity() = runBlocking<Unit> {
        val inputFile = File(context.cacheDir,"ui04-private-input.json")
        val input = JSONObject(inputFile.readText())
        val originalStore = KeystoreAuthSessionStore(context)
        val original = originalStore.read()
        val settings = AuthAppSettingsStore(context)
        val language = settings.languagePreference.first()
        val theme = settings.themePreference.first()
        val feature = AuthFeature(context,"http://127.0.0.1:18080")
        var started = false
        var installedTestSession = false
        val result = JSONObject()
        try {
            settings.setLanguagePreference(AppLanguage.VIETNAMESE)
            val demoA = input.getJSONObject("demoA"); val demoB = input.getJSONObject("demoB")
            feature.repository.login(demoA.getString("email"),demoA.getString("password"))
            installedTestSession = true
            scenario = ActivityScenario.launch(MainActivity::class.java); started = true
            scenario.onActivity { activity ->
                auth = ViewModelProvider(activity)[AuthViewModel::class.java]
                sessions = ViewModelProvider(activity)[SessionViewModels::class.java]
            }
            awaitUser(17)
            compose.onNodeWithTag("main_search_entry").performClick()
            compose.onNodeWithTag("unified_search_field").performTextReplacement("demo10")
            compose.waitUntil(15000) { contacts().uiState.value.hasSearched }
            assertTrue(contacts().uiState.value.users.any { it.username == "demo10" })
            val oldContacts = contacts()
            logoutUi()
            login(demoB); awaitUser(18)
            assertFreshSession(oldContacts)
            scenario.moveToState(Lifecycle.State.CREATED); scenario.moveToState(Lifecycle.State.RESUMED)
            assertEquals("",contacts().uiState.value.query)
            compose.onNodeWithText("Danh bạ").performClick()
            compose.onNodeWithTag("main_search_entry").performClick()
            compose.onNodeWithTag("unified_search_field").assert(SemanticsMatcher.expectValue(androidx.compose.ui.semantics.SemanticsProperties.EditableText, androidx.compose.ui.text.AnnotatedString("")))
            val bContacts = contacts()
            logoutUi(); login(demoA); awaitUser(17); assertFreshSession(bContacts)
            result.put("demo01_search_demo10_logout_demo02", "PASS")
            result.put("demo02_logout_demo01", "PASS")
            result.put("backgroundForeground", "PASS")
            // Switch to host-created dedicated fixture. Demo friendships are never touched.
            logoutUi(); val fixture = input.getJSONObject("fixture"); login(fixture); awaitUser(fixture.getLong("userId"))
            compose.onNodeWithTag("main_search_entry").performClick()
            for (query in listOf(input.getString("peerName"), input.getString("peerUsername"), input.getString("peerPhone"))) {
                compose.onAllNodes(hasSetTextAction()).onFirst().performTextReplacement(query)
                compose.waitUntil(15000) { contacts().uiState.value.hasSearched && !contacts().uiState.value.isLoading }
                assertTrue(contacts().uiState.value.users.any { it.id == input.getLong("peerId") })
                assertTrue(contacts().uiState.value.users.all { it.normalizedPhone == null && it.email == null })
            }
            result.put("globalNameUsernamePhoneSearch", "PASS")
            compose.onAllNodes(hasSetTextAction()).onFirst().performTextReplacement("")
            androidx.test.espresso.Espresso.closeSoftKeyboard()
            compose.onNodeWithContentDescription("Quay lại").performClick()
            compose.onNodeWithText("Danh bạ").performClick()
            compose.waitUntil(15000) { contacts().uiState.value.hasLoadedConnections }
            val peerId = input.getLong("peerId")
            val peerName = input.getString("peerName")
            assertTrue(contacts().uiState.value.friends.any { it.id == peerId })
            compose.onNodeWithText(peerName).performClick()
            compose.waitUntil(15000) { room().uiState.value.conversationId > 0 }
            val directId = room().uiState.value.conversationId
            assertEquals(peerId, room().uiState.value.peerUserId)
            assertEquals(peerName, room().uiState.value.conversationTitle)
            assertTrue(room().uiState.value.messages.isEmpty())
            compose.onNode(hasText("Quay lại") or hasContentDescription("Quay lại")).performClick()
            compose.onNodeWithText(peerName).assertIsDisplayed()
            compose.onNodeWithText(peerName).performClick()
            compose.waitUntil(10000) { compose.onAllNodesWithContentDescription("Quay lại").fetchSemanticsNodes().isNotEmpty() }
            assertEquals(directId, room().uiState.value.conversationId)
            compose.onNode(hasText("Quay lại") or hasContentDescription("Quay lại")).performClick()
            compose.onNodeWithTag("friend_info_$peerId").performTouchInput { longClick() }
            compose.onNodeWithText("Hủy kết bạn").performClick()
            compose.onNodeWithText("Hủy").performClick()
            assertTrue(contacts().uiState.value.friends.any { it.id == peerId })
            compose.onNodeWithTag("friend_info_$peerId").performTouchInput { longClick() }
            compose.onNodeWithText("Hủy kết bạn").performClick()
            compose.onNodeWithText("Xác nhận").performClick()
            compose.waitUntil(15000) { contacts().uiState.value.unfriendInProgressId == null && contacts().uiState.value.friends.none { it.id == peerId } }
            assertNull(contacts().uiState.value.errorMessage)
            result.put("fixtureDirectOpenRepeatBack", "PASS").put("fixtureUnfriendCancelConfirm", "PASS").put("directId", directId)
        } finally {
            if (started) scenario.close()
            if (installedTestSession) runCatching { feature.repository.logout() } // only the test-installed current session
            if (original == null) originalStore.clear() else originalStore.write(original)
            settings.setLanguagePreference(language); settings.setThemePreference(theme)
            result.put("originalSessionActive", runCatching { feature.repository.restoreSession()?.sessionId == original?.session?.id }.getOrDefault(false))
            inputFile.delete()
            result.put("originalCredentialsRestored", originalStore.read()?.session?.id == original?.session?.id)
            result.put("languageRestored", settings.languagePreference.first() == language)
            result.put("themeRestored", settings.themePreference.first() == theme)
            File(context.cacheDir,"ui04-live-device-results.json").writeText(result.toString(2))
        }
    }

    private fun awaitUser(id: Long) {
        compose.waitUntil(20000) { !auth.uiState.value.isRestoringSession && auth.uiState.value.authenticatedUser?.user?.id == id }
        compose.waitUntil(15000) { sessions.userId == id && contacts().uiState.value.hasLoadedConnections }
    }
    private fun assertFreshSession(previous: ContactsViewModel) {
        assertTrue(previous !== contacts()); assertEquals("",contacts().uiState.value.query)
        assertTrue(contacts().uiState.value.users.isEmpty()); assertNull(contacts().uiState.value.phoneResult)
        assertEquals("",list().uiState.value.searchQuery)
        assertTrue(list().uiState.value.searchMessageResults.isEmpty())
        assertEquals(0L,room().uiState.value.conversationId)
    }
    private fun login(account: JSONObject) {
        scenario.onActivity {
            auth.onEmailChanged(account.getString("email")); auth.onPasswordChanged(account.getString("password")); auth.submit()
        }
        // Predicate assertions never dump a password-containing semantics tree.
        compose.waitUntil(20000) { auth.uiState.value.authenticatedUser != null }
    }
    private fun logoutUi() {
        // Contacts and room back navigation return to the chat list first.
        repeat(3) {
            if (compose.onAllNodes(hasText("Quay lại") or hasContentDescription("Quay lại")).fetchSemanticsNodes().isNotEmpty()) compose.onNode(hasText("Quay lại") or hasContentDescription("Quay lại")).performClick()
        }
        compose.onNodeWithText("Cá nhân").performClick()
        compose.onNodeWithTag("profile_settings").performClick()
        compose.onNodeWithTag("settings_logout").assertIsDisplayed().performClick()
        compose.onAllNodesWithText("Đăng xuất").onLast().performClick()
        compose.waitUntil(20000) { auth.uiState.value.authenticatedUser == null && !auth.uiState.value.isLoading }
    }
}
