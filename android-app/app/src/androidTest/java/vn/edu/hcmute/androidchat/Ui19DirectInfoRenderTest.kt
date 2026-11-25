package vn.edu.hcmute.androidchat

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.*
import vn.edu.hcmute.androidchat.feature.auth.data.*
import vn.edu.hcmute.androidchat.feature.auth.session.AuthTokenProvider
import vn.edu.hcmute.androidchat.feature.chat.data.*
import vn.edu.hcmute.androidchat.feature.chat.model.*
import vn.edu.hcmute.androidchat.feature.chat.viewmodel.DirectInfoViewModel
import vn.edu.hcmute.androidchat.feature.chat.ui.DirectInfoScreen
import vn.edu.hcmute.androidchat.feature.media.wallpaper.ChatWallpaper
import vn.edu.hcmute.androidchat.ui.theme.AndroidChatTheme

/** Render-only states; not used as evidence of live API/media success. */
class Ui19DirectInfoRenderTest {
 @get:Rule val compose=createComposeRule()
 @Test fun zeroCommonGroupsAndRemovedRowsAreAbsentInDarkLargeFont() {
  val token=object:AuthTokenProvider {override suspend fun accessToken()="render";override suspend fun refreshAfterUnauthorized()="render"}
  val store=object:DirectConversationStore {
   override fun get(owner:Long,id:Long)=DirectConversationSettings()
   override fun set(owner:Long,id:Long,value:DirectConversationSettings) {error("Render must not write")}
  }
  val api=object:ChatApiService by OkHttpChatApiService() {
   override suspend fun listConversations(baseUrl:String,accessToken:String,cursor:String?,limit:Int)=Result.success(CursorPageResult<ConversationUiModel>(emptyList(),null,false))
  }
  val http=object:AuthHttpTransport {override suspend fun execute(method:String,path:String,body:String?,bearerToken:String?)=AuthHttpResponse(200,"""{"items":[]}""")}
  val vm=DirectInfoViewModel("render-only",token,http,api,store)
  compose.runOnUiThread {vm.open(1,2,10)}
  compose.setContent {
   androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(2.5f,1.5f)) {
    AndroidChatTheme(darkTheme=true) {
     DirectInfoScreen("Synthetic render peer",null,"",vm,{},{},{},ChatWallpaper.DEFAULT,{},{},{},{},{})
    }
   }
  }
  compose.onNodeWithTag("info_common_groups").assertDoesNotExist()
  listOf("info_classify","info_translate","info_protect","info_report").forEach {compose.onNodeWithTag(it).assertDoesNotExist()}
  compose.onNodeWithTag("info_content").performScrollToNode(hasTestTag("info_delete"));compose.onNodeWithTag("info_delete").assertIsDisplayed()
  compose.onNodeWithTag("info_content").performScrollToIndex(0);compose.onNodeWithTag("info_edit").assertIsDisplayed()
 }
}
