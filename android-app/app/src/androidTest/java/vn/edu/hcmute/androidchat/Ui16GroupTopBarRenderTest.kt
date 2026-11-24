package vn.edu.hcmute.androidchat
import androidx.activity.ComponentActivity
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import org.junit.*
import org.junit.Assert.*
import vn.edu.hcmute.androidchat.feature.chat.ui.ChatRoomScreen
import vn.edu.hcmute.androidchat.feature.chat.model.ChatRoomUiState
import vn.edu.hcmute.androidchat.ui.theme.AndroidChatTheme
class Ui16GroupTopBarRenderTest {
 @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
 @Test fun groupTitleSpaceOpensInfoWithThreeIndependentIcons() {
  val calls=IntArray(6)
  var dark by mutableStateOf(false)
  compose.setContent {val density=LocalDensity.current.density
   CompositionLocalProvider(LocalDensity provides Density(density,1.3f)) {
    AndroidChatTheme(darkTheme=dark) {ChatRoomScreen(ChatRoomUiState(isGroup=true,conversationTitle="QA group long name ".repeat(12)),
      {calls[0]++},{},{},onVoiceCallClick={calls[1]++},onVideoCallClick={calls[2]++},onGroupMembersClick={calls[3]++},
      onPeerProfileClick={calls[4]++},onConversationInfoClick={calls[5]++})}
   }
  }
  for(mode in listOf(false,true)) {
   compose.runOnIdle {dark=mode}
   compose.onNodeWithTag("group_chat_topbar").assertIsDisplayed()
   compose.onNodeWithTag("group_chat_info_entry").performTouchInput {click(androidx.compose.ui.geometry.Offset(width-2f,height/2f))}
   compose.onNodeWithTag("group_chat_title",useUnmergedTree=true).performClick()
   compose.onNodeWithTag("chat_info").assertDoesNotExist()
   val infoCount=calls[3]
   listOf("chat_back","chat_voice","chat_video").forEachIndexed {i,tag ->compose.onNodeWithTag(tag).assertIsDisplayed().performClick();assertEquals(infoCount,calls[3])}
   assertEquals(0,calls[4]);assertEquals(0,calls[5])
   compose.onNodeWithTag("direct_chat_profile_entry").assertDoesNotExist()
   compose.onNodeWithContentDescription("Tìm kiếm tin nhắn").assertDoesNotExist()
   compose.onNodeWithContentDescription("Hình nền chat").assertDoesNotExist()
  }
  assertEquals(4,calls[3]);assertEquals(2,calls[0]);assertEquals(2,calls[1]);assertEquals(2,calls[2])
 }
}
