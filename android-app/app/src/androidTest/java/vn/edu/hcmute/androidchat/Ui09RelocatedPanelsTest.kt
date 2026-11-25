package vn.edu.hcmute.androidchat

import androidx.activity.ComponentActivity
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import vn.edu.hcmute.androidchat.feature.auth.model.User
import vn.edu.hcmute.androidchat.feature.contacts.data.ContactsRepository
import vn.edu.hcmute.androidchat.feature.contacts.model.*
import vn.edu.hcmute.androidchat.feature.contacts.ui.*
import vn.edu.hcmute.androidchat.feature.contacts.viewmodel.ContactsViewModel
import vn.edu.hcmute.androidchat.feature.settings.model.AppLanguage
import vn.edu.hcmute.androidchat.ui.theme.AndroidChatTheme

/** All mutations below target a synthetic in-process repository, never demo accounts or HTTP. */
class Ui09RelocatedPanelsTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    private class Repo(val owner:Long, val label:String, val verified:Boolean) : ContactsRepository by Ui04FixtureContacts() {
        private val me=User(owner,null,"owner_$owner","Fixture Owner")
        private fun peer(id:Long,name:String)=User(id,null,"fixture_$id",name)
        private val incoming=mutableListOf(
            FriendRequest("accept",peer(owner+1,"$label Accept"),me,FriendRequestStatus.PENDING,"2026-11-17T00:00:00Z",null),
            FriendRequest("reject",peer(owner+2,"$label Reject"),me,FriendRequestStatus.PENDING,"2026-11-17T00:00:00Z",null))
        private val outgoing=mutableListOf(FriendRequest("out",me,peer(owner+3,"$label Outgoing"),FriendRequestStatus.PENDING,"2026-11-17T00:00:00Z",null))
        var blocked=if(verified) listOf(peer(owner+4,"$label Blocked")) else emptyList()
        var accepted:String?=null;var rejected:String?=null;var cancelled:String?=null;var unblocked:Long?=null
        override suspend fun loadFriends()=emptyList<User>()
        override suspend fun getPhoneDiscoverySettings()=PhoneDiscoverySettings(verified,verified)
        override suspend fun loadFriendRequests(direction:FriendRequestDirection)=if(direction==FriendRequestDirection.INCOMING) incoming.toList() else outgoing.toList()
        override suspend fun acceptRequest(requestId:String):FriendRequest { accepted=requestId;return incoming.first { it.id==requestId }.also { incoming.remove(it) }.copy(status=FriendRequestStatus.ACCEPTED) }
        override suspend fun rejectRequest(requestId:String):FriendRequest { rejected=requestId;return incoming.first { it.id==requestId }.also { incoming.remove(it) }.copy(status=FriendRequestStatus.REJECTED) }
        override suspend fun cancelRequest(requestId:String) { cancelled=requestId;outgoing.removeAll { it.id==requestId } }
        override suspend fun loadBlockedUsers()=blocked
        override suspend fun unblockUser(userId:Long) { unblocked=userId;blocked=blocked.filterNot { it.id==userId } }
    }

    @Test fun movedRequestsAndPrivacyKeepRealViewModelCallbacks() {
        val repo=Repo(910000,"Synthetic",true)
        val vm=ContactsViewModel(repo,Dispatchers.Main.immediate)
        var panel by mutableStateOf(ContactsSection.REQUESTS)
        compose.setContent { AndroidChatTheme(appLanguage=AppLanguage.VIETNAMESE) {
            key(panel) { ContactsSearchScreen(vm,{},initialSection=panel) }
        } }
        compose.onNodeWithText("Lời mời kết bạn").assertIsDisplayed()
        compose.onNodeWithTag("contacts_sections").assertDoesNotExist()
        compose.onAllNodesWithText("Chấp nhận").onFirst().performClick()
        assertEquals("accept",repo.accepted)
        compose.onNodeWithText("Từ chối").performClick();assertEquals("reject",repo.rejected)
        compose.onNodeWithText("Hủy lời mời").performScrollTo().performClick();assertEquals("out",repo.cancelled)
        assertTrue(vm.uiState.value.incomingRequests.isEmpty());assertTrue(vm.uiState.value.outgoingRequests.isEmpty())
        compose.runOnIdle { panel=ContactsSection.PRIVACY }
        compose.onNodeWithTag("privacy_discoverability").assertIsOn().assertIsEnabled()
        compose.onNodeWithTag("contacts_content").performScrollToNode(hasText("Bỏ chặn"))
        compose.onNodeWithText("Bỏ chặn").performClick();assertEquals(910004L,repo.unblocked)
        assertTrue(vm.uiState.value.blockedUsers.isEmpty())
    }

    @Test fun ownersDoNotShareRequestsPrivacyDraftOrEmptyFriendView() {
        val a=ContactsViewModel(Repo(920000,"Owner A",true),Dispatchers.Main.immediate,920000)
        val b=ContactsViewModel(Repo(930000,"Owner B",false),Dispatchers.Main.immediate,930000)
        a.onQueryChanged("owner_a_private_query")
        var owner by mutableIntStateOf(0);var panel by mutableStateOf(ContactsSection.REQUESTS)
        compose.setContent { AndroidChatTheme(darkTheme=true,appLanguage=AppLanguage.VIETNAMESE) {
            key(owner,panel) { ContactsSearchScreen(if(owner==0)a else b,{},initialSection=panel) }
        } }
        compose.onNodeWithText("Owner A Accept").assertIsDisplayed()
        compose.runOnIdle { owner=1 }
        compose.onNodeWithText("Owner B Accept").assertIsDisplayed();compose.onNodeWithText("Owner A Accept").assertDoesNotExist()
        assertEquals("",b.uiState.value.query)
        compose.runOnIdle { owner=0;panel=ContactsSection.PRIVACY }
        compose.onNodeWithTag("privacy_discoverability").assertIsOn().assertIsEnabled()
        compose.runOnIdle { owner=1 }
        compose.onNodeWithTag("privacy_discoverability").assertIsOff().assertIsNotEnabled()
        assertFalse(b.uiState.value.phoneDiscovery!!.phoneVerified);assertTrue(b.uiState.value.blockedUsers.isEmpty())
        compose.runOnIdle { panel=ContactsSection.FRIENDS }
        compose.onNodeWithTag("contacts_empty").assertIsDisplayed()
        for(label in listOf("Bạn bè","Lời mời","Tìm bạn","Riêng tư")) compose.onNodeWithText(label).assertDoesNotExist()
        compose.onNodeWithTag("contacts_sections").assertDoesNotExist()
    }
}
