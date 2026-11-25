package vn.edu.hcmute.androidchat

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.*
import org.junit.Assert.*
import java.io.File
import vn.edu.hcmute.androidchat.feature.auth.AuthFeature
import vn.edu.hcmute.androidchat.feature.auth.data.*
import vn.edu.hcmute.androidchat.feature.auth.viewmodel.AuthViewModel
import vn.edu.hcmute.androidchat.feature.settings.data.AuthAppSettingsStore
import vn.edu.hcmute.androidchat.feature.settings.model.*

/** Existing synthetic conversations only. No calls, message sends, member/role writes or group creation. */
class Ui18NavigationLiveTest {
 @get:Rule val compose=createEmptyComposeRule()
 private val inst get()=InstrumentationRegistry.getInstrumentation()
 private val context get()=inst.targetContext
 private fun shot(name:String) {
  compose.waitForIdle();inst.waitForIdleSync()
  inst.runOnMainSync {if(android.os.Build.VERSION.SDK_INT>=29)android.view.inspector.WindowInspector.getGlobalWindowViews().forEach {it.invalidate()}}
  Thread.sleep(1000)
  android.os.ParcelFileDescriptor.AutoCloseInputStream(inst.uiAutomation.executeShellCommand("screencap -p")).use {src ->File(context.cacheDir,"ui18_$name.png").outputStream().use {src.copyTo(it)}}
 }
 private fun waitTag(tag:String){compose.waitUntil(20000){runCatching {compose.onNodeWithTag(tag).assertIsDisplayed();true}.getOrDefault(false)}}
 @Test(timeout=240000) fun directGroupInfoChildBackSearchAndReadOnlyInvariants()=runBlocking<Unit> {
  val input=File(context.cacheDir,"ui18-private-input.json");val qa=JSONObject(input.readText())
  require(qa.getString("email").startsWith("ui17") && qa.getString("email").endsWith("@example.invalid"))
  val store=KeystoreAuthSessionStore(context);val original=store.read()
  val settings=AuthAppSettingsStore(context);val theme=settings.themePreference.first();val language=settings.languagePreference.first()
  val feature=AuthFeature(context,"http://127.0.0.1:18080");val api=UrlConnectionAuthTransport("http://127.0.0.1:18080",true)
  var scenario:ActivityScenario<MainActivity>?=null
  suspend fun get(path:String):JSONObject {val r=api.execute("GET",path,bearerToken=feature.tokenProvider.accessToken());assertEquals(200,r.statusCode);return if(path.endsWith("/members"))JSONObject().put("items",org.json.JSONArray(r.body)) else JSONObject(r.body)}
  try {
   settings.setThemePreference(AppThemePreference.LIGHT);settings.setLanguagePreference(AppLanguage.VIETNAMESE)
   feature.repository.login(qa.getString("email"),qa.getString("password"))
   val groupId=qa.getLong("groupId");val directId=qa.getLong("directId")
   val conversationCount=get("/conversations").getJSONArray("items").length()
   val membership=get("/conversations/$groupId/members").toString()
   val groupMessages=get("/conversations/$groupId/messages").getJSONArray("items").length()
   val directMessages=get("/conversations/$directId/messages").getJSONArray("items").length()
   scenario=ActivityScenario.launch(MainActivity::class.java)
   lateinit var auth:AuthViewModel;lateinit var sessionModels:vn.edu.hcmute.androidchat.core.session.SessionViewModels
   scenario.onActivity {auth=ViewModelProvider(it)[AuthViewModel::class.java];sessionModels=ViewModelProvider(it)[vn.edu.hcmute.androidchat.core.session.SessionViewModels::class.java]}
   val existing=object:ViewModelProvider.Factory {override fun <T:androidx.lifecycle.ViewModel> create(modelClass:Class<T>):T=error("Existing model required")}
   fun room()=sessionModels.get(vn.edu.hcmute.androidchat.feature.chat.viewmodel.ChatRoomViewModel::class.java){existing}
   compose.waitUntil(20000){auth.uiState.value.authenticatedUser?.user?.id==qa.getLong("userId") && !auth.uiState.value.isRestoringSession}
   waitTag("chat_conversation_list")
   compose.onNodeWithTag("chat_conversation_list").performScrollToNode(hasText(qa.getString("directTitle")))
   compose.onAllNodesWithText(qa.getString("directTitle")).onFirst().performClick()
   waitTag("direct_chat_topbar");assertEquals(directId,room().uiState.value.conversationId)
   compose.onNodeWithTag("chat_info").assertDoesNotExist();shot("direct_topbar_three_icons")
   compose.onNodeWithTag("chat_composer").performTextReplacement("UI18 direct unsent draft");androidx.test.espresso.Espresso.closeSoftKeyboard()
   compose.onNodeWithTag("direct_chat_info_entry").performTouchInput {click(androidx.compose.ui.geometry.Offset(width-2f,height/2f))}
   waitTag("conversation_info_screen");compose.onNodeWithTag("other_user_profile").assertDoesNotExist();shot("direct_conversation_info")
   compose.onNodeWithTag("info_open_profile").performClick();waitTag("other_user_profile")
   compose.onNodeWithTag("settings_back").performClick();waitTag("conversation_info_screen")
   compose.onNodeWithTag("info_back").performClick();compose.onNodeWithTag("chat_composer").assertTextContains("UI18 direct unsent draft")
   assertEquals(directId,room().uiState.value.conversationId)
   compose.onNodeWithTag("chat_back").performClick();waitTag("chat_conversation_list")
   compose.onNodeWithTag("chat_conversation_list").performScrollToNode(hasText(qa.getString("groupTitle")))
   compose.onAllNodesWithText(qa.getString("groupTitle")).onFirst().performClick()
   waitTag("group_chat_topbar");assertEquals(groupId,room().uiState.value.conversationId)
   compose.onNodeWithTag("chat_composer").performTextReplacement("UI18 group unsent draft");androidx.test.espresso.Espresso.closeSoftKeyboard();shot("group_topbar_three_icons")
   compose.onNodeWithTag("group_chat_info_entry").performTouchInput {doubleClick(androidx.compose.ui.geometry.Offset(width-2f,height/2f))}
   waitTag("group_info_members");compose.onNodeWithTag("group_members_screen").assertDoesNotExist();compose.onNodeWithTag("other_user_profile").assertDoesNotExist()
   compose.onNodeWithTag("group_info_members").assertTextContains("Thành viên (${JSONObject(membership).getJSONArray("items").length()})")
   compose.onNodeWithTag("group_info_name").assertTextEquals(qa.getString("groupTitle"));shot("group_info_top")
   compose.onNodeWithTag("group_info_content").performScrollToNode(hasTestTag("group_info_media"));shot("group_info_media")
   compose.onNodeWithTag("group_info_content").performScrollToNode(hasTestTag("group_info_hide"));shot("group_info_bottom")
   compose.onNodeWithTag("group_info_content").performScrollToNode(hasTestTag("group_info_members"));compose.onNodeWithTag("group_info_members").performClick();waitTag("group_members_screen");shot("group_members_from_info")
   compose.onNodeWithContentDescription("Quay lại").performClick();waitTag("group_info_members")
   compose.onNodeWithTag("group_info_content").performScrollToNode(hasTestTag("group_info_add"));compose.onNodeWithTag("group_info_add").performClick();waitTag("group_members_screen")
   compose.onNodeWithText("Thêm thành viên").assertIsDisplayed()
   androidx.test.espresso.Espresso.pressBack();compose.onNodeWithContentDescription("Quay lại").performClick();waitTag("group_info_members")
   compose.onNodeWithTag("group_info_content").performScrollToNode(hasTestTag("group_info_search"));compose.onNodeWithTag("group_info_search").performClick();waitTag("in_room_search")
   compose.onNodeWithTag("in_room_search").performTextInput("UI17")
   compose.waitUntil(10000){room().uiState.value.searchQuery=="UI17"};assertEquals(groupId,room().uiState.value.conversationId)
   compose.onNodeWithContentDescription("Đóng tìm kiếm").performClick();compose.onNodeWithTag("chat_composer").assertTextContains("UI18 group unsent draft")
   compose.onNodeWithTag("group_chat_info_entry").performClick();waitTag("group_info_members")
   compose.onNodeWithTag("group_info_content").performScrollToIndex(0)
   settings.setThemePreference(AppThemePreference.DARK);compose.waitForIdle();shot("group_info_dark")
   settings.setThemePreference(AppThemePreference.SYSTEM);compose.waitForIdle()
   compose.onNodeWithTag("group_info_back").performClick();compose.onNodeWithTag("chat_composer").assertTextContains("UI18 group unsent draft")
   assertEquals(groupId,room().uiState.value.conversationId)
   assertEquals(membership,get("/conversations/$groupId/members").toString())
   assertEquals(conversationCount,get("/conversations").getJSONArray("items").length())
   assertEquals(groupMessages,get("/conversations/$groupId/messages").getJSONArray("items").length())
   assertEquals(directMessages,get("/conversations/$directId/messages").getJSONArray("items").length())
   compose.onNodeWithTag("chat_back").performClick();waitTag("chat_conversation_list");compose.onNodeWithTag("main_bottom_nav").assertIsDisplayed()
   listOf("CHATS","CONTACTS","PROFILE").forEach {compose.onNodeWithTag("main_tab_$it").assertIsDisplayed()}
   File(context.cacheDir,"ui18-result.json").writeText(JSONObject().put("result","PASS").put("groupId",groupId).put("directId",directId).put("membershipUnchanged",true).put("messagesUnchanged",true).put("noCallsStarted",true).toString())
  }finally {
   scenario?.close()
   runCatching {val device=context.getSharedPreferences("device_push_registrar",android.content.Context.MODE_PRIVATE).getString("device_id",null);if(device!=null)api.execute("DELETE","/devices/push-token/$device",bearerToken=feature.tokenProvider.accessToken())}
   runCatching {feature.repository.logout()};if(original==null)store.clear()else store.write(original)
   settings.setThemePreference(theme);settings.setLanguagePreference(language);input.delete()
  }
 }
}
