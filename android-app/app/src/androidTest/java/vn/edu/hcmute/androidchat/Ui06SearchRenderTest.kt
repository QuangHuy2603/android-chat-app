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
import vn.edu.hcmute.androidchat.feature.contacts.data.*
import vn.edu.hcmute.androidchat.feature.contacts.viewmodel.ContactsViewModel
import vn.edu.hcmute.androidchat.feature.search.ui.UnifiedSearchScreen
import vn.edu.hcmute.androidchat.feature.settings.model.AppLanguage
import vn.edu.hcmute.androidchat.ui.theme.AndroidChatTheme
import java.io.File

/** Font/theme/render supplement, deliberately separate from live MainActivity evidence. */
class Ui06SearchRenderTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    @Test fun longRecentNamesScrollAndEllipsizeAtFont13InBothThemes() {
        val users=(100L..111L).map { User(it,null,"qa_user_$it","Tên liên hệ tổng hợp dài dành cho kiểm thử $it") }
        val repo=Ui04FixtureContacts().apply { searchedUsers=users }
        val history=object:RecentContactHistory {
            override suspend fun read(ownerUserId:Long)=users.map { RecentContactRef(it.id,it.username) }
            override suspend fun visit(ownerUserId:Long,selected:RecentContactRef) { error("No selection in render test") }
            override suspend fun remove(ownerUserId:Long,targetUserId:Long) { error("All fixtures public") }
        }
        val vm=ContactsViewModel(repo,Dispatchers.Main.immediate,900001,history)
        var dark by mutableStateOf(false)
        compose.setContent {
            val d=LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(d.density,1.3f)) {
                AndroidChatTheme(darkTheme=dark,appLanguage=AppLanguage.VIETNAMESE) {
                    UnifiedSearchScreen(vm,emptyList(),vm::onQueryChanged,{},{},{},"")
                }
            }
        }
        compose.waitUntil(5000) { vm.uiState.value.recentContacts.size==12 && !vm.uiState.value.isLoadingRecent }
        val layouts=mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
        compose.onNodeWithText(users.first().displayName,useUnmergedTree=true).performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult) { it(layouts) }
        assertEquals(1,layouts.single().lineCount);assertTrue(layouts.single().isLineEllipsized(0))
        compose.onNodeWithTag("recent_contacts_row").performScrollToNode(hasTestTag("recent_contact_111"))
        compose.onNodeWithTag("recent_contact_111").assertIsDisplayed()
        shot("unified_search_font13_light")
        compose.onNodeWithTag("unified_search_field").performTextReplacement("qa")
        compose.waitUntil(5000) { vm.uiState.value.hasSearched }
        compose.onNodeWithTag("unified_search_content").performScrollToNode(hasTestTag("user_result_111"))
        compose.onNodeWithContentDescription("Xóa nội dung tìm kiếm").performClick()
        compose.waitUntil(5000) { !vm.uiState.value.isLoadingRecent && vm.uiState.value.recentContacts.size==12 }
        compose.onNodeWithText("Liên hệ đã tìm").assertIsDisplayed()
        compose.onNodeWithTag("recent_contacts_row").assertIsDisplayed()
        compose.runOnIdle { dark=true }
        compose.onNodeWithTag("recent_contacts_row").assertIsDisplayed()
        shot("unified_search_font13_dark")
    }
    private fun shot(name:String) {
        compose.waitForIdle()
        val i=InstrumentationRegistry.getInstrumentation();val b=requireNotNull(i.uiAutomation.takeScreenshot())
        File(i.targetContext.cacheDir,"$name.png").outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it) };b.recycle()
    }
}
