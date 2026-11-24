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
class Ui10FormIntegrityDeviceTest {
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
    private fun tab(name: String) {
        repeat(3) {
            if(compose.onAllNodesWithTag("main_bottom_nav").fetchSemanticsNodes().isEmpty()) {
                androidx.test.espresso.Espresso.closeSoftKeyboard()
                when {
                    compose.onAllNodesWithTag("settings_screen").fetchSemanticsNodes().isNotEmpty() -> compose.onNodeWithTag("settings_back").performClick()
                    compose.onAllNodesWithTag("settings_edit_profile").fetchSemanticsNodes().isNotEmpty() -> compose.onNodeWithTag("settings_back").performClick()
                    compose.onAllNodesWithTag("appearance_language_screen").fetchSemanticsNodes().isNotEmpty() -> compose.onNodeWithTag("settings_back").performClick()
                    else -> androidx.test.espresso.Espresso.pressBack()
                }
            }
        }
        compose.onNodeWithTag("main_tab_$name").performClick()
        if(name=="PROFILE") {
            compose.onNodeWithTag("profile_settings").performClick()
            compose.onNodeWithTag("settings_entry_bio").performClick()
        }
    }
    private fun shot(name: String) {
        compose.waitForIdle()
        val bitmap = requireNotNull(inst.uiAutomation.takeScreenshot())
        File(context.cacheDir, "ui10_$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG,100,it) }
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
        compose.onNodeWithTag("settings_back").performClick()
        compose.onNodeWithTag("settings_logout").assertIsDisplayed().performClick()
        compose.onAllNodesWithText("Đăng xuất").onLast().performClick()
        compose.waitUntil(15000) { auth.uiState.value.authenticatedUser == null && !auth.uiState.value.isLoading }
    }
    private fun openGroup() {
        compose.onNodeWithTag("main_plus").performClick()
        compose.onNodeWithTag("main_create_group").performClick()
    }
    @Test(timeout=180000) fun deferredAvatarAndFlowScopedGroupWithRealQaPersistence() = runBlocking<Unit> {
        val file = File(context.cacheDir,"ui10-private-input.json")
        val input = JSONObject(file.readText());val accounts = input.getJSONArray("accounts")
        val a = accounts.getJSONObject(0);val b = accounts.getJSONObject(1)
        assertTrue(a.getLong("userId") > 26 && a.getString("email").startsWith("ui10_"))
        val store = KeystoreAuthSessionStore(context);val original = store.read()
        val feature = AuthFeature(context,"http://127.0.0.1:18080")
        val settings = AuthAppSettingsStore(context);val theme = settings.themePreference.first();val language = settings.languagePreference.first()
        val result = JSONObject();var started = false
        try {
            settings.setLanguagePreference(AppLanguage.VIETNAMESE);settings.setThemePreference(AppThemePreference.LIGHT)
            feature.repository.login(a.getString("email"),a.getString("password"))
            scenario = ActivityScenario.launch(MainActivity::class.java);started = true;bind();waitUser(a.getLong("userId"))
            // Exact, temporary synthetic URI grants; no SAF/system settings changes.
            context.startActivity(Intent().setClassName("vn.edu.hcmute.androidchat.test","vn.edu.hcmute.androidchat.qa.Phase8QaActivity")
                .putExtra("operation","grant").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            compose.waitUntil(8000) {
                context.checkUriPermission(Phase8FixtureProvider.uri("QA7_test_image.png"),android.os.Process.myPid(),android.os.Process.myUid(),Intent.FLAG_GRANT_READ_URI_PERMISSION) == android.content.pm.PackageManager.PERMISSION_GRANTED
            }
            inst.waitForIdleSync()
            val bytes = requireNotNull(decodeScaledBitmapBytes(context.contentResolver,Phase8FixtureProvider.uri("QA7_test_image.png")))
            tab("PROFILE")
            val saved = feature.repository.currentUser()
            scenario.onActivity { auth.uploadAvatar(bytes,"image/jpeg");auth.onProfileBioChanged("UI10 unsaved bio") }
            compose.waitUntil(5000) { auth.uiState.value.pendingAvatar != null }
            assertEquals(saved.avatarUrl,feature.repository.currentUser().avatarUrl)
            assertEquals(saved.avatarUrl,auth.uiState.value.authenticatedUser!!.user.avatarUrl)
            shot("avatar_preview_before_save")
            tab("CHATS");tab("PROFILE")
            assertNull(auth.uiState.value.pendingAvatar)
            assertEquals(saved.bio.orEmpty(),auth.uiState.value.profileBio)
            assertEquals(saved.avatarUrl,feature.repository.currentUser().avatarUrl)
            shot("avatar_after_cancel")
            scenario.onActivity { auth.uploadAvatar(bytes,"image/jpeg") }
            Espresso.pressBack();compose.onNodeWithTag("main_tab_PROFILE").assertIsSelected()
            assertNull(auth.uiState.value.pendingAvatar)
            tab("PROFILE");scenario.onActivity { auth.uploadAvatar(bytes,"image/jpeg") }
            logout();login(b)
            assertNull(auth.uiState.value.pendingAvatar)
            assertEquals(b.getString("displayName"),auth.uiState.value.profileDisplayName)
            logout();login(a)
            assertEquals(saved.avatarUrl,feature.repository.currentUser().avatarUrl)
            tab("PROFILE");scenario.onActivity { auth.uploadAvatar(bytes,"image/jpeg") }
            compose.onNodeWithText("Lưu thay đổi").performScrollTo().performClick()
            compose.waitUntil(20000) { auth.uiState.value.profileSaved && !auth.uiState.value.isLoading }
            val committed = feature.repository.currentUser()
            assertNotEquals(saved.avatarUrl,committed.avatarUrl)
            assertEquals(committed.avatarUrl,auth.uiState.value.authenticatedUser!!.user.avatarUrl)
            assertNull(auth.uiState.value.pendingAvatar)
            shot("avatar_after_save")
            scenario.recreate();bind();waitUser(a.getLong("userId"))
            assertEquals(committed.avatarUrl,auth.uiState.value.authenticatedUser!!.user.avatarUrl)
            result.put("avatarDeferredCancelTabBackLogoutSaveRecreate","PASS").put("avatarUrl",committed.avatarUrl).put("fixtureUserId",a.getLong("userId"))
            val chatApi = vn.edu.hcmute.androidchat.feature.chat.data.OkHttpChatApiService()
            suspend fun groups() = chatApi.listConversations("http://127.0.0.1:18080",requireNotNull(feature.tokenProvider.accessToken()),null,100).getOrThrow().items
            val beforeGroupIds = groups().map { it.id }.toSet()
            tab("CHATS");openGroup()
            compose.onNode(hasSetTextAction()).performTextReplacement("UI10 discard draft")
            for(i in 1..2) compose.onNodeWithText(accounts.getJSONObject(i).getString("displayName")).performClick()
            Espresso.closeSoftKeyboard();assertEquals(2,group().uiState.value.selectedMemberIds.size)
            shot("group_draft_before_cancel")
            scenario.moveToState(Lifecycle.State.CREATED);scenario.moveToState(Lifecycle.State.RESUMED)
            assertEquals("UI10 discard draft",group().uiState.value.groupName)
            var originalOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            scenario.onActivity { originalOrientation = it.requestedOrientation;it.requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE }
            try {
                compose.waitUntil(12000) { context.resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE }
                bind();waitUser(a.getLong("userId"))
                assertEquals("UI10 discard draft",group().uiState.value.groupName)
                assertEquals(2,group().uiState.value.selectedMemberIds.size)
                scenario.onActivity { it.requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT }
                compose.waitUntil(12000) { context.resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_PORTRAIT }
                bind();waitUser(a.getLong("userId"))
            } finally { scenario.onActivity { it.requestedOrientation = originalOrientation } }
            scenario.recreate();bind();waitUser(a.getLong("userId"))
            assertEquals("UI10 discard draft",group().uiState.value.groupName)
            assertEquals(2,group().uiState.value.selectedMemberIds.size)
            Espresso.pressBack();openGroup()
            assertEquals("",group().uiState.value.groupName);assertTrue(group().uiState.value.selectedMemberIds.isEmpty())
            shot("group_form_after_reopen")
            assertEquals(beforeGroupIds,groups().map { it.id }.toSet())
            // Depart and cross an authenticated session boundary, then open a fresh flow.
            compose.onNode(hasSetTextAction()).performTextReplacement("UI10 logout draft")
            Espresso.closeSoftKeyboard();Espresso.pressBack();logout();login(b)
            openGroup();assertEquals("",group().uiState.value.groupName);assertTrue(group().uiState.value.selectedMemberIds.isEmpty())
            Espresso.pressBack();logout();login(a);openGroup()
            compose.onNode(hasSetTextAction()).performTextReplacement(input.getString("groupName"))
            for(i in 1..2) compose.onNodeWithText(accounts.getJSONObject(i).getString("displayName")).performClick()
            Espresso.closeSoftKeyboard()
            compose.onNode(hasText("Tạo nhóm") and hasClickAction()).performClick()
            compose.waitUntil(20000) { compose.onAllNodesWithTag("main_bottom_nav").fetchSemanticsNodes().isEmpty() && group().uiState.value.groupName.isEmpty() }
            val created = groups().filter { it.title == input.getString("groupName") }
            assertEquals(1,created.size)
            val members = chatApi.listGroupMembers("http://127.0.0.1:18080",requireNotNull(feature.tokenProvider.accessToken()),created.single().id).getOrThrow()
            assertEquals((0..2).map { accounts.getJSONObject(it).getLong("userId") }.toSet(),members.map { it.userId }.toSet())
            result.put("groupId",created.single().id).put("groupMemberCount",members.size)
            result.put("avatarUploadSha256",java.security.MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) })
            result.put("groupCommittedName",input.getString("groupName")).put("groupFlowBackgroundRecreateDiscardCommit","PASS")
            Espresso.pressBack();tab("CHATS");shot("topbar_light_white_foreground")
            settings.setThemePreference(AppThemePreference.DARK)
            compose.waitForIdle();compose.waitUntil(5000) {
                var dark=false;scenario.onActivity { dark=(it.window.decorView.background as? android.graphics.drawable.ColorDrawable)?.color == vn.edu.hcmute.androidchat.ui.theme.DarkColorScheme.background.toArgbCompat() };dark
            }
            shot("topbar_dark_unchanged")
        } finally {
            if(started)scenario.close()
            runCatching { feature.repository.logout() }
            if(original == null)store.clear() else store.write(original)
            settings.setThemePreference(theme);settings.setLanguagePreference(language)
            result.put("originalSessionRestored",runCatching { feature.repository.restoreSession()?.sessionId == original?.session?.id }.getOrDefault(false))
            result.put("themeLanguageRestored",settings.themePreference.first()==theme && settings.languagePreference.first()==language)
            file.delete();File(context.cacheDir,"ui10-results.json").writeText(result.toString(2))
            context.startActivity(Intent().setClassName("vn.edu.hcmute.androidchat.test","vn.edu.hcmute.androidchat.qa.Phase8QaActivity")
                .putExtra("operation","cleanup").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}
private fun androidx.compose.ui.graphics.Color.toArgbCompat():Int = android.graphics.Color.argb((alpha*255).toInt(),(red*255).toInt(),(green*255).toInt(),(blue*255).toInt())
