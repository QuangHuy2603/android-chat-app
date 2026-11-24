package vn.edu.hcmute.androidchat

import androidx.activity.ComponentActivity
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import vn.edu.hcmute.androidchat.feature.auth.model.User
import vn.edu.hcmute.androidchat.feature.chat.model.ChatListUiState
import vn.edu.hcmute.androidchat.feature.search.ui.UnifiedSearchScreen
import vn.edu.hcmute.androidchat.feature.contacts.data.ContactsRepository
import vn.edu.hcmute.androidchat.feature.contacts.model.*
import vn.edu.hcmute.androidchat.feature.contacts.ui.ContactsSection
import vn.edu.hcmute.androidchat.feature.contacts.ui.ContactsSearchScreen
import vn.edu.hcmute.androidchat.feature.contacts.viewmodel.*
import vn.edu.hcmute.androidchat.feature.settings.model.AppLanguage
import vn.edu.hcmute.androidchat.ui.theme.AndroidChatTheme
import java.io.File
import vn.edu.hcmute.androidchat.core.session.MainTab
import vn.edu.hcmute.androidchat.core.session.MainTabScaffold

class Ui04ContactsDeviceTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun friendsAreDefaultSortedAndManagementDoesNotOpenChatInBothThemes() {
        val repo = Ui04FixtureContacts()
        val vm = ContactsViewModel(repo, Dispatchers.Main.immediate)
        var dark by mutableStateOf(false)
        var opens = 0
        var searchOpens = 0
        var panel by mutableStateOf(ContactsSection.FRIENDS)
        compose.setContent {
            AndroidChatTheme(darkTheme = dark, appLanguage = AppLanguage.VIETNAMESE) {
                val density = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(density.density, 1.3f)) {
                    MainTabScaffold(if(panel==ContactsSection.FRIENDS) MainTab.CONTACTS else null, {}, { searchOpens++ }, {}, { panel=ContactsSection.REQUESTS }) {
                        key(panel) { ContactsSearchScreen(vm, { panel=ContactsSection.FRIENDS }, onFriendClick = { opens++ }, initialSection=panel, showBack = panel!=ContactsSection.FRIENDS) }
                    }
                }
            }
        }
        compose.onNodeWithText("An").assertIsDisplayed()
        compose.onNodeWithText("Tìm bạn").assertDoesNotExist()
        compose.onNodeWithTag("main_search_entry").assertIsDisplayed().assertHasClickAction()
            .assert(SemanticsMatcher.expectValue(androidx.compose.ui.semantics.SemanticsProperties.Role, androidx.compose.ui.semantics.Role.Button))
        compose.onAllNodes(hasSetTextAction()).assertCountEquals(0)
        compose.onNodeWithText("Zoe").assertIsDisplayed()
        val anY = compose.onNodeWithText("An").fetchSemanticsNode().boundsInRoot.top
        val zoeY = compose.onNodeWithText("Zoe").fetchSemanticsNode().boundsInRoot.top
        assertTrue(anY < zoeY)
        screenshot("contacts_friends_az"); screenshot("contacts_light")
        compose.onNodeWithText("An").performClick()
        assertEquals(1, opens)
        compose.onAllNodes(hasTestTag("friend_info_1"))[0].performTouchInput { longClick() }
        compose.onNodeWithText("Hủy kết bạn").assertIsDisplayed()
        compose.onNodeWithText("Chặn").assertIsDisplayed()
        screenshot("contacts_friend_actions")
        compose.onNodeWithText("Hủy kết bạn").performClick()
        compose.onNodeWithText("Hủy").performClick()
        assertEquals(0, repo.removals); assertEquals(1, opens)
        compose.onAllNodes(hasTestTag("friend_info_1"))[0].performTouchInput { longClick() }
        compose.onNodeWithText("Hủy kết bạn").performClick()
        compose.onNodeWithText("Xác nhận").performClick()
        assertEquals(1, repo.removals); assertEquals(0, repo.blocks); assertEquals(1, opens)
        compose.onNodeWithText("An").assertDoesNotExist()
        compose.runOnIdle { dark = true }
        screenshot("contacts_dark")
        compose.onNodeWithTag("contacts_sections").assertDoesNotExist()
        compose.onNodeWithTag("main_plus").performClick()
        compose.onNodeWithTag("main_friend_requests").performClick()
        compose.onNodeWithText("Không có lời mời đang chờ.").assertExists()
        compose.runOnIdle { panel=ContactsSection.PRIVACY }
        compose.onNodeWithText("Quyền riêng tư số điện thoại").assertIsDisplayed()
        compose.onNodeWithText("Quay lại").performClick()
        compose.onNodeWithTag("main_search_entry").performClick()
        assertEquals(1,searchOpens)
        compose.onNodeWithText("Tên hoặc tên định danh").assertDoesNotExist()
    }

    @Test fun globalPeopleSearchShowsGroupedResultsAndSupportsSelection() {
        var picked:Long?=null
        val person=User(4,null,"qa_friend","QA Friend")
        val repo=Ui04FixtureContacts().apply { friends=friends+person; searchedUsers=listOf(person) }
        val vm=ContactsViewModel(repo,Dispatchers.Main.immediate)
        compose.setContent {
            AndroidChatTheme(darkTheme=true,appLanguage=AppLanguage.VIETNAMESE) {
                UnifiedSearchScreen(vm, emptyList(),vm::onQueryChanged,{}, {}, {picked=it.id}, "")
            }
        }
        compose.onNodeWithTag("unified_search_field").performTextReplacement("qa")
        compose.waitUntil(5000) { vm.uiState.value.hasSearched }
        compose.onNodeWithText("Cuộc trò chuyện").assertDoesNotExist()
        compose.onNodeWithText("Người dùng").assertIsDisplayed()
        compose.onNodeWithText("QA Friend").assertIsDisplayed()
        val calls=repo.searchCalls
        compose.onNodeWithText("Tải thêm").performScrollTo().performClick()
        compose.waitUntil(5000) { repo.searchCalls>calls }
        screenshot("chat_global_search")
        compose.onNodeWithTag("user_result_4").performClick()
        compose.waitUntil(5000) { picked==4L }
    }

    private fun screenshot(name: String) {
        compose.waitForIdle(); Thread.sleep(350)
        val inst = InstrumentationRegistry.getInstrumentation()
        val bitmap = requireNotNull(inst.uiAutomation.takeScreenshot())
        File(inst.targetContext.cacheDir, "$name.png").outputStream().use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it) }
        bitmap.recycle()
    }
}

internal class Ui04FixtureContacts : ContactsRepository {
    var removals = 0; var blocks = 0
    var friends = listOf(User(3,null,"zoe","Zoe"),User(2,null,"binh","Bình"),User(1,null,"an","An"))
    var searchedUsers=emptyList<User>();var searchCalls=0
    override suspend fun searchUsers(query:String,cursor:String?,limit:Int):UserSearchPage {
        searchCalls++; return UserSearchPage(searchedUsers,"next",true)
    }
    override suspend fun findUserByPhone(phone:String):User=error("No personal phone access")
    override suspend fun getPhoneDiscoverySettings()=PhoneDiscoverySettings(false,false)
    override suspend fun setPhoneDiscoverable(discoverable:Boolean):PhoneDiscoverySettings=error("No change")
    override suspend fun requestPhoneVerification(phone:String):String?=error("No SMS")
    override suspend fun verifyPhone(phone:String,code:String):PhoneDiscoverySettings=error("No change")
    override suspend fun sendFriendRequest(targetUserId:Long):FriendRequest=error("No change")
    override suspend fun loadFriendRequests(direction:FriendRequestDirection)=emptyList<FriendRequest>()
    override suspend fun acceptRequest(requestId:String):FriendRequest=error("No change")
    override suspend fun rejectRequest(requestId:String):FriendRequest=error("No change")
    override suspend fun cancelRequest(requestId:String):Unit=error("No change")
    override suspend fun unfriendUser(userId:Long) { removals++; friends = friends.filterNot { it.id == userId } }
    override suspend fun loadFriends()=friends
    override suspend fun loadBlockedUsers()=emptyList<User>()
    override suspend fun blockUser(userId:Long) { blocks++ }
    override suspend fun unblockUser(userId:Long):Unit=error("No change")
}
