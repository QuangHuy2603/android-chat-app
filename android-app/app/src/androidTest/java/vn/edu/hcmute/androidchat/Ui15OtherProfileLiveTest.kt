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

class Ui15OtherProfileLiveTest {
 @get:Rule val compose=createEmptyComposeRule()
 private val inst get()=InstrumentationRegistry.getInstrumentation()
 private val context get()=inst.targetContext
 private fun shot(name:String) {
  compose.waitForIdle();inst.waitForIdleSync();Thread.sleep(1000)
  val b=requireNotNull(inst.uiAutomation.takeScreenshot())
  File(context.cacheDir,"ui15_$name.png").outputStream().use {b.compress(Bitmap.CompressFormat.PNG,100,it)};b.recycle()
 }
 @Test(timeout=180000) fun peerFromDirectMetadataReadonlyPrivacyDraftBackAndMenu()=runBlocking<Unit> {
  val input=File(context.cacheDir,"ui15-private-input.json");val qa=JSONObject(input.readText())
  val store=KeystoreAuthSessionStore(context);val original=store.read()
  val settings=AuthAppSettingsStore(context);val theme=settings.themePreference.first();val language=settings.languagePreference.first()
  val feature=AuthFeature(context,"http://127.0.0.1:18080")
  val transport=UrlConnectionAuthTransport("http://127.0.0.1:18080",true)
  var scenario:ActivityScenario<MainActivity>?=null
  suspend fun get(path:String):JSONObject {
   val response=transport.execute("GET",path,bearerToken=feature.tokenProvider.accessToken());assertEquals(200,response.statusCode);return JSONObject(response.body)
  }
  try {
   settings.setThemePreference(AppThemePreference.LIGHT);settings.setLanguagePreference(AppLanguage.VIETNAMESE)
   feature.repository.login(qa.getString("email"),qa.getString("password"))
   val before=get("/conversations").getJSONArray("items").length()
   val messagesBefore=get("/conversations/${qa.getLong("conversationId")}/messages").getJSONArray("items").length()
   val response=get("/users/${qa.getLong("peerUserId")}/profile")
   assertEquals(qa.getLong("peerUserId"),response.getJSONObject("user").getLong("id"))
   assertTrue(response.getJSONObject("personalInformation").getJSONObject("birthDate").isNull("value"))
   scenario=ActivityScenario.launch(MainActivity::class.java)
   lateinit var auth:AuthViewModel
   scenario.onActivity {auth=ViewModelProvider(it)[AuthViewModel::class.java]}
   compose.waitUntil(20000) {auth.uiState.value.authenticatedUser?.user?.id==qa.getLong("userId") && !auth.uiState.value.isRestoringSession}
   compose.waitUntil(20000) {runCatching{compose.onNodeWithText("UI15 QA Peer").assertExists();true}.getOrDefault(false)}
   compose.onNodeWithText("UI15 QA Peer").performClick()
   compose.onNodeWithTag("chat_composer").performTextInput("UI15 QA unsent draft")
   androidx.test.espresso.Espresso.closeSoftKeyboard();shot("chat_topbar_click_area")
   compose.onNodeWithTag("direct_chat_profile_entry").performTouchInput {click(androidx.compose.ui.geometry.Offset(width-2f,height/2f))}
   compose.waitUntil(15000) {runCatching{compose.onNodeWithTag("profile_v1_name").assertTextEquals("UI15 QA Peer");true}.getOrDefault(false)}
   compose.onNodeWithTag("other_user_profile").assertIsDisplayed();compose.onNodeWithTag("main_bottom_nav").assertDoesNotExist()
   compose.onNodeWithTag("profile_settings").assertDoesNotExist();compose.onNodeWithTag("personal_info_save").assertDoesNotExist()
   compose.onNodeWithText("UI15 QA peer bio").assertIsDisplayed();shot("other_user_profile_top")
   compose.onNodeWithText("UI15 FRIEND hometown").assertIsDisplayed()
   compose.onNodeWithText("2000-01-02").assertDoesNotExist();compose.onNodeWithText("Chưa cập nhật").assertDoesNotExist()
   shot("other_user_profile_personal_info")
   compose.onNodeWithText("UI15 FRIEND organization").performScrollTo().assertIsDisplayed()
   compose.onNodeWithText("UI15 PUBLIC role").performScrollTo().assertIsDisplayed();shot("other_user_profile_work")
   settings.setThemePreference(AppThemePreference.DARK);compose.waitForIdle();shot("other_user_profile_dark")
   compose.onNodeWithTag("settings_back").performClick();compose.onNodeWithTag("info_back").performClick()
   compose.onNodeWithTag("chat_composer").assertTextContains("UI15 QA unsent draft");shot("back_to_chat")
   compose.onNodeWithTag("direct_chat_info_entry").performClick();compose.onNodeWithTag("conversation_info_screen").assertIsDisplayed()
   compose.onNodeWithTag("info_back").performClick();compose.onNodeWithTag("chat_composer").assertTextContains("UI15 QA unsent draft")
   assertEquals(before,get("/conversations").getJSONArray("items").length())
   assertEquals(messagesBefore,get("/conversations/${qa.getLong("conversationId")}/messages").getJSONArray("items").length())
   File(context.cacheDir,"ui15-results.json").writeText(JSONObject().put("result","PASS").put("viewerUserId",qa.getLong("userId"))
    .put("peerUserId",qa.getLong("peerUserId")).put("conversationId",qa.getLong("conversationId")).toString())
  } finally {
   scenario?.close();runCatching{feature.repository.logout()}
   if(original==null)store.clear()else store.write(original)
   settings.setThemePreference(theme);settings.setLanguagePreference(language);input.delete()
  }
 }
}
