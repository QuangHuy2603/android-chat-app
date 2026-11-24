package vn.edu.hcmute.androidchat

import androidx.activity.ComponentActivity
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import vn.edu.hcmute.androidchat.core.session.*
import vn.edu.hcmute.androidchat.feature.contacts.ui.*
import vn.edu.hcmute.androidchat.feature.contacts.viewmodel.ContactsViewModel
import vn.edu.hcmute.androidchat.feature.settings.model.AppLanguage
import vn.edu.hcmute.androidchat.ui.theme.AndroidChatTheme

/** Synthetic callbacks only: never requests permissions or starts media. */
class Ui11FriendGesturesTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    @Test fun threeTabsGesturesAndSeparateVoiceVideoCallbacksInBothThemes() {
        val repo=Ui04FixtureContacts();val vm=ContactsViewModel(repo,dispatcher=Dispatchers.Main.immediate)
        var dark by mutableStateOf(false);var opens=0;val voice=mutableListOf<Long>();val video=mutableListOf<Long>()
        compose.setContent {
            AndroidChatTheme(darkTheme=dark,appLanguage=AppLanguage.VIETNAMESE) {
                MainTabScaffold(MainTab.CONTACTS,{}, {}, {}, {}) {
                    ContactsSearchScreen(vm,{},showBack=false,onFriendClick={opens++},onVoiceCall={voice+=it.id},onVideoCall={video+=it.id})
                }
            }
        }
        for(mode in listOf(false,true)) {
            compose.runOnIdle { dark=mode }
            compose.onNodeWithText("Quản lý").assertDoesNotExist();compose.onNodeWithTag("main_tab_CALLS").assertDoesNotExist()
            val tabs=listOf("CHATS","CONTACTS","PROFILE").map { compose.onNodeWithTag("main_tab_$it").fetchSemanticsNode().boundsInRoot }
            assertEquals(tabs[0].width,tabs[1].width,1f);assertEquals(tabs[1].width,tabs[2].width,1f)
            val oldOpens=opens
            compose.onNodeWithTag("friend_voice_1").performClick();compose.onNodeWithTag("friend_video_1").performClick()
            assertEquals(1L,voice.last());assertEquals(1L,video.last());assertEquals(oldOpens,opens)
            compose.onNodeWithTag("friend_info_1").performTouchInput { longClick() }
            compose.onNodeWithTag("friend_menu_1").assertIsDisplayed()
            compose.onNodeWithText("Hủy kết bạn").performClick();compose.onNodeWithText("Hủy").performClick()
            assertEquals(0,repo.removals);assertEquals(oldOpens,opens)
            compose.onNodeWithTag("friend_1").performTouchInput { swipeLeft() }
            compose.onNodeWithTag("friend_unfriend_1").assertIsDisplayed();compose.onNodeWithTag("friend_block_1").assertIsDisplayed()
            assertEquals(0,repo.blocks);assertEquals(0,repo.removals)
            compose.onNodeWithTag("friend_2").performTouchInput { swipeLeft() }
            compose.onNodeWithTag("friend_block_1").assertDoesNotExist();compose.onNodeWithTag("friend_block_2").assertIsDisplayed()
            compose.onNodeWithTag("friend_2").performTouchInput { swipeRight() }
            compose.onNodeWithTag("friend_block_2").assertDoesNotExist()
            compose.onNodeWithTag("friend_1").performTouchInput { swipeUp() }
            compose.onNodeWithTag("friend_block_1").assertDoesNotExist()
            compose.onNodeWithTag("friend_info_1").performClick();assertEquals(oldOpens+1,opens)
        }
    }
}
