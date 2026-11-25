package vn.edu.hcmute.androidchat

import android.graphics.Bitmap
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
import vn.edu.hcmute.androidchat.feature.auth.data.KeystoreAuthSessionStore
import vn.edu.hcmute.androidchat.feature.auth.data.UrlConnectionAuthTransport
import vn.edu.hcmute.androidchat.feature.auth.viewmodel.AuthViewModel
import vn.edu.hcmute.androidchat.feature.settings.data.AuthAppSettingsStore
import vn.edu.hcmute.androidchat.feature.settings.model.*

class Ui16GroupNavigationLiveTest {
 @get:Rule val compose=createEmptyComposeRule()
 private val inst get()=InstrumentationRegistry.getInstrumentation()
 private val context get()=inst.targetContext
 private fun shot(name:String) {
  compose.waitForIdle();inst.waitForIdleSync()
  inst.runOnMainSync { if(android.os.Build.VERSION.SDK_INT >= 29) android.view.inspector.WindowInspector.getGlobalWindowViews().forEach {it.invalidate()} }
  Thread.sleep(1000)
  android.os.ParcelFileDescriptor.AutoCloseInputStream(inst.uiAutomation.executeShellCommand("screencap -p")).use { source ->
   File(context.cacheDir,"ui16_$name.png").outputStream().use {source.copyTo(it)}
  }
 }
 @Test(timeout=180000) fun existingQaGroupTitleAndMenuSameIdNoMutationsDraftAndDirectRegression()=runBlocking<Unit> {
  val input=File(context.cacheDir,"ui16-private-input.json");val qa=JSONObject(input.readText())
  val store=KeystoreAuthSessionStore(context);val original=store.read()
  val settings=AuthAppSettingsStore(context);val theme=settings.themePreference.first();val language=settings.languagePreference.first()
  val feature=AuthFeature(context,"http://127.0.0.1:18080")
  val transport=UrlConnectionAuthTransport("http://127.0.0.1:18080",true)
  var scenario:ActivityScenario<MainActivity>?=null
  suspend fun get(path:String):String {
   val r=transport.execute("GET",path,bearerToken=feature.tokenProvider.accessToken());assertEquals(200,r.statusCode);return r.body
  }
  try {
   settings.setThemePreference(AppThemePreference.LIGHT);settings.setLanguagePreference(AppLanguage.VIETNAMESE)
   feature.repository.login(qa.getString("email"),qa.getString("password"))
   val groupId=qa.getLong("groupId");val groupTitle=qa.getString("groupTitle")
   val beforeCount=JSONObject(get("/conversations")).getJSONArray("items").length()
   val membersBefore=get("/conversations/$groupId/members")
   val messagesBefore=JSONObject(get("/conversations/$groupId/messages")).getJSONArray("items").length()
   scenario=ActivityScenario.launch(MainActivity::class.java)
   lateinit var auth:AuthViewModel
   lateinit var sessions:vn.edu.hcmute.androidchat.core.session.SessionViewModels
   scenario.onActivity {auth=ViewModelProvider(it)[AuthViewModel::class.java];sessions=ViewModelProvider(it)[vn.edu.hcmute.androidchat.core.session.SessionViewModels::class.java]}
   val existing=object:ViewModelProvider.Factory {override fun <T:androidx.lifecycle.ViewModel> create(c:Class<T>):T=error("Existing model required")}
   fun room()=sessions.get(vn.edu.hcmute.androidchat.feature.chat.viewmodel.ChatRoomViewModel::class.java){existing}
   fun members()=sessions.get(vn.edu.hcmute.androidchat.feature.groups.viewmodel.GroupMembersViewModel::class.java){existing}
   compose.waitUntil(20000) {auth.uiState.value.authenticatedUser?.user?.id==qa.getLong("userId") && !auth.uiState.value.isRestoringSession}
   compose.waitUntil(20000) {runCatching{compose.onNodeWithTag("chat_conversation_list").assertExists();true}.getOrDefault(false)}
   compose.onNodeWithTag("chat_conversation_list").performScrollToNode(hasText(groupTitle))
   compose.onNodeWithText(groupTitle).performClick()
   assertTrue(room().uiState.value.isGroup);assertEquals(groupId,room().uiState.value.conversationId)
   compose.onNodeWithTag("chat_composer").performTextInput("UI16 QA unsent draft")
   androidx.test.espresso.Espresso.closeSoftKeyboard();shot("group_topbar_light")
   compose.onNodeWithTag("group_chat_info_entry").performTouchInput {click(androidx.compose.ui.geometry.Offset(width-2f,height/2f))}
   compose.onNodeWithTag("group_info_members").performClick()
   compose.waitUntil(15000){members().uiState.value.conversationId==groupId && !members().uiState.value.isLoading && members().uiState.value.members.isNotEmpty()}
   compose.onNodeWithTag("group_chat_topbar").assertDoesNotExist();compose.onNodeWithText(groupTitle).assertIsDisplayed()
   compose.onNodeWithTag("other_user_profile").assertDoesNotExist();compose.onNodeWithTag("conversation_info_screen").assertDoesNotExist()
   shot("group_info_from_title")
   compose.onNodeWithContentDescription("Quay lại").performClick();compose.onNodeWithTag("group_info_back").performClick()
   compose.onNodeWithTag("chat_composer").assertTextContains("UI16 QA unsent draft")
   assertEquals(groupId,room().uiState.value.conversationId)
   compose.onNodeWithTag("group_chat_info_entry").performClick();compose.onNodeWithTag("group_info_members").performClick()
   compose.waitUntil(15000){members().uiState.value.conversationId==groupId && !members().uiState.value.isLoading}
   compose.onNodeWithText(groupTitle).assertIsDisplayed();shot("group_info_from_menu")
   compose.onNodeWithContentDescription("Quay lại").performClick();compose.onNodeWithTag("group_info_back").performClick()
   settings.setThemePreference(AppThemePreference.DARK);compose.waitForIdle();shot("group_topbar_dark")
   settings.setThemePreference(AppThemePreference.SYSTEM);compose.waitForIdle()
   compose.onNodeWithTag("group_chat_topbar").assertIsDisplayed();compose.onNodeWithTag("chat_composer").assertTextContains("UI16 QA unsent draft")
   assertEquals(membersBefore,get("/conversations/$groupId/members"))
   assertEquals(messagesBefore,JSONObject(get("/conversations/$groupId/messages")).getJSONArray("items").length())
   assertEquals(beforeCount,JSONObject(get("/conversations")).getJSONArray("items").length())
   compose.onNodeWithTag("chat_back").performClick()
   compose.onNodeWithTag("chat_conversation_list").performScrollToNode(hasText(qa.getString("directTitle")))
   compose.onNodeWithText(qa.getString("directTitle")).performClick()
   compose.onNodeWithTag("direct_chat_topbar").assertIsDisplayed();shot("direct_topbar_regression")
   compose.onNodeWithTag("direct_chat_info_entry").performClick();compose.onNodeWithTag("info_open_profile").performClick()
   compose.waitUntil(15000){runCatching{compose.onNodeWithTag("other_user_profile").assertIsDisplayed();true}.getOrDefault(false)}
   compose.onNodeWithTag("settings_back").performClick();compose.onNodeWithTag("info_back").performClick()
   compose.onNodeWithTag("direct_chat_info_entry").performClick();compose.onNodeWithTag("conversation_info_screen").assertIsDisplayed()
   compose.onNodeWithTag("info_back").performClick()
   File(context.cacheDir,"ui16-results.json").writeText(JSONObject().put("result","PASS").put("groupId",groupId).put("membershipUnchanged",true).put("messageCountUnchanged",true).put("conversationCountUnchanged",true).toString())
  } finally {
   scenario?.close();runCatching{feature.repository.logout()}
   if(original==null)store.clear()else store.write(original)
   settings.setThemePreference(theme);settings.setLanguagePreference(language);input.delete()
  }
 }
}
