package vn.edu.hcmute.androidchat

import android.graphics.Bitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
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
import vn.edu.hcmute.androidchat.feature.chat.viewmodel.ChatListViewModel
import vn.edu.hcmute.androidchat.feature.chat.viewmodel.ChatRoomViewModel
import vn.edu.hcmute.androidchat.feature.contacts.data.PreferencesRecentContactHistory
import vn.edu.hcmute.androidchat.feature.contacts.viewmodel.ContactsViewModel
import vn.edu.hcmute.androidchat.feature.settings.data.AuthAppSettingsStore
import vn.edu.hcmute.androidchat.feature.settings.model.*

/** Actual MainActivity / HTTP / PostgreSQL QA; no requests/messages/relationships are created. */
class Ui06UnifiedSearchLiveTest {
    @get:Rule val compose=createEmptyComposeRule()
    private val inst get()=InstrumentationRegistry.getInstrumentation()
    private val context get()=inst.targetContext
    private lateinit var scenario:ActivityScenario<MainActivity>
    private lateinit var auth:AuthViewModel
    private lateinit var sessions:SessionViewModels
    private var input=JSONObject()
    private var result=JSONObject()
    private val existing=object:ViewModelProvider.Factory {
        override fun <T:androidx.lifecycle.ViewModel> create(modelClass:Class<T>):T=error("Expected existing session model")
    }
    private fun contacts()=sessions.get(ContactsViewModel::class.java){existing}
    private fun chats()=sessions.get(ChatListViewModel::class.java){existing}
    private fun room()=sessions.get(ChatRoomViewModel::class.java){existing}
    private fun imeVisible():Boolean {
        var visible=false
        scenario.onActivity { visible=ViewCompat.getRootWindowInsets(it.window.decorView)?.isVisible(WindowInsetsCompat.Type.ime())==true }
        return visible
    }
    private fun field()=compose.onNodeWithTag("unified_search_field")
    private fun waitSearch() { compose.waitUntil(15000) { contacts().uiState.value.hasSearched && !contacts().uiState.value.isLoading } }
    private fun query(q:String) { field().performTextReplacement(q);if(q.isNotBlank()&&q.trim().length>=2)waitSearch() }
    private fun backHeader()=compose.onNode(hasText("Quay lại") or hasContentDescription("Quay lại")).performClick()
    private fun awaitUser(id:Long) {
        compose.waitUntil(20000) { auth.uiState.value.authenticatedUser?.user?.id==id && sessions.userId==id && contacts().uiState.value.hasLoadedConnections }
        val user=requireNotNull(auth.uiState.value.authenticatedUser).user
        compose.onNodeWithTag("chat_account_header").assertDoesNotExist()
        compose.onNodeWithTag("main_tab_PROFILE").performClick()
        compose.onNodeWithTag("profile_v1_name").assertTextEquals(user.displayName.ifBlank{user.username})
        compose.onNodeWithTag("profile_username").assertTextEquals(user.username)
        compose.onNodeWithTag("main_search_top_bar").assertDoesNotExist()
        compose.onNodeWithTag("main_tab_CHATS").performClick()
    }
    private fun openChats() {
        compose.onNodeWithTag("main_search_entry").performClick()
        assertSearchKeyboard()
    }
    private fun assertSearchKeyboard() {
        compose.onAllNodesWithTag("main_bottom_nav").assertCountEquals(0)
        compose.onAllNodesWithTag("unified_search_screen").assertCountEquals(1)
        field().assertIsFocused()
        compose.onAllNodes(hasSetTextAction()).assertCountEquals(1)
        compose.waitUntil(10000) { imeVisible() }
        val header=field().fetchSemanticsNode().boundsInRoot
        val content=compose.onNodeWithTag("unified_search_content").fetchSemanticsNode().boundsInRoot
        assertTrue(content.height>80);assertTrue(content.top>=header.bottom)
    }
    private fun mainTab(name:String) {
        compose.onNodeWithTag("main_tab_$name").performClick()
        compose.onAllNodesWithTag("main_bottom_nav").assertCountEquals(1)
        for(tab in listOf("CHATS","CONTACTS","PROFILE")) {
            if(tab==name) compose.onNodeWithTag("main_tab_$tab").assertIsSelected()
            else compose.onNodeWithTag("main_tab_$tab").assertIsNotSelected()
        }
        compose.onNodeWithTag("main_tab_$name").performClick().assertIsSelected()
    }
    private suspend fun verifyBlueMainTabs(settings: AuthAppSettingsStore) {
        val names=mapOf("CHATS" to "chat", "CONTACTS" to "contacts", "PROFILE" to "profile")
        var reference:androidx.compose.ui.geometry.Rect?=null
        for((theme,suffix) in listOf(AppThemePreference.LIGHT to "light", AppThemePreference.DARK to "dark")) {
            settings.setThemePreference(theme)
            compose.waitUntil(5000) { settingsThemeIsDark(theme==AppThemePreference.DARK) }
            for((tab,file) in names) {
                mainTab(tab)
                if(tab=="PROFILE") {
                    compose.onNodeWithTag("profile_topbar").assertIsDisplayed()
                    compose.onNodeWithTag("main_search_top_bar").assertDoesNotExist()
                    compose.onNodeWithTag("main_plus").assertDoesNotExist()
                    compose.onNodeWithTag("profile_username").assertTextEquals("demo01")
                    compose.onNodeWithTag("profile_settings").performClick()
                    verifyPrivacy(suffix)
                    continue
                }
                compose.onAllNodesWithTag("main_search_top_bar").assertCountEquals(1)
                compose.onAllNodesWithTag("main_search_entry").assertCountEquals(1)
                val bar=compose.onNodeWithTag("main_search_top_bar").fetchSemanticsNode().boundsInRoot
                if(reference==null) reference=bar else assertEquals(reference,bar)
                compose.onNodeWithTag("chat_account_header").assertDoesNotExist()
                compose.onNodeWithText("Trang cá nhân").assertDoesNotExist()
                if(tab=="CONTACTS") compose.onAllNodesWithText("Danh bạ").assertCountEquals(1)
                val content=when(tab) { "CHATS" -> "chat_conversation_list"; "CONTACTS" -> "contacts_content"; "CALLS" -> "call_history"; else -> "profile_content" }
                if(tab=="CALLS") compose.waitUntil(15000) { compose.onAllNodesWithText("Chưa có cuộc gọi nào").fetchSemanticsNodes().isNotEmpty() }
                compose.onNodeWithTag(content).performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.ScrollBy) { it(0f,-100000f) }
                verifyFlatIdle(tab, bar, theme==AppThemePreference.DARK)
                shot("ui081_${file}_idle${if(suffix=="dark") "_dark" else ""}")
                compose.onNodeWithTag(content).performTouchInput { swipeUp() }
                assertEquals(bar,compose.onNodeWithTag("main_search_top_bar").fetchSemanticsNode().boundsInRoot)
                compose.onNodeWithTag("main_search_entry").performClick();assertSearchKeyboard()
                if(tab=="CHATS") {
                    if(suffix=="light") { shot("ui081_search_active");shot("ui081_search_keyboard") }
                    else { Thread.sleep(750); shot("ui081_search_dark") }
                }
                backHeader();compose.waitUntil(5000) { !imeVisible() };compose.onNodeWithTag("main_tab_$tab").assertIsSelected()
                verifyFlatIdle(tab, bar, theme==AppThemePreference.DARK)
                compose.onNodeWithTag("main_plus").performClick()
                compose.onNodeWithTag("main_plus_menu").assertIsDisplayed()
                compose.onNodeWithTag("main_create_group").assertIsDisplayed()
                compose.onNodeWithTag("main_friend_requests").assertIsDisplayed()
                compose.onNodeWithText("Tìm/thêm bạn").assertDoesNotExist()
                if(tab=="CHATS") shot(if(suffix=="light") "ui09_plus_menu_new" else "ui09_plus_menu_dark")
                compose.onNodeWithTag("main_create_group").performClick()
                compose.onNodeWithTag("main_search_top_bar").assertDoesNotExist()
                compose.onNodeWithTag("main_bottom_nav").assertDoesNotExist()
                backHeader();compose.onNodeWithTag("main_tab_$tab").assertIsSelected()
                compose.onNodeWithTag("main_plus").performClick()
                compose.onNodeWithTag("main_friend_requests").performClick()
                compose.onNodeWithTag("friend_requests_screen").assertIsDisplayed()
                compose.onNodeWithText("Lời mời kết bạn").assertIsDisplayed()
                compose.onNodeWithTag("main_bottom_nav").assertDoesNotExist()
                assertConnectionsSnapshot("connectionsA")
                if(tab=="CHATS" && suffix=="light") shot("ui09_friend_requests_screen")
                else if(tab=="CHATS") shot("ui09_friend_requests_dark")
                backHeader();compose.onNodeWithTag("main_tab_$tab").assertIsSelected()
                if(tab=="CHATS" && suffix=="light") {
                    compose.onNodeWithTag("main_plus").performClick();compose.onNodeWithTag("main_friend_requests").performClick()
                    compose.onAllNodesWithTag("friend_requests_screen").assertCountEquals(1)
                    Espresso.pressBack();compose.onNodeWithTag("main_tab_CHATS").assertIsSelected()
                    compose.onNodeWithTag("friend_requests_screen").assertDoesNotExist()
                }
                if(tab=="CONTACTS") {
                    assertFriendsOnly()
                    shot(if(suffix=="light") "ui09_contacts_friends_only" else "ui09_contacts_dark")
                }
            }
        }
        settings.setThemePreference(AppThemePreference.LIGHT)
        compose.waitUntil(5000) { settingsThemeIsDark(false) }
        mainTab("CHATS")
        result.put("requestsBackChatContactsBothThemes", "PASS").put("friendsOnly", "PASS")
        result.put("blueChatContactsSearchPlusScrollLightDark", "PASS").put("profileTopbarAndChatContactsIdleLightDark", "PASS")
    }
    private fun verifyFlatIdle(tab:String, bar:androidx.compose.ui.geometry.Rect, dark:Boolean) {
        compose.onNodeWithTag("main_search_entry").assert(SemanticsMatcher.keyNotDefined(androidx.compose.ui.semantics.SemanticsProperties.EditableText))
        compose.onAllNodesWithTag("main_plus").assertCountEquals(1)
        compose.onAllNodesWithContentDescription("Tạo nhóm").assertCountEquals(0)
        val entry=compose.onNodeWithTag("main_search_entry").fetchSemanticsNode().boundsInRoot
        val plus=compose.onNodeWithTag("main_plus").fetchSemanticsNode().boundsInRoot
        assertTrue(entry.right<=plus.left)
        val expected=(if(dark) vn.edu.hcmute.androidchat.ui.theme.DarkColorScheme.primaryContainer else vn.edu.hcmute.androidchat.ui.theme.LightSearchBarBlue).toArgb()
        compose.waitForIdle()
        val bitmap=requireNotNull(inst.uiAutomation.takeScreenshot())
        try {
            assertEquals("Idle search blank area must share the blue bar, never a white pill",expected,
                bitmap.getPixel((entry.right-20).toInt(),entry.center.y.toInt()))
            val ink = (if(dark) vn.edu.hcmute.androidchat.ui.theme.DarkColorScheme.onPrimaryContainer else androidx.compose.ui.graphics.Color.White).toArgb()
            for(bounds in listOf(entry,plus)) {
                var foregroundPixels = 0
                for(y in bounds.top.toInt().coerceAtLeast(0) until bounds.bottom.toInt().coerceAtMost(bitmap.height))
                    for(x in bounds.left.toInt().coerceAtLeast(0) until bounds.right.toInt().coerceAtMost(bitmap.width))
                        if(bitmap.getPixel(x,y)==ink) foregroundPixels++
                assertTrue("Actual foreground must match the resolved topbar ink",foregroundPixels>30)
            }
        } finally { bitmap.recycle() }
        val first=when(tab) { "CHATS" -> "chat_filters"; "CONTACTS" -> firstFriendTag(); "CALLS" -> "calls_content_title"; else -> "actual_profile" }
        // Only check the first content position when the route is at its top; scroll may intentionally move it.
        val nodes=compose.onAllNodesWithTag(first).fetchSemanticsNodes()
        if(nodes.isNotEmpty() && nodes.first().boundsInRoot.top>=bar.bottom) {
            val gap=nodes.first().boundsInRoot.top-bar.bottom
            assertTrue("No old app-bar spacer, gap=$gap",gap<=40*context.resources.displayMetrics.density)
        }
    }
    private fun firstFriendTag():String = vn.edu.hcmute.androidchat.feature.contacts.model.orderedFriends(contacts().uiState.value.friends).firstOrNull()?.let { "friend_${it.id}" } ?: "contacts_empty"
    private fun assertFriendsOnly() {
        compose.onNodeWithTag("contacts_sections").assertDoesNotExist()
        for(label in listOf("Bạn bè","Lời mời","Tìm bạn","Riêng tư")) compose.onNodeWithText(label).assertDoesNotExist()
        compose.onNodeWithTag("contacts_friends_only").assertIsDisplayed()
        compose.onNodeWithTag(firstFriendTag()).assertExists()
    }
    private fun assertConnectionsSnapshot(key:String) {
        compose.waitUntil(15000) { contacts().uiState.value.hasLoadedConnections && !contacts().uiState.value.isLoadingConnections }
        val state=contacts().uiState.value
        assertNull(state.connectionsLoadErrorMessage)
        val expected=input.getJSONObject(key)
        fun ids(name:String)=expected.getJSONArray(name).let { array -> (0 until array.length()).map { array.getString(it) }.sorted() }
        assertEquals(ids("incomingIds"),state.incomingRequests.map { it.id }.sorted())
        assertEquals(ids("outgoingIds"),state.outgoingRequests.map { it.id }.sorted())
        assertTrue(state.incomingRequests.none { it.id in ids("resolvedIncomingIds") })
        assertTrue(state.outgoingRequests.none { it.id in ids("resolvedOutgoingIds") })
        assertEquals(expected.getBoolean("phoneVerified"),state.phoneDiscovery!!.phoneVerified)
        assertEquals(expected.getBoolean("discoverable"),state.phoneDiscovery!!.discoverable)
        assertEquals(expected.getJSONArray("blockedIds").let { array -> (0 until array.length()).map { array.getLong(it) }.sorted() },state.blockedUsers.map { it.id }.sorted())
    }
    private fun verifyPrivacy(suffix:String) {
        compose.onNodeWithTag("settings_entry_privacy").performScrollTo().assertHasClickAction()
        compose.onNodeWithTag("settings_screen").assertIsDisplayed()
        shot(if(suffix=="light") "ui131_settings_privacy_entry" else "ui131_settings_dark")
        compose.onNodeWithTag("settings_entry_privacy").performClick()
        compose.onNodeWithTag("privacy_screen").assertIsDisplayed()
        compose.onNodeWithText("Quyền riêng tư số điện thoại").assertIsDisplayed()
        compose.onNodeWithTag("main_bottom_nav").assertDoesNotExist()
        assertConnectionsSnapshot("connectionsA")
        shot(if(suffix=="light") "ui131_privacy_screen" else "ui131_privacy_dark")
        compose.onNodeWithTag("contacts_content").performScrollToNode(hasText("Người dùng đã chặn"))
        compose.onNodeWithText("Người dùng đã chặn").assertIsDisplayed()
        backHeader();compose.onNodeWithTag("settings_screen").assertExists()
        compose.onNodeWithTag("main_bottom_nav").assertDoesNotExist()
        compose.onNodeWithTag("settings_entry_privacy").performScrollTo().performClick()
        compose.onNodeWithTag("privacy_screen").assertIsDisplayed()
        Espresso.pressBack();compose.onNodeWithTag("settings_screen").assertExists()
        backHeader();compose.onNodeWithTag("main_tab_PROFILE").assertIsSelected()
        result.put("settingsPrivacyBack", "PASS")
    }
    private fun settingsThemeIsDark(dark:Boolean):Boolean {
        var matches=false
        scenario.onActivity { matches=(it.window.decorView.background as? android.graphics.drawable.ColorDrawable)?.color==
            (if(dark) vn.edu.hcmute.androidchat.ui.theme.DarkColorScheme else vn.edu.hcmute.androidchat.ui.theme.LightColorScheme).background.toArgb() }
        return matches
    }
    private fun recentReady() {
        compose.waitUntil(15000) {
            val state=contacts().uiState.value
            !state.isLoadingRecent && !state.recentLoadError &&
                (if(state.recentContacts.isEmpty()) compose.onAllNodesWithText("Chưa có liên hệ được tìm gần đây").fetchSemanticsNodes().isNotEmpty()
                else state.recentContacts.all { compose.onAllNodesWithTag("recent_contact_${it.id}").fetchSemanticsNodes().isNotEmpty() })
        }
        compose.onNodeWithText("Liên hệ đã tìm").assertIsDisplayed()
    }
    private fun dismissDetails() {
        compose.waitUntil(5000) { compose.onAllNodesWithTag("search_user_details").fetchSemanticsNodes().isNotEmpty() && !imeVisible() }
        Espresso.pressBack()
        compose.waitUntil(5000) { compose.onAllNodesWithTag("search_user_details").fetchSemanticsNodes().isEmpty() }
    }
    private fun shot(name:String) {
        compose.waitForIdle();Thread.sleep(250)
        val bitmap=requireNotNull(inst.uiAutomation.takeScreenshot())
        File(context.cacheDir,"$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG,100,it) }
        bitmap.recycle()
    }
    @Test(timeout=360000) fun bothEntriesRealResultsRecentsBackFiltersAndAccountBoundary()=runBlocking<Unit> {
        val privateFile=File(context.cacheDir,"ui06-private-input.json")
        input=JSONObject(privateFile.readText())
        val originalStore=KeystoreAuthSessionStore(context);val original=originalStore.read()
        val settings=AuthAppSettingsStore(context);val theme=settings.themePreference.first();val language=settings.languagePreference.first()
        val prefs=context.getSharedPreferences("recent_search_contacts",android.content.Context.MODE_PRIVATE)
        val beforeA=prefs.getString("user_17",null);val beforeB=prefs.getString("user_18",null)
        val feature=AuthFeature(context,"http://127.0.0.1:18080")
        var started=false;var installed=false
        try {
            check(prefs.edit().remove("user_17").remove("user_18").commit())
            settings.setLanguagePreference(AppLanguage.VIETNAMESE);settings.setThemePreference(AppThemePreference.LIGHT)
            val a=input.getJSONObject("demoA");val b=input.getJSONObject("demoB")
            feature.repository.login(a.getString("email"),a.getString("password"));installed=true
            scenario=ActivityScenario.launch(MainActivity::class.java);started=true
            scenario.onActivity { auth=ViewModelProvider(it)[AuthViewModel::class.java];sessions=ViewModelProvider(it)[SessionViewModels::class.java] }
            awaitUser(17)
            verifyBlueMainTabs(settings)
            mainTab("CHATS");shot("chat_tab")
            mainTab("CONTACTS");shot("contacts_tab")
            mainTab("PROFILE");shot("profile_tab")
            compose.onNodeWithTag("main_tab_CALLS").assertDoesNotExist()
            compose.onAllNodes(hasTestTag("main_tab_CHATS") or hasTestTag("main_tab_CONTACTS") or hasTestTag("main_tab_PROFILE")).assertCountEquals(3)
            mainTab("CHATS")
            result.put("threeMainTabs", "PASS")
            compose.onNodeWithText("Nhóm").performClick().assertIsSelected()
            openChats();recentReady()
            compose.onNodeWithText("Liên hệ đã tìm").assertIsDisplayed()
            assertTrue(contacts().uiState.value.recentContacts.isEmpty())
            compose.onNodeWithText("Chưa có liên hệ được tìm gần đây").assertIsDisplayed()
            shot("unified_search_from_chats");shot("unified_search_keyboard")
            query("demo02")
            assertTrue(contacts().uiState.value.users.any { it.id==18L && it.username=="demo02" })
            query("demo03")
            assertTrue(contacts().uiState.value.users.any { it.id==19L })
            assertTrue(PreferencesRecentContactHistory(context).read(17).isEmpty())
            shot("unified_search_results")
            // An existing accepted friendship and existing direct are prerequisites; never create a new pair.
            assertTrue(contacts().uiState.value.friends.any { it.id==19L })
            compose.waitUntil(15000) { chats().uiState.value.conversations.any { it.peerUserId==19L } }
            val direct=chats().uiState.value.conversations.first { it.peerUserId==19L }.id
            compose.onNodeWithTag("user_result_19").performScrollTo().performClick()
            compose.waitUntil(15000) { compose.onAllNodesWithContentDescription("Quay lại").fetchSemanticsNodes().isNotEmpty() && compose.onAllNodesWithTag("unified_search_screen").fetchSemanticsNodes().isEmpty() }
            assertEquals(direct,room().uiState.value.conversationId);assertEquals(19L,room().uiState.value.peerUserId)
            compose.onNodeWithTag("main_bottom_nav").assertDoesNotExist()
            backHeader();assertSearchKeyboard()
            compose.onNodeWithContentDescription("Xóa nội dung tìm kiếm").performClick();recentReady()
            assertEquals(listOf(19L),contacts().uiState.value.recentContacts.map { it.id })
            compose.onNodeWithTag("recent_contact_19").performScrollTo().performClick()
            compose.waitUntil(15000) { compose.onAllNodesWithTag("unified_search_screen").fetchSemanticsNodes().isEmpty() }
            assertEquals(direct,room().uiState.value.conversationId)
            backHeader();assertSearchKeyboard();recentReady()
            assertEquals(1,PreferencesRecentContactHistory(context).read(17).size)
            query("demo04")
            compose.onNodeWithTag("user_result_20").performScrollTo().performClick()
            compose.waitUntil(10000) { compose.onAllNodesWithTag("search_user_details").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithTag("search_user_details").assertIsDisplayed()
            dismissDetails()
            compose.onNodeWithContentDescription("Xóa nội dung tìm kiếm").performClick();recentReady()
            assertEquals(listOf(20L,19L),contacts().uiState.value.recentContacts.map { it.id })
            assertEquals(1,compose.onAllNodesWithTag("recent_contact_20").fetchSemanticsNodes().size)
            shot("unified_search_recent")
            compose.onNodeWithTag("recent_contact_20").performClick()
            compose.waitUntil(10000) { compose.onAllNodesWithTag("search_user_details").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithTag("search_user_details").assertIsDisplayed();dismissDetails()
            assertEquals(listOf(20L,19L),PreferencesRecentContactHistory(context).read(17).map { it.id })
            val stored=prefs.getString("user_17","").orEmpty()
            assertFalse(stored.contains("displayName"));assertFalse(stored.contains("email"));assertFalse(stored.contains("password"));assertFalse(stored.contains("phone"))
            query("Demo User 03");assertTrue(contacts().uiState.value.users.any { it.id==19L })
            compose.onNodeWithTag("conversation_result_$direct").performScrollTo().performClick()
            compose.waitUntil(15000) { compose.onAllNodesWithTag("unified_search_screen").fetchSemanticsNodes().isEmpty() }
            assertEquals(direct,room().uiState.value.conversationId)
            backHeader();assertSearchKeyboard()
            result.put("existingConversationResult","PASS")
            if(input.has("visiblePhone")) {
                query(input.getString("visiblePhone"));assertTrue(contacts().uiState.value.users.any { it.id==input.getLong("phoneUserId") })
                assertTrue(contacts().uiState.value.users.all { it.normalizedPhone==null && it.email==null })
                result.put("livePhoneLookup","PASS")
            }
            if(input.has("hiddenPhone")) { query(input.getString("hiddenPhone"));assertTrue(contacts().uiState.value.users.isEmpty());result.put("liveHiddenPhone","PASS") }
            query("zz_no_ui06_match_84917");assertTrue(contacts().uiState.value.users.isEmpty())
            compose.onNodeWithText("Không tìm thấy cuộc trò chuyện hoặc người dùng").assertIsDisplayed()
            // Rapid queries must end with only the latest result.
            field().performTextReplacement("demo04");field().performTextReplacement("demo03");waitSearch()
            assertTrue(contacts().uiState.value.users.all { it.username.contains("demo03") })
            Espresso.closeSoftKeyboard();compose.onNodeWithTag("unified_search_screen").assertIsDisplayed()
            backHeader()
            compose.onNodeWithText("Nhóm").assertIsSelected();compose.onNodeWithTag("chat_account_header").assertDoesNotExist()
            compose.onNodeWithTag("main_tab_CONTACTS").performClick()
            compose.onNodeWithText("Tìm bạn").assertDoesNotExist()
            compose.onNodeWithTag("main_search_entry").assertIsDisplayed().assertHasClickAction()
            compose.onAllNodes(hasSetTextAction()).assertCountEquals(0)
            assertFriendsOnly()
            assertTrue(contacts().uiState.value.friends.isNotEmpty())
            shot("ui061_contacts_light")
            compose.onNodeWithTag("main_search_entry").performClick();assertSearchKeyboard();recentReady()
            shot("unified_search_from_contacts")
            backHeader();compose.onNodeWithTag("main_tab_CONTACTS").assertIsSelected();assertFriendsOnly()
            compose.onNodeWithTag("main_search_entry").performClick();assertSearchKeyboard()
            Espresso.pressBack();compose.waitUntil(5000) { !imeVisible() }
            compose.onNodeWithTag("unified_search_screen").assertIsDisplayed()
            Espresso.pressBack();compose.onNodeWithTag("main_tab_CONTACTS").assertIsSelected();assertFriendsOnly()
            compose.onNodeWithTag("main_tab_CHATS").performClick()
            result.put("bothEntriesImeBackFilter","PASS").put("resultsAndExplicitRecentOrdering","PASS").put("existingDirectId",direct)
            compose.onNodeWithTag("main_tab_PROFILE").performClick();compose.onNodeWithTag("profile_settings").performClick();compose.onNodeWithText("Đăng xuất").performScrollTo().performClick();compose.onAllNodesWithText("Đăng xuất").onLast().performClick()
            compose.waitUntil(15000) { auth.uiState.value.authenticatedUser==null && !auth.uiState.value.isLoading }
            compose.onNodeWithTag("main_bottom_nav").assertDoesNotExist()
            scenario.onActivity { auth.onEmailChanged(b.getString("email"));auth.onPasswordChanged(b.getString("password"));auth.submit() }
            awaitUser(18)
            compose.onNodeWithTag("main_plus").performClick();compose.onNodeWithTag("main_friend_requests").performClick()
            assertConnectionsSnapshot("connectionsB")
            backHeader();compose.onNodeWithTag("main_tab_CHATS").assertIsSelected()
            mainTab("PROFILE");compose.onNodeWithTag("profile_settings").performClick();compose.onNodeWithTag("settings_entry_privacy").performScrollTo().performClick()
            assertConnectionsSnapshot("connectionsB")
            compose.onNodeWithTag("privacy_screen").assertIsDisplayed()
            backHeader();compose.onNodeWithTag("settings_screen").assertExists();backHeader();compose.onNodeWithTag("main_tab_PROFILE").assertIsSelected()
            mainTab("CHATS")
            result.put("requestsPrivacyAuthenticatedB", "PASS")
            openChats();recentReady()
            assertEquals("",contacts().uiState.value.query);assertTrue(contacts().uiState.value.recentContacts.isEmpty())
            settings.setThemePreference(AppThemePreference.DARK)
            compose.waitUntil(5000) { settingsThemeIsDark() }
            shot("unified_search_dark")
            backHeader()
            mainTab("CHATS")
            compose.onNodeWithTag("main_tab_CONTACTS").performClick()
            compose.onNodeWithText("Tìm bạn").assertDoesNotExist()
            compose.onNodeWithTag("main_search_entry").assertIsDisplayed()
            shot("ui061_contacts_dark")
            compose.onNodeWithTag("main_search_entry").performClick();assertSearchKeyboard();recentReady()
            result.put("liveAccountHistoryIsolation","PASS")
            backHeader()
            compose.onNodeWithTag("main_tab_CHATS").performClick()
            compose.onNodeWithTag("main_tab_PROFILE").performClick();compose.onNodeWithTag("profile_settings").performClick();compose.onNodeWithText("Đăng xuất").performScrollTo().performClick();compose.onAllNodesWithText("Đăng xuất").onLast().performClick()
            compose.waitUntil(15000) { auth.uiState.value.authenticatedUser==null && !auth.uiState.value.isLoading }
            compose.onNodeWithTag("main_bottom_nav").assertDoesNotExist()
            scenario.onActivity { auth.onEmailChanged(a.getString("email"));auth.onPasswordChanged(a.getString("password"));auth.submit() }
            awaitUser(17);openChats();recentReady()
            assertEquals(listOf(20L,19L),contacts().uiState.value.recentContacts.map { it.id })
            result.put("ownHistoryAfterRelogin","PASS")
        } finally {
            if(started)scenario.close()
            if(installed)runCatching { feature.repository.logout() }
            if(original==null)originalStore.clear()else originalStore.write(original)
            val edit=prefs.edit();if(beforeA==null)edit.remove("user_17")else edit.putString("user_17",beforeA)
            if(beforeB==null)edit.remove("user_18")else edit.putString("user_18",beforeB);check(edit.commit())
            settings.setLanguagePreference(language);settings.setThemePreference(theme)
            result.put("originalSessionActive",runCatching { feature.repository.restoreSession()?.sessionId==original?.session?.id }.getOrDefault(false))
            result.put("themeAndLanguageRestored",settings.themePreference.first()==theme && settings.languagePreference.first()==language)
            result.put("originalRecentKeysRestored",prefs.getString("user_17",null)==beforeA && prefs.getString("user_18",null)==beforeB)
            privateFile.delete()
            File(context.cacheDir,"ui06-live-results.json").writeText(result.toString(2))
        }
    }
    private fun settingsThemeIsDark():Boolean {
        var dark=false
        scenario.onActivity { dark=(it.window.decorView.background as? android.graphics.drawable.ColorDrawable)?.color==vn.edu.hcmute.androidchat.ui.theme.DarkColorScheme.background.toArgb() }
        return dark
    }
}
