package vn.edu.hcmute.androidchat
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.*
import org.junit.Assert.*
import vn.edu.hcmute.androidchat.feature.chat.ui.DirectChatTopBar
import vn.edu.hcmute.androidchat.feature.settings.*
import vn.edu.hcmute.androidchat.feature.settings.ui.*
import vn.edu.hcmute.androidchat.feature.settings.model.AppLanguage
import vn.edu.hcmute.androidchat.feature.auth.model.User
import vn.edu.hcmute.androidchat.ui.theme.AndroidChatTheme
class Ui15ProfileRenderTest {
 @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
 @Test fun titleAndFourIconsHaveIndependentCallbacksEvenWithLongTitle() {
  val calls=IntArray(4)
  compose.setContent {AndroidChatTheme { DirectChatTopBar("QA long display name ".repeat(10),{calls[0]++},{calls[1]++},{calls[2]++},{calls[3]++}) }}
  compose.onNodeWithTag("direct_chat_info_entry").performTouchInput {click(androidx.compose.ui.geometry.Offset(width-2f,height/2f))}
  assertEquals(1,calls[3])
  listOf("chat_back","chat_voice","chat_video").forEachIndexed { index,tag ->
   compose.onNodeWithTag(tag).performClick();assertEquals(1,calls[index]);assertEquals(1,calls[3])
  }
 }
 @Test fun readOnlyProfileHidesAbsentPrivateFieldsAndOwnerActions() {
  val profile=OtherProfile(User(150,null,"qa_peer","QA peer",bio="QA synthetic bio"),mapOf("livingPlace" to PersonalField("QA public")))
  compose.setContent {AndroidChatTheme(appLanguage=AppLanguage.VIETNAMESE) {OtherUserProfileScreen(OtherProfileState(peerId=150,profile=profile),"",{},{})}}
  compose.onNodeWithText("QA peer").assertIsDisplayed();compose.onNodeWithText("QA public").assertIsDisplayed()
  compose.onNodeWithText("Chưa cập nhật").assertDoesNotExist()
  compose.onNodeWithTag("profile_settings").assertDoesNotExist();compose.onNodeWithTag("personal_info_save").assertDoesNotExist()
  compose.onNodeWithTag("profile_work").assertDoesNotExist()
 }
 @Test fun groupTopbarDoesNotExposePeerProfileEntry() {
  compose.setContent {AndroidChatTheme {vn.edu.hcmute.androidchat.feature.chat.ui.ChatRoomScreen(
   vn.edu.hcmute.androidchat.feature.chat.model.ChatRoomUiState(isGroup=true),{},{},{},onPeerProfileClick={error("group profile must not open")})}}
  compose.onNodeWithTag("direct_chat_info_entry").assertDoesNotExist()
 }
}
