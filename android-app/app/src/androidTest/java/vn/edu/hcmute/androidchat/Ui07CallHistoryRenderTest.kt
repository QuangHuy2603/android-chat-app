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
import vn.edu.hcmute.androidchat.core.session.MainTab
import vn.edu.hcmute.androidchat.core.session.MainTabScaffold
import vn.edu.hcmute.androidchat.feature.calls.history.*
import vn.edu.hcmute.androidchat.feature.settings.model.AppLanguage
import vn.edu.hcmute.androidchat.ui.theme.AndroidChatTheme
import java.io.File

/** Synthetic UI states only; never calls invite/WebRTC or reads Android's SIM call log. */
class Ui07CallHistoryRenderTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    private fun row(id:String,name:String="QA Name very long for call history layout",username:String="qa_peer") =
        CallHistoryItem(id,"video","DIRECT","DECLINED","INCOMING","2026-11-17T01:20:00Z",name,username)

    @Test fun historySearchPagingDetailsAndFontThemes() {
        val first=(1..35).map { row("fixture_$it") }
        val beta=row("fixture_beta","QA Beta","qa_beta")
        var detailId=""
        val repo=object:CallHistoryRepository {
            override suspend fun page(cursor:String?,missed:Boolean) = if(missed) CallHistoryPage(emptyList())
                else if(cursor==null) CallHistoryPage(first,"next",true) else CallHistoryPage(listOf(first.first(),beta))
            override suspend fun detail(callId:String):CallHistoryItem { detailId=callId;return (first+beta).single { it.callId==callId } }
        }
        val vm=CallHistoryViewModel(repo,Dispatchers.Main.immediate)
        var selected by mutableStateOf<String?>(null)
        var dark by mutableStateOf(false)
        var font by mutableFloatStateOf(1f)
        compose.setContent {
            val density=LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density,font)) {
                AndroidChatTheme(darkTheme=dark,appLanguage=AppLanguage.VIETNAMESE) {
                    MainTabScaffold(if(selected==null) MainTab.CHATS else null,{}, {}, {}, {}) {
                        if(selected==null) CallHistoryScreen(vm,"") { selected=it }
                        else CallHistoryDetailsScreen(vm,selected!!,"") { selected=null }
                    }
                }
            }
        }
        compose.onNodeWithTag("call_history").performScrollToNode(hasTestTag("calls_more"))
        compose.onNodeWithTag("calls_more").performClick()
        compose.waitUntil(5000) { vm.uiState.value.items.size==36 }
        assertEquals(36,vm.uiState.value.items.map { it.callId }.distinct().size)
        compose.onNodeWithTag("call_history").performScrollToIndex(0)
        compose.onNodeWithTag("calls_history_filter").performClick()
        compose.onNodeWithTag("calls_search").performTextReplacement("qa_beta")
        compose.onNodeWithText("QA Beta").assertIsDisplayed()
        compose.onNodeWithTag("call_details_fixture_beta").performClick()
        compose.onNodeWithTag("call_history_details").assertIsDisplayed()
        compose.onNodeWithText("QA Beta").assertIsDisplayed();assertEquals("fixture_beta",detailId)
        compose.onNodeWithTag("main_bottom_nav").assertDoesNotExist()
        compose.onNodeWithContentDescription("Quay lại").performClick()
        compose.onNodeWithTag("main_tab_CHATS").assertIsSelected()
        compose.onNodeWithTag("calls_search").performTextClearance()
        compose.onNodeWithTag("history_fixture_1").assertExists()
        androidx.test.espresso.Espresso.closeSoftKeyboard()
        for(scale in listOf(1f,1.3f)) for(night in listOf(false,true)) {
            compose.runOnIdle { font=scale;dark=night }
            compose.onNodeWithTag("history_fixture_1").assertIsDisplayed()
            compose.onAllNodes(hasText("17/11/2026", substring=true)).onFirst().assertIsDisplayed()
            shot("synthetic_calls_font${scale}_${if(night) "dark" else "light"}")
        }
        compose.onNodeWithTag("calls_missed").performClick()
        compose.onNodeWithText("Hệ thống chưa ghi nhận riêng cuộc gọi nhỡ. Cuộc gọi bị từ chối hoặc đã kết thúc không được xem là gọi nhỡ.").assertIsDisplayed()
        assertTrue(vm.uiState.value.items.isEmpty())
    }

    @Test fun networkErrorRetryAndEmptyState() {
        var fail=true
        val repo=object:CallHistoryRepository {
            override suspend fun page(cursor:String?,missed:Boolean):CallHistoryPage { if(fail) error("offline");return CallHistoryPage(emptyList()) }
            override suspend fun detail(callId:String):CallHistoryItem=error("not allowed")
        }
        val vm=CallHistoryViewModel(repo,Dispatchers.Main.immediate)
        compose.setContent { AndroidChatTheme(appLanguage=AppLanguage.VIETNAMESE) { CallHistoryScreen(vm,"") {} } }
        compose.onNodeWithText("Không tải được lịch sử cuộc gọi. Vui lòng thử lại.").assertIsDisplayed()
        fail=false;compose.onNodeWithText("Thử lại").performClick()
        compose.onNodeWithText("Chưa có cuộc gọi nào").assertIsDisplayed()
    }

    private fun shot(name:String) {
        compose.waitForIdle()
        val i=InstrumentationRegistry.getInstrumentation();val bitmap=requireNotNull(i.uiAutomation.takeScreenshot())
        File(i.targetContext.cacheDir,"$name.png").outputStream().use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it) };bitmap.recycle()
    }
}
