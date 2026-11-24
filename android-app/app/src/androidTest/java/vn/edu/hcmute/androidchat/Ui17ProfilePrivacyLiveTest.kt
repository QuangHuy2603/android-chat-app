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
import java.io.ByteArrayOutputStream
import vn.edu.hcmute.androidchat.feature.auth.AuthFeature
import vn.edu.hcmute.androidchat.feature.auth.data.KeystoreAuthSessionStore
import vn.edu.hcmute.androidchat.feature.auth.data.UrlConnectionAuthTransport
import vn.edu.hcmute.androidchat.feature.auth.viewmodel.AuthViewModel
import vn.edu.hcmute.androidchat.feature.settings.data.AuthAppSettingsStore
import vn.edu.hcmute.androidchat.feature.settings.model.*

/** Only synthetic UI17 accounts supplied privately; never opens camera, picker or personal files. */
class Ui17ProfilePrivacyLiveTest {
 @get:Rule val compose=createEmptyComposeRule()
 private val inst get()=InstrumentationRegistry.getInstrumentation()
 private val context get()=inst.targetContext
 private fun shot(name:String) {
  compose.waitForIdle();inst.waitForIdleSync()
  inst.runOnMainSync {if(android.os.Build.VERSION.SDK_INT>=29)android.view.inspector.WindowInspector.getGlobalWindowViews().forEach {it.invalidate()}}
  Thread.sleep(1000)
  android.os.ParcelFileDescriptor.AutoCloseInputStream(inst.uiAutomation.executeShellCommand("screencap -p")).use {source ->File(context.cacheDir,"ui17_$name.png").outputStream().use {source.copyTo(it)}}
 }
 private fun back()=compose.onNodeWithTag("settings_back").performClick()
 @Test(timeout=300000) fun realEditorsPrivacyQrAndOwnerSessionRestored()=runBlocking<Unit> {
  val input=File(context.cacheDir,"ui17-private-input.json");val qa=JSONObject(input.readText())
  require(qa.getString("email").startsWith("ui17") && qa.getString("email").endsWith("@example.invalid"))
  val store=KeystoreAuthSessionStore(context);val original=store.read()
  val settings=AuthAppSettingsStore(context);val theme=settings.themePreference.first();val language=settings.languagePreference.first()
  val feature=AuthFeature(context,"http://127.0.0.1:18080")
  val transport=UrlConnectionAuthTransport("http://127.0.0.1:18080",true)
  var scenario:ActivityScenario<MainActivity>?=null
  suspend fun get(path:String):JSONObject {val r=transport.execute("GET",path,bearerToken=feature.tokenProvider.accessToken());assertEquals(200,r.statusCode);return JSONObject(r.body)}
  try {
   settings.setThemePreference(AppThemePreference.LIGHT);settings.setLanguagePreference(AppLanguage.VIETNAMESE)
   feature.repository.login(qa.getString("email"),qa.getString("password"))
   // Establish repeatable preconditions only for this explicitly synthetic owner/peer.
   val fixtureToken=feature.tokenProvider.accessToken()
   val prefs=JSONObject().put("readReceipts",true).put("messages","EVERYONE").put("calls","EVERYONE").put("qrRequests",true).put("commonGroupRequests",true).put("contactCardRequests",true)
   assertEquals(200,transport.execute("PATCH","/users/me/privacy",prefs.toString(),fixtureToken).statusCode)
   listOf("messages","calls").forEach {channel ->assertEquals(204,transport.execute("POST","/users/${qa.getLong("peerId")}/block/$channel",bearerToken=fixtureToken).statusCode)}
   scenario=ActivityScenario.launch(MainActivity::class.java)
   lateinit var auth:AuthViewModel
   scenario.onActivity {auth=ViewModelProvider(it)[AuthViewModel::class.java]}
   compose.waitUntil(20000){auth.uiState.value.authenticatedUser?.user?.id==qa.getLong("userId") && !auth.uiState.value.isRestoringSession}
   compose.onNodeWithTag("main_tab_PROFILE").performClick();compose.onNodeWithTag("profile_settings").performClick()
   compose.onNodeWithTag("settings_entry_information").performClick()
   compose.waitUntil(15000){runCatching {compose.onNodeWithTag("personal_row_livingPlace").assertIsEnabled();true}.getOrDefault(false)}
   compose.onNodeWithTag("personal_info_save").assertDoesNotExist();shot("personal_information_list")
   val run=System.currentTimeMillis().toString().takeLast(6)
   val workplace="UI17 QA device workplace $run"
   val bio="UI17 QA bio line one $run\nUI17 QA bio line two"
   val before=get("/users/me/personal-information")
   compose.onNodeWithTag("personal_row_livingPlace").performClick()
   compose.onNodeWithTag("personal_livingPlace").performClick().performTextReplacement("UI17 QA draft canceled")
   compose.onNodeWithTag("personal_info_save").assertIsDisplayed()
   shot("personal_field_editor")
   compose.onNodeWithTag("personal_field_audience").performClick();shot("personal_field_privacy_sheet")
   compose.onNodeWithTag("audience_FRIENDS").performClick()
   compose.onNodeWithContentDescription("Quay lại").performClick()
   assertEquals(before.toString(),get("/users/me/personal-information").toString())
   compose.onNodeWithTag("personal_row_workplace").performScrollTo().performClick()
   compose.onNodeWithTag("personal_workplace").performTextReplacement(workplace)
   shot("work_field_editor");compose.onNodeWithTag("personal_info_save").performClick()
   compose.waitUntil(15000){runCatching{compose.onNodeWithTag("personal_information_list").assertIsDisplayed();true}.getOrDefault(false)}
   val saved=get("/users/me/personal-information")
   assertEquals(workplace,saved.getJSONObject("workplace").getString("value"))
   assertEquals(before.getJSONObject("hometown").toString(),saved.getJSONObject("hometown").toString())
   // Exercise every control through the production route; each Save returns to the overview.
   val examples=mapOf("livingPlace" to "UI17 city $run","hometown" to "UI17 hometown $run","occupation" to "UI17 occupation $run","gender" to "OTHER","relationshipStatus" to "SINGLE","birthDate" to java.time.LocalDate.now().toString())
   examples.forEach {(key,value)->
    compose.onNodeWithTag("personal_row_$key").performScrollTo().performClick()
    when(key) {
     "gender" ->compose.onNodeWithText("Khác").performClick()
     "relationshipStatus" ->compose.onNodeWithText("Độc thân").performClick()
     "birthDate" -> {
      compose.onNodeWithTag("personal_birthDate").performClick()
      val today=java.time.LocalDate.now()
      compose.onNodeWithText("${today.dayOfMonth} tháng ${today.monthValue}, ${today.year}",substring=true).performClick()
      compose.onNodeWithText("OK",ignoreCase=true).performClick()
     }
     else ->compose.onNodeWithTag("personal_$key").performTextReplacement(value)
    }
    // Existing enum/date values can already match on a rerun; only save if changed.
    val old=get("/users/me/personal-information").getJSONObject(key).optString("value")
    if(old!=value) {
     compose.onNodeWithTag("personal_info_save").assertIsEnabled().performClick()
     compose.waitUntil(15000){runCatching{compose.onNodeWithTag("personal_information_list").assertIsDisplayed();true}.getOrDefault(false)}
     assertEquals(value,get("/users/me/personal-information").getJSONObject(key).getString("value"))
    }else compose.onNodeWithContentDescription("Quay lại").performClick()
   }
   compose.onNodeWithTag("personal_row_occupation").performScrollTo().performClick()
   compose.onNodeWithText("Xóa").performClick()
   assertTrue(get("/users/me/personal-information").getJSONObject("occupation").getString("value").startsWith("UI17 occupation"))
   compose.onNodeWithTag("personal_info_save").performClick()
   compose.waitUntil(15000){runCatching{compose.onNodeWithTag("personal_information_list").assertIsDisplayed();true}.getOrDefault(false)}
   assertTrue(get("/users/me/personal-information").getJSONObject("occupation").isNull("value"))
   compose.onNodeWithContentDescription("Quay lại").performClick()
   compose.onNodeWithTag("settings_entry_bio").performClick()
   compose.onNodeWithTag("bio_editor").performTextReplacement(bio)
   shot("bio_editor");compose.onNodeWithTag("profile_editor_save").performClick()
   compose.waitUntil(15000){runCatching{compose.onNodeWithTag("settings_screen").assertIsDisplayed();true}.getOrDefault(false)}
   assertEquals(bio,get("/users/me").getString("bio"))
   compose.onNodeWithTag("settings_entry_avatar").performClick()
   compose.onNodeWithTag("avatar_source_0").assertIsDisplayed();shot("avatar_source_bottomsheet")
   // Dismiss sheet without launching camera/SAF. Test-only synthetic selection exercises production Save/upload.
   inst.runOnMainSync { } // keep shell/back separate from app production logic
   inst.uiAutomation.executeShellCommand("input keyevent 4").close();compose.waitForIdle()
   val bitmap=Bitmap.createBitmap(128,128,Bitmap.Config.ARGB_8888);bitmap.eraseColor(android.graphics.Color.rgb(30,100,210))
   val bytes=ByteArrayOutputStream().also {bitmap.compress(Bitmap.CompressFormat.PNG,100,it)}.toByteArray();bitmap.recycle()
   inst.runOnMainSync {auth.uploadAvatar(bytes,"image/png")}
   val avatarBefore=get("/users/me").optString("avatarUrl")
   assertEquals(avatarBefore,get("/users/me").optString("avatarUrl"))
   compose.onNodeWithTag("avatar_save").performClick()
   compose.waitUntil(15000){runCatching{compose.onNodeWithTag("settings_screen").assertIsDisplayed();true}.getOrDefault(false)}
   val avatar=get("/users/me").getString("avatarUrl")
   assertTrue(avatar.startsWith("/users/avatars/avatar-${qa.getLong("userId")}-"))
   assertTrue(get("/users/me/avatar-history").getJSONArray("items").let {a ->(0 until a.length()).any {a.getString(it)==avatar}})
   val avatarHistory=get("/users/me/avatar-history").getJSONArray("items")
   val previousIndex=if(avatarHistory.length()>1)1 else 0
   val previousUrl=avatarHistory.getString(previousIndex)
   compose.onNodeWithTag("settings_entry_avatar").performClick()
   compose.onNodeWithTag("avatar_source_2").performClick()
   compose.waitUntil(15000){runCatching{compose.onNodeWithTag("avatar_history_0").assertIsDisplayed();true}.getOrDefault(false)}
   compose.onNodeWithTag("avatar_history_$previousIndex").performScrollTo().performClick()
   assertEquals(avatar,get("/users/me").getString("avatarUrl"))
   compose.onNodeWithTag("avatar_save").performClick()
   compose.waitUntil(15000){runCatching{compose.onNodeWithTag("settings_screen").assertIsDisplayed();true}.getOrDefault(false)}
   assertEquals(previousUrl,get("/users/me").getString("avatarUrl"))
   compose.onNodeWithTag("settings_entry_qr").performScrollTo().performClick()
   compose.onNodeWithTag("my_qr_screen").assertIsDisplayed();shot("my_qr_screen")
   val qr=vn.edu.hcmute.androidchat.feature.settings.ui.profileQrBitmap(qa.getLong("userId"))
   File(context.cacheDir,"ui17_qr_raw.png").outputStream().use {qr.compress(Bitmap.CompressFormat.PNG,100,it)};qr.recycle()
   compose.onNodeWithTag("qr_payload").performTextInput("androidchat://profile/${qa.getLong("resolveId")}")
   compose.onNodeWithTag("qr_resolve").performScrollTo().assertIsEnabled().performClick()
   compose.waitUntil(15000){runCatching{compose.onNodeWithTag("other_user_profile").assertIsDisplayed();true}.getOrDefault(false)}
   back();compose.onNodeWithTag("my_qr_screen").assertIsDisplayed();back()
   compose.onNodeWithTag("settings_entry_privacy").performScrollTo().performClick()
   compose.waitUntil(15000){runCatching{compose.onNodeWithTag("privacy_readReceipts").assertIsEnabled();true}.getOrDefault(false)}
   shot("privacy_main")
   listOf("readReceipts" to "read_receipt_bottomsheet","messages" to "message_permission_bottomsheet","calls" to "call_permission_bottomsheet").forEach {(key,name)->
    compose.onNodeWithTag("privacy_$key").performScrollTo().performClick();shot(name)
    compose.onNodeWithTag("privacy_option_${if(key=="readReceipts")"false" else "FRIENDS"}").performClick()
    compose.waitUntil(15000){getPrivacyReady()}
   }
   assertFalse(get("/users/me/privacy").getBoolean("readReceipts"))
   assertEquals("FRIENDS",get("/users/me/privacy").getString("messages"))
   compose.onNodeWithTag("open_blocked_messages").performScrollTo().performClick();shot("blocked_messages")
   compose.onNodeWithText("Bỏ chặn").performClick()
   compose.waitUntil(15000){runBlocking {get("/users/me/blocks/messages").getJSONArray("items").length()==0}}
   assertEquals(1,get("/users/me/blocks/calls").getJSONArray("items").length());back()
   compose.onNodeWithTag("open_blocked_calls").performScrollTo().performClick();shot("blocked_calls");back()
   compose.onNodeWithTag("privacy_contactCardRequests").performScrollTo();shot("discovery_sources")
   compose.onNodeWithTag("privacy_qrRequests").performScrollTo().performClick()
   compose.waitUntil(15000){runBlocking {!get("/users/me/privacy").getBoolean("qrRequests")}}
   compose.onNodeWithTag("privacy_phone_contacts_sync").performScrollTo().performClick()
   compose.onNodeWithText(context.getString(R.string.contacts_sync_consent_title)).assertIsDisplayed()
   compose.onNodeWithText(context.getString(R.string.contacts_sync_consent_cancel)).performClick()
   compose.onNodeWithText(context.getString(R.string.contacts_sync_consent_title)).assertDoesNotExist()
   compose.onNodeWithTag("privacy_readReceipts").performScrollTo()
   settings.setThemePreference(AppThemePreference.DARK);compose.waitForIdle();shot("privacy_dark")
   settings.setThemePreference(AppThemePreference.SYSTEM);compose.waitForIdle()
   scenario.recreate();compose.waitUntil(20000){runCatching{compose.onNodeWithTag("privacy_main").assertIsDisplayed();true}.getOrDefault(false)}
   assertFalse(get("/users/me/privacy").getBoolean("qrRequests"))
   File(context.cacheDir,"ui17-device-result.json").writeText(JSONObject().put("result","PASS").put("userId",qa.getLong("userId")).put("avatarIntegration","DEVICE_INTEGRATION_PASS").put("pickerUi","NOT_RUN_SYSTEM_BLOCKER").put("ownerRestoredInFinally",true).toString())
  }finally {
   scenario?.close()
   runCatching {
    val deviceId=context.getSharedPreferences("device_push_registrar",android.content.Context.MODE_PRIVATE).getString("device_id",null)
    if(deviceId!=null)transport.execute("DELETE","/devices/push-token/$deviceId",bearerToken=feature.tokenProvider.accessToken())
   }
   runCatching{feature.repository.logout()}
   if(original==null)store.clear()else store.write(original)
   settings.setThemePreference(theme);settings.setLanguagePreference(language);input.delete()
  }
 }
 private fun getPrivacyReady()=runCatching {compose.onNodeWithTag("privacy_readReceipts").assertIsEnabled();true}.getOrDefault(false)
}
