package vn.edu.hcmute.androidchat

import androidx.activity.ComponentActivity
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import vn.edu.hcmute.androidchat.feature.chat.ui.*
import vn.edu.hcmute.androidchat.feature.chat.model.*
import vn.edu.hcmute.androidchat.feature.settings.model.AppLanguage
import vn.edu.hcmute.androidchat.ui.theme.AndroidChatTheme

class Ui12InfoRenderTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    @Test fun mediaPreviewUsesOnlySuppliedRealMetadataAndRecalledAttachmentsAreExcluded() {
        val media=listOf(
            MessageUiModel("photo",1,"p",57,2,false,MessageType.IMAGE,"QA supplied image", "2026-11-18T10:00:00Z",mediaRef=10),
            MessageUiModel("file",2,"f",57,2,false,MessageType.FILE,"QA supplied document.pdf", "2026-11-18T10:00:00Z",mediaRef=11),
            MessageUiModel("recalled",3,"r",57,2,false,MessageType.IMAGE,"Recalled must not appear", "2026-11-18T10:00:00Z",mediaRef=12,isRecalled=true))
        compose.setContent { AndroidChatTheme(appLanguage=AppLanguage.VIETNAMESE) { ConversationInfoScreen("QA supplied peer",null,"",media,{}) } }
        compose.onNodeWithTag("info_media").performScrollTo()
        compose.onNodeWithText("QA supplied image").assertExists()
        compose.onNodeWithText("QA supplied document.pdf").assertExists()
        compose.onNodeWithText("Recalled must not appear").assertDoesNotExist()
        compose.onAllNodes(hasClickAction()).assertCountEquals(1)
        compose.onNodeWithTag("info_content").performScrollToNode(hasTestTag("info_report"))
        compose.onNodeWithTag("info_report").assertIsNotEnabled()
    }

    @Test fun directLongNameActionsPreviewDisabledAndGroupActionsRetainedInLightDarkFont13() {
        var dark by mutableStateOf(false);var info by mutableStateOf(false);var group by mutableStateOf(false)
        var draft by mutableStateOf("QA retained draft");var voice=0;var video=0;var members=0
        val longName="QA Người nhận có tên rất dài để kiểm tra bố cục và dấu ba chấm"
        val messages=(1..40).map { MessageUiModel("test$it",it.toLong(),"c$it",57,2,false,content="QA message $it",createdAt="2026-11-18T10:00:00Z") }
        compose.setContent {
            val density=LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density,1.3f)) {
                AndroidChatTheme(darkTheme=dark,appLanguage=AppLanguage.VIETNAMESE) {
                    val saved=rememberSaveableStateHolder()
                    saved.SaveableStateProvider(if(info) "info" else "room") {
                        if(info) ConversationInfoScreen(longName,null,"",messages,{info=false})
                        else ChatRoomScreen(ChatRoomUiState(57,longName,isGroup=group,messages=messages,draftText=draft,isPeerOnline=true),{}, {draft=it},{},
                            onVoiceCallClick={voice++},onVideoCallClick={video++},onGroupMembersClick={members++},onConversationInfoClick={info=true})
                    }
                }
            }
        }
        for(mode in listOf(false,true)) {
            compose.runOnIdle {dark=mode}
            compose.onNodeWithTag("direct_chat_topbar").assertIsDisplayed()
            compose.onNodeWithContentDescription("Tìm kiếm tin nhắn").assertDoesNotExist()
            compose.onNodeWithContentDescription("Hình nền chat").assertDoesNotExist()
            val title=compose.onNodeWithTag("direct_chat_title").fetchSemanticsNode().boundsInRoot
            val call=compose.onNodeWithTag("chat_voice").fetchSemanticsNode().boundsInRoot
            val menu=compose.onNodeWithTag("chat_info").fetchSemanticsNode().boundsInRoot
            assertTrue(title.right<=call.left);assertTrue(menu.right<=compose.onRoot().fetchSemanticsNode().boundsInRoot.right)
            compose.onNodeWithTag("chat_voice").performClick();compose.onNodeWithTag("chat_video").performClick()
            compose.onNodeWithTag("chat_messages").performTouchInput { swipeUp() }
            val scrollBefore=compose.onNodeWithTag("chat_messages").fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.VerticalScrollAxisRange].value()
            compose.onNodeWithTag("chat_info").performClick()
            compose.onNodeWithTag("info_edit").assertIsNotEnabled().assertHasNoClickAction()
            compose.onAllNodes(hasClickAction()).assertCountEquals(1)
            compose.onNodeWithText("Tìm tin nhắn").assertIsNotEnabled().assertHasNoClickAction()
            compose.onNodeWithText("Xem trang cá nhân").assertIsNotEnabled()
            compose.onNodeWithText("Tắt thông báo").assertIsNotEnabled()
            compose.onNodeWithTag("info_media").performScrollTo()
            compose.onNodeWithText("Chưa có tệp đính kèm trong tin nhắn đã tải").assertExists()
            for(tag in listOf("info_common_groups","info_add_group","info_notifications","info_classify","info_translate","info_hide","info_protect","info_report")) {
                compose.onNodeWithTag("info_content").performScrollToNode(hasTestTag(tag))
                compose.onNodeWithTag(tag).assertIsNotEnabled().assertHasNoClickAction()
            }
            compose.onNodeWithTag("info_back").performClick()
            assertEquals("QA retained draft",draft)
            val scrollAfter=compose.onNodeWithTag("chat_messages").fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.VerticalScrollAxisRange].value()
            assertEquals(scrollBefore,scrollAfter,.01f)
            compose.runOnIdle {group=true}
            compose.onNodeWithTag("direct_chat_topbar").assertDoesNotExist()
            compose.onNodeWithTag("group_chat_info_entry").performClick()
            compose.onNodeWithTag("chat_info").performClick()
            compose.onNodeWithContentDescription("Tìm kiếm tin nhắn").assertDoesNotExist()
            compose.onNodeWithContentDescription("Hình nền chat").assertDoesNotExist()
            compose.runOnIdle {group=false}
        }
        assertEquals(2,voice);assertEquals(2,video);assertEquals(4,members)
    }
}
