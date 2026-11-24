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
import vn.edu.hcmute.androidchat.feature.chat.data.*
import vn.edu.hcmute.androidchat.feature.chat.viewmodel.DirectInfoViewModel
import vn.edu.hcmute.androidchat.feature.settings.data.AuthAppSettingsStore
import vn.edu.hcmute.androidchat.feature.settings.model.*
import vn.edu.hcmute.androidchat.feature.media.wallpaper.*
import vn.edu.hcmute.androidchat.feature.media.push.ChatNotificationManager

/** Only synthetic QA users and fixtures. Always restores the original device session and settings. */
class Ui19DirectInfoLiveTest {
 @get:Rule val compose=createEmptyComposeRule()
 private val inst get()=InstrumentationRegistry.getInstrumentation()
 private val context get()=inst.targetContext
 private fun waitTag(tag:String){try {compose.waitUntil(25000){runCatching {compose.onNodeWithTag(tag).assertIsDisplayed();true}.getOrDefault(false)}}catch(t:Throwable){shot("failure_"+tag);throw t}}
 private fun click(tag:String){compose.onNodeWithTag("info_content").performScrollToNode(hasTestTag(tag));compose.onNodeWithTag(tag).performClick()}
 private fun shot(name:String) {
  compose.waitForIdle();inst.waitForIdleSync()
  inst.runOnMainSync {if(android.os.Build.VERSION.SDK_INT>=29)android.view.inspector.WindowInspector.getGlobalWindowViews().forEach {it.invalidate()}}
  Thread.sleep(700)
  android.os.ParcelFileDescriptor.AutoCloseInputStream(inst.uiAutomation.executeShellCommand("screencap -p")).use {src->File(context.cacheDir,"ui19_$name.png").outputStream().use {src.copyTo(it)}}
 }
 @Test(timeout=360000) fun productionRootSettingsMediaGroupsAndConfirmedMutations()=runBlocking<Unit> {
  val input=File(context.cacheDir,"ui19-private-input.json");val qa=JSONObject(input.readText())
  require(qa.getString("email").startsWith("ui17") && qa.getLong("userId")==138L)
  val store=KeystoreAuthSessionStore(context);val original=store.read()
  val settings=AuthAppSettingsStore(context);val theme=settings.themePreference.first();val language=settings.languagePreference.first()
  val prefs=DirectConversationPreferences(context);val owner=qa.getLong("userId");val conv=qa.getLong("directId")
  val prior=prefs.get(owner,conv);val wallpaper=WallpaperPreferences(context,owner);val oldWallpaper=wallpaper.get(conv)
  val feature=AuthFeature(context,"http://127.0.0.1:18080");val api=UrlConnectionAuthTransport("http://127.0.0.1:18080",true)
  var scenario:ActivityScenario<MainActivity>?=null
  suspend fun get(path:String):JSONObject {val r=api.execute("GET",path,bearerToken=feature.tokenProvider.accessToken());assertEquals(200,r.statusCode);return JSONObject(r.body)}
  var vm:DirectInfoViewModel?=null
  try {
   prefs.set(owner,conv,DirectConversationSettings())
   settings.setThemePreference(AppThemePreference.LIGHT);settings.setLanguagePreference(AppLanguage.VIETNAMESE)
   feature.repository.login(qa.getString("email"),qa.getString("password"))
   val count=get("/conversations/$conv/messages").getJSONArray("items").length()
   scenario=ActivityScenario.launch(MainActivity::class.java)
   lateinit var auth:AuthViewModel;lateinit var models:vn.edu.hcmute.androidchat.core.session.SessionViewModels
   scenario.onActivity {auth=ViewModelProvider(it)[AuthViewModel::class.java];models=ViewModelProvider(it)[vn.edu.hcmute.androidchat.core.session.SessionViewModels::class.java]}
   val existing=object:ViewModelProvider.Factory {override fun <T:androidx.lifecycle.ViewModel> create(modelClass:Class<T>):T=error("Existing model required")}
   compose.waitUntil(20000){auth.uiState.value.authenticatedUser?.user?.id==owner && !auth.uiState.value.isRestoringSession}
   waitTag("chat_conversation_list")
   compose.onNodeWithTag("chat_conversation_list").performScrollToNode(hasText(qa.getString("directTitle")))
   compose.onAllNodesWithText(qa.getString("directTitle")).onFirst().performClick();waitTag("direct_chat_info_entry")
   compose.onNodeWithTag("direct_chat_info_entry").performClick();waitTag("conversation_info_screen")
   vm=models.get(DirectInfoViewModel::class.java){existing}
   compose.waitUntil(25000){vm!!.state.value.conversationId==conv && !vm!!.state.value.busy && vm!!.state.value.groups.isNotEmpty()}
   assertFalse(vm!!.state.value.error);shot("info_light")
   listOf("info_classify","info_translate","info_protect","info_report").forEach {compose.onNodeWithTag(it).assertDoesNotExist()}
   compose.onNodeWithTag("info_edit").performClick();compose.onNodeWithText("Đổi tên gợi nhớ").assertIsDisplayed();compose.onNodeWithText("Đổi hình nền").assertIsDisplayed();shot("pencil_menu")
   compose.onNodeWithText("Đổi tên gợi nhớ").performClick();compose.onNodeWithTag("info_alias_input").performTextReplacement("UI19 cancelled alias")
   compose.onNodeWithText("Hủy").performClick();assertEquals("",prefs.get(owner,conv).alias)
   compose.onNodeWithTag("info_edit").performClick();compose.onNodeWithText("Đổi tên gợi nhớ").performClick()
   compose.onNodeWithTag("info_alias_input").performTextReplacement("UI19 local nickname");compose.onNodeWithTag("info_alias_save").performClick()
   compose.onNodeWithTag("info_peer_name").assertTextEquals("UI19 local nickname");assertEquals("UI19 local nickname",DirectConversationPreferences(context).get(owner,conv).alias)
   assertEquals("",prefs.get(139,conv).alias)
   compose.onNodeWithTag("info_back").performClick();compose.onNodeWithTag("direct_chat_title",useUnmergedTree=true).assertTextEquals("UI19 local nickname")
   compose.onNodeWithTag("direct_chat_info_entry").performClick();waitTag("info_search")
   compose.onNodeWithTag("info_search").performClick();waitTag("in_room_search")
   compose.onNodeWithTag("in_room_search").performTextReplacement("UI19")
   val room=models.get(vn.edu.hcmute.androidchat.feature.chat.viewmodel.ChatRoomViewModel::class.java){existing}
   compose.waitUntil(15000){room.uiState.value.searchResults.isNotEmpty()}
   assertTrue(room.uiState.value.searchResults.all {it.conversationId==conv && it.content.contains("UI19",true)})
   compose.onNodeWithContentDescription("Đóng tìm kiếm").performClick();compose.onNodeWithTag("direct_chat_info_entry").performClick();waitTag("info_edit")
   compose.onNodeWithTag("info_edit").performClick();compose.onNodeWithText("Đổi hình nền").performClick();compose.onNodeWithText("Xanh dịu").performClick()
   assertEquals(ChatWallpaper.SOFT_BLUE,wallpaper.get(conv));assertEquals(ChatWallpaper.DEFAULT,WallpaperPreferences(context,139).get(conv))
   click("info_mute");listOf("Trong 1 giờ","Trong 4 giờ","Đến 8 giờ sáng","Cho đến khi được mở lại").forEach {compose.onNodeWithText(it).assertIsDisplayed()};shot("mute_sheet")
   compose.onNodeWithTag("info_mute_HOUR").performClick();assertTrue(prefs.get(owner,conv).muteUntil>System.currentTimeMillis())
   assertFalse(ChatNotificationManager(context).showMessageNotification(conv,"QA","muted must not alert"))
   click("info_notifications");compose.onNodeWithTag("info_message_alerts").assertIsOff().performClick();assertEquals(0L,prefs.get(owner,conv).muteUntil)
   compose.onNodeWithTag("info_message_alerts").performClick();compose.onNodeWithTag("info_mute_FOUR_HOURS").performClick();compose.onNodeWithTag("info_message_alerts").assertIsOff().performClick()
   compose.onNodeWithTag("info_call_alerts").performClick();assertFalse(prefs.get(owner,conv).callAlerts)
   assertFalse(ChatNotificationManager(context).showIncomingCallNotification("ui19-muted",conversationId=conv,callerName="QA"))
   compose.onNodeWithTag("info_call_alerts").performClick();shot("notifications");compose.onNodeWithTag("info_back").performClick()
   click("info_hide");waitTag("info_password");compose.onNodeWithTag("info_password").performTextReplacement("ui19-wrong-account-password");compose.onNodeWithTag("info_hide_confirm").performClick()
   compose.waitUntil(15000){vm!!.state.value.passwordError};assertFalse(prefs.get(owner,conv).hidden)
   compose.onNodeWithTag("info_password").performTextReplacement(qa.getString("password"));compose.onNodeWithTag("info_hide_confirm").performClick()
   compose.waitUntil(15000){prefs.get(owner,conv).hidden};compose.onNodeWithTag("info_hide").assertIsOn();assertFalse(prefs.get(139,conv).hidden)
   compose.onNodeWithTag("info_back").performClick();compose.onNodeWithTag("chat_back").performClick();waitTag("chat_conversation_list")
   compose.onAllNodesWithText("UI19 local nickname").assertCountEquals(0)
   compose.onNodeWithTag("main_search_entry").performClick();waitTag("unified_search_field")
   compose.onNodeWithTag("unified_search_field").performTextReplacement("UI19 local nickname")
   waitTag("conversation_result_$conv");compose.onNodeWithTag("conversation_result_$conv").performClick();waitTag("direct_chat_info_entry")
   compose.onNodeWithTag("direct_chat_info_entry").performClick();waitTag("info_hide")
   compose.waitUntil(15000){!vm!!.state.value.busy}
   click("info_hide");compose.onNodeWithTag("info_password").assertDoesNotExist();assertFalse(prefs.get(owner,conv).hidden)
   click("info_block");compose.onNodeWithTag("info_block_messages").assertIsOff();compose.onNodeWithTag("info_block_calls").assertIsOff().performClick()
   assertFalse(vm!!.state.value.blockCalls);shot("block_sheet")
   compose.onNodeWithTag("info_block_apply").performClick();compose.waitUntil(15000){vm!!.state.value.blockCalls && !vm!!.state.value.busy}
   assertTrue(get("/users/me/blocks/calls").getJSONArray("items").let {a->(0 until a.length()).any {a.getJSONObject(it).getLong("id")==139L}})
   click("info_block");compose.onNodeWithTag("info_block_calls").performClick();compose.onNodeWithTag("info_block_apply").performClick();compose.waitUntil(15000){!vm!!.state.value.blockCalls && !vm!!.state.value.busy}
   click("info_common_groups");shot("common_groups");compose.onNodeWithTag("info_back").performClick()
   click("info_add_group");compose.onNodeWithTag("info_group_search").performTextReplacement(qa.getString("addGroupTitle"))
   compose.onAllNodes(isToggleable()).onFirst().performClick();compose.onNodeWithTag("info_content").performScrollToNode(hasTestTag("info_add_confirm"));compose.onNodeWithTag("info_add_confirm").performClick()
   compose.waitUntil(15000){vm!!.state.value.groups.any {it.conversation.id==qa.getLong("addGroupId") && it.joined} && !vm!!.state.value.busy}
   assertFalse(vm!!.state.value.error)
   click("info_add_group");compose.onNodeWithTag("info_group_search").performTextReplacement(qa.getString("addGroupTitle"));compose.onAllNodes(isToggleable()).onFirst().assertIsNotEnabled();shot("add_already_member");compose.onNodeWithTag("info_back").performClick()
   click("info_media");compose.waitUntil(20000){vm!!.state.value.messages.any {it.type==vn.edu.hcmute.androidchat.feature.chat.model.MessageType.IMAGE} && !vm!!.state.value.busy}
   shot("media_images")
   val image=vm!!.state.value.messages.first {it.type==vn.edu.hcmute.androidchat.feature.chat.model.MessageType.IMAGE}
   val monitor=inst.addMonitor(vn.edu.hcmute.androidchat.feature.media.MediaImagePreviewActivity::class.java.name,null,false)
   click("info_attachment_${image.localId}")
   val opened=inst.waitForMonitorWithTimeout(monitor,10000);inst.removeMonitor(monitor)
   assertNotNull("Authorized image viewer must actually launch",opened)
   assertFalse("Viewer must stay open for the same authenticated session",opened!!.isFinishing)
   waitTag("media_image_preview");waitTag("media_preview_image_content");shot("image_preview");compose.onNodeWithTag("media_preview_back").performClick()
   compose.onNodeWithText("File",useUnmergedTree=true).performClick();shot("media_files")
   val txt=vm!!.state.value.messages.first {it.content=="UI19_QA_notes.txt"}
   click("info_attachment_${txt.localId}");waitTag("media_text_preview");waitTag("media_preview_text_content");shot("text_preview");compose.onNodeWithTag("media_preview_back").performClick()
   val pdf=vm!!.state.value.messages.first {it.content=="UI19_QA_document.pdf"}
   click("info_attachment_${pdf.localId}");waitTag("media_pdf_preview");waitTag("media_preview_image_content");shot("pdf_preview");compose.onNodeWithTag("media_preview_back").performClick()
   compose.onNodeWithText("Link",useUnmergedTree=true).performClick();compose.onNodeWithText("https://example.invalid/qa").assertIsDisplayed();shot("media_links")
   compose.onNodeWithTag("info_back").performClick()
   settings.setThemePreference(AppThemePreference.DARK);compose.waitForIdle();shot("info_dark")
   settings.setThemePreference(AppThemePreference.SYSTEM);compose.waitForIdle()
   click("info_delete");shot("delete_confirmation");compose.onNodeWithTag("info_delete_cancel").performClick();assertFalse(prefs.get(owner,conv).deleted)
   click("info_delete");compose.onNodeWithTag("info_delete_confirm").performClick();waitTag("chat_conversation_list")
   assertTrue(prefs.get(owner,conv).deleted);compose.onAllNodesWithText("UI19 local nickname").assertCountEquals(0)
   assertEquals(count,get("/conversations/$conv/messages").getJSONArray("items").length())
   compose.onNodeWithTag("main_search_entry").performClick();waitTag("unified_search_field")
   compose.onNodeWithTag("unified_search_field").performTextReplacement("UI19 local nickname")
   waitTag("conversation_result_$conv");compose.onNodeWithTag("conversation_result_$conv").performClick();waitTag("direct_chat_info_entry")
   assertFalse(prefs.get(owner,conv).deleted)
   compose.onNodeWithTag("direct_chat_info_entry").performClick();waitTag("info_edit")
   compose.onNodeWithTag("info_edit").performClick();compose.onNodeWithText("Đổi tên gợi nhớ").performClick()
   compose.onNodeWithTag("info_alias_input").performTextReplacement("");compose.onNodeWithTag("info_alias_save").performClick()
   compose.onNodeWithTag("info_peer_name").assertTextEquals(qa.getString("directTitle"))
   File(context.cacheDir,"ui19-result.json").writeText(JSONObject().put("result","PASS").put("device","A71/API30").put("conversationId",conv).put("mediaImageOpened",true).put("wrongAndCorrectPassword",true).put("serverMessagesUnchanged",true).put("noCallsStarted",true).toString())
  }finally {
   scenario?.close()
   runCatching {api.execute("DELETE","/conversations/${qa.getLong("addGroupId")}/members/139",bearerToken=feature.tokenProvider.accessToken())}
   runCatching {api.execute("DELETE","/users/139/block/calls",bearerToken=feature.tokenProvider.accessToken())}
   prefs.set(owner,conv,prior);wallpaper.set(conv,oldWallpaper)
   runCatching {val device=context.getSharedPreferences("device_push_registrar",android.content.Context.MODE_PRIVATE).getString("device_id",null);if(device!=null)api.execute("DELETE","/devices/push-token/$device",bearerToken=feature.tokenProvider.accessToken())}
   runCatching {feature.repository.logout()};if(original==null)store.clear()else store.write(original)
   settings.setThemePreference(theme);settings.setLanguagePreference(language);input.delete()
  }
 }
}
