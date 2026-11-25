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

class Ui14PersonalInformationLiveTest {
 @get:Rule val compose=createEmptyComposeRule()
 private val inst get()=InstrumentationRegistry.getInstrumentation()
 private val context get()=inst.targetContext
 private fun shot(name:String) {
  compose.waitForIdle();Thread.sleep(700)
  val bitmap=requireNotNull(inst.uiAutomation.takeScreenshot())
  File(context.cacheDir,"ui14_$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG,100,it) };bitmap.recycle()
 }
 @Test(timeout=180000) fun realSettingsEditorCancelSavePersistenceAndTheme()=runBlocking<Unit> {
  val input=File(context.cacheDir,"ui14-private-input.json")
  val account=JSONObject(input.readText())
  val store=KeystoreAuthSessionStore(context);val original=store.read()
  val settings=AuthAppSettingsStore(context);val theme=settings.themePreference.first();val language=settings.languagePreference.first()
  val feature=AuthFeature(context,"http://127.0.0.1:18080")
  val transport=UrlConnectionAuthTransport("http://127.0.0.1:18080",true)
  var scenario:ActivityScenario<MainActivity>?=null
  fun server():String=runBlocking { val token=feature.tokenProvider.accessToken();val r=transport.execute("GET","/users/me/personal-information",bearerToken=token);assertEquals(200,r.statusCode);r.body }
  try {
   settings.setThemePreference(AppThemePreference.LIGHT);settings.setLanguagePreference(AppLanguage.VIETNAMESE)
   feature.repository.login(account.getString("email"),account.getString("password"))
   scenario=ActivityScenario.launch(MainActivity::class.java)
   lateinit var auth:AuthViewModel
   scenario.onActivity { auth=ViewModelProvider(it)[AuthViewModel::class.java] }
   compose.waitUntil(20000) { auth.uiState.value.authenticatedUser?.user?.id==account.getLong("userId") && !auth.uiState.value.isRestoringSession }
   compose.onNodeWithTag("main_tab_PROFILE").performClick();compose.onNodeWithTag("profile_settings").performClick()
   compose.onNodeWithTag("settings_entry_information").assertHasClickAction()
   compose.onNodeWithTag("settings_entry_information_preview").assertDoesNotExist()
   compose.onNodeWithText("Thông tin cá nhân").assertIsDisplayed();compose.onNodeWithText("Thông tin").assertDoesNotExist()
   shot("settings_updated")
   val before=server()
   compose.onNodeWithTag("settings_entry_information").performClick()
   compose.waitUntil(15000) {runCatching {compose.onNodeWithTag("personal_row_livingPlace").assertIsEnabled();true}.getOrDefault(false)}
   compose.onNodeWithTag("personal_row_livingPlace").performClick()
   compose.onNodeWithTag("personal_livingPlace").performTextReplacement("UNSAVED QA draft")
   compose.onNodeWithContentDescription("Quay lại").performClick()
   assertEquals(JSONObject(before).toString(),JSONObject(server()).toString())
   compose.onNodeWithTag("personal_row_livingPlace").performClick()
   compose.onNodeWithTag("personal_livingPlace").performTextReplacement("UI14 QA City")
   compose.onNodeWithTag("personal_field_audience").performClick();shot("privacy_options")
   compose.onNodeWithTag("audience_FRIENDS").performClick()
   compose.onNodeWithTag("personal_info_save").performClick()
   compose.waitUntil(20000) {runCatching {compose.onNodeWithTag("personal_information_list").assertIsDisplayed();true}.getOrDefault(false)}
   val saved=JSONObject(server());assertEquals("UI14 QA City",saved.getJSONObject("livingPlace").getString("value"))
   assertEquals("FRIENDS",saved.getJSONObject("livingPlace").getString("visibility"))
   assertEquals(JSONObject(before).getJSONObject("hometown").toString(),saved.getJSONObject("hometown").toString())
   settings.setThemePreference(AppThemePreference.DARK);compose.waitForIdle();shot("edit_personal_info_dark")
   File(context.cacheDir,"ui14-result.json").writeText(JSONObject().put("result","PASS").put("fixtureUserId",account.getLong("userId")).toString())
  } finally {
   scenario?.close();runCatching { feature.repository.logout() }
   if(original==null) store.clear() else store.write(original)
   settings.setThemePreference(theme);settings.setLanguagePreference(language);input.delete()
  }
 }
}
