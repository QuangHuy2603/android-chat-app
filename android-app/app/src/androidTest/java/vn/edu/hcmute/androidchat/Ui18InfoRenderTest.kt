package vn.edu.hcmute.androidchat

import androidx.activity.ComponentActivity
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.*
import org.junit.Assert.*
import vn.edu.hcmute.androidchat.feature.chat.ui.ChatRoomTopBar
import vn.edu.hcmute.androidchat.feature.groups.ui.GroupInfoScreen
import vn.edu.hcmute.androidchat.feature.groups.viewmodel.GroupMembersUiState
import vn.edu.hcmute.androidchat.feature.groups.model.*
import vn.edu.hcmute.androidchat.feature.settings.model.AppLanguage
import vn.edu.hcmute.androidchat.ui.theme.AndroidChatTheme

class Ui18InfoRenderTest {
 @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
 @Test fun bothKindsHaveExactlyThreeIndependentIconsAndClickableNameSpace() {
  val calls=IntArray(4);var group by mutableStateOf(false);var dark by mutableStateOf(false)
  compose.setContent {val d=LocalDensity.current.density
   CompositionLocalProvider(LocalDensity provides Density(d,1.3f)) {AndroidChatTheme(darkTheme=dark) {
    ChatRoomTopBar("QA long conversation name ".repeat(15),group,{calls[0]++},{calls[1]++},{calls[2]++},{calls[3]++})
   }}
  }
  for(isGroup in listOf(false,true))for(isDark in listOf(false,true)) {
   compose.runOnIdle {group=isGroup;dark=isDark}
   val tag=if(isGroup)"group_chat_info_entry" else "direct_chat_info_entry"
   compose.onAllNodes(hasClickAction()).assertCountEquals(4)
   compose.onNodeWithTag("chat_info").assertDoesNotExist();compose.onNodeWithTag("direct_chat_profile_entry").assertDoesNotExist()
   val before=calls[3]
   compose.onNodeWithTag(tag).performTouchInput {click(androidx.compose.ui.geometry.Offset(width-2f,height/2f))}
   assertEquals(before+1,calls[3])
   listOf("chat_back","chat_voice","chat_video").forEachIndexed {i,node ->
    compose.onNodeWithTag(node).assertIsDisplayed().performClick();assertEquals(before+1,calls[3]);assertTrue(calls[i]>0)
   }
  }
 }
 @Test fun groupOverviewHasRealMemberCountAndNoFakePreviewCallbacksAtLargeFont() {
  val members=listOf(GroupMemberUiModel(1,"QA owner",GroupRole.OWNER),GroupMemberUiModel(2,"QA peer"),GroupMemberUiModel(3,"QA third"))
  val calls=IntArray(4)
  compose.setContent {val d=LocalDensity.current.density
   CompositionLocalProvider(LocalDensity provides Density(d,1.3f)) {AndroidChatTheme(darkTheme=true,appLanguage=AppLanguage.VIETNAMESE) {
    GroupInfoScreen("QA group long title ".repeat(5),GroupMembersUiState(conversationId=50,currentUserId=1,members=members),emptyList(),{calls[0]++},{calls[1]++},{calls[2]++},{calls[3]++},{})
   }}
  }
  compose.onNodeWithTag("group_info_edit").assertIsNotEnabled()
  compose.onNodeWithTag("group_info_search").performScrollTo().performClick();assertEquals(1,calls[2])
  compose.onNodeWithTag("group_info_add").performScrollTo().performClick();assertEquals(1,calls[3])
  compose.onNodeWithTag("group_info_mute").assertIsNotEnabled()
  compose.onNodeWithTag("group_info_members").performScrollTo().assertTextContains("Thành viên (3)").performClick();assertEquals(1,calls[1])
  for(tag in listOf("link","board","notifications","classify","translate","hide")){compose.onNodeWithTag("group_info_content").performScrollToNode(hasTestTag("group_info_$tag"));compose.onNodeWithTag("group_info_$tag").assertIsDisplayed().assertIsNotEnabled()}
 }
 @Test fun deniedMembershipDoesNotRevealCachedGroupNameOrMedia() {
  compose.setContent {AndroidChatTheme {GroupInfoScreen("PRIVATE GROUP MUST NOT SHOW",GroupMembersUiState(conversationId=50,currentUserId=99,members=listOf(GroupMemberUiModel(1,"Old owner",GroupRole.OWNER)),errorMessage="403"),emptyList(),{},{},{},{},{})}}
  compose.onNodeWithText("PRIVATE GROUP MUST NOT SHOW").assertDoesNotExist()
  compose.onNodeWithTag("group_info_media").assertDoesNotExist();compose.onNodeWithTag("group_info_members").assertDoesNotExist()
 }
}
