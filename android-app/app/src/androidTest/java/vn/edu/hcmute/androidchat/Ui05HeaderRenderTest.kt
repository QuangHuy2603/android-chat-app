package vn.edu.hcmute.androidchat

import androidx.activity.ComponentActivity
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import kotlinx.coroutines.Dispatchers
import java.io.File
import vn.edu.hcmute.androidchat.feature.auth.data.AuthRepository
import vn.edu.hcmute.androidchat.feature.auth.model.*
import vn.edu.hcmute.androidchat.feature.auth.viewmodel.AuthViewModel
import vn.edu.hcmute.androidchat.feature.chat.model.*
import vn.edu.hcmute.androidchat.feature.chat.ui.ChatListScreen
import vn.edu.hcmute.androidchat.feature.settings.model.AppLanguage
import vn.edu.hcmute.androidchat.ui.theme.AndroidChatTheme
import vn.edu.hcmute.androidchat.core.session.MainTab
import vn.edu.hcmute.androidchat.core.session.MainTabScaffold

/** Real Composables + AuthViewModel, controlled repository; not live account-switch evidence. */
class Ui05HeaderRenderTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    @Test fun profileIdentityRemainsEditableWhileChatsHasNoRedundantHeaderInBothThemes() {
        val vm = AuthViewModel(HeaderRepository(), Dispatchers.Main.immediate)
        var dark by mutableStateOf(false)
        var connection by mutableStateOf(WsConnectionState.CONNECTED)
        var tab by mutableStateOf(MainTab.CHATS)
        var profileRoute by mutableStateOf("profile")
        compose.setContent {
            val auth by vm.uiState.collectAsState()
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density,1.3f)) {
                AndroidChatTheme(darkTheme = dark, appLanguage = AppLanguage.VIETNAMESE) {
                    MainTabScaffold(tab, { tab=it }, {}, {}, {}, profileTopBar={
                        if (profileRoute == "profile") vn.edu.hcmute.androidchat.feature.settings.ui.ProfileTopBar("qa_header") { profileRoute="settings" }
                    }) {
                        if(tab==MainTab.CHATS) ChatListScreen(ChatListUiState(connectionState=connection),{})
                        else when(profileRoute) {
                            "settings" -> vn.edu.hcmute.androidchat.feature.settings.ui.SettingsScreen(
                                auth.authenticatedUser?.user?.displayName.orEmpty(),auth, {profileRoute="profile"},
                                {profileRoute="editor"},{profileRoute="editor"},{},{},{}
                            )
                            "editor" -> vn.edu.hcmute.androidchat.feature.settings.ui.ProfileSettingsScreen(auth,
                                vm::onProfileDisplayNameChanged,vm::onProfileBioChanged,vm::saveProfile,{profileRoute="settings"})
                            else -> vn.edu.hcmute.androidchat.feature.settings.ui.ProfileScreen(auth.authenticatedUser?.user)
                        }
                    }
                }
            }
        }
        compose.onNodeWithTag("chat_account_header").assertDoesNotExist()
        compose.onNodeWithText("QA Header").assertDoesNotExist()
        compose.onNodeWithText("Đã kết nối").assertDoesNotExist()
        compose.onNodeWithText("Đoạn chat").assertIsDisplayed()
        compose.onAllNodes(hasSetTextAction()).assertCountEquals(0)
        compose.onNodeWithTag("main_tab_PROFILE").performClick()
        compose.onNodeWithTag("profile_v1_name").assertTextEquals("QA Header")
        val longName = "Nguyễn Quang Huy ".repeat(4).trim()
        assertNull(vn.edu.hcmute.androidchat.feature.auth.validation.AuthValidation.displayNameError(longName))
        compose.onNodeWithTag("profile_settings").performClick()
        compose.onNodeWithTag("settings_entry_bio").performClick()
        compose.onNodeWithTag("profile_display_name").performTextReplacement(longName)
        androidx.test.espresso.Espresso.closeSoftKeyboard()
        compose.onNodeWithText("Lưu thay đổi").performScrollTo().performClick()
        compose.onNodeWithTag("settings_back").performClick()
        compose.onNodeWithTag("settings_back").performClick()
        compose.onNodeWithTag("profile_v1_name").assertTextEquals(longName)
        assertEquals(longName,vm.uiState.value.authenticatedUser!!.user.displayName)
        shot("ui081_profile_identity_light")
        compose.runOnIdle { dark=true;connection=WsConnectionState.RECONNECTING }
        compose.onNodeWithTag("profile_v1_name").assertTextEquals(longName)
        compose.onNodeWithText("Trang cá nhân").assertDoesNotExist()
        shot("ui081_profile_identity_dark")
        compose.onNodeWithTag("main_tab_CHATS").performClick()
        compose.onNodeWithTag("chat_account_header").assertDoesNotExist()
        compose.onNodeWithText("Đang kết nối lại…").assertDoesNotExist()
        assertEquals(WsConnectionState.RECONNECTING,connection)
        compose.onNodeWithText("Đoạn chat").assertIsDisplayed()
        compose.onNodeWithTag("main_tab_PROFILE").performClick()
        compose.onNodeWithTag("profile_settings").performClick()
        compose.onNodeWithTag("settings_entry_bio").performClick()
        compose.onNodeWithTag("profile_display_name").performTextReplacement("QA Updated")
        androidx.test.espresso.Espresso.closeSoftKeyboard()
        compose.onNodeWithText("Lưu thay đổi").performScrollTo().performClick()
        compose.onNodeWithTag("settings_back").performClick()
        compose.onNodeWithTag("settings_back").performClick()
        compose.onNodeWithTag("profile_v1_name").assertTextEquals("QA Updated")
        assertEquals("QA Updated",vm.uiState.value.authenticatedUser!!.user.displayName)
    }
    private fun profileName(expected:String) {
        compose.onNodeWithTag("profile_display_name").assert(SemanticsMatcher.expectValue(
            androidx.compose.ui.semantics.SemanticsProperties.EditableText, androidx.compose.ui.text.AnnotatedString(expected)))
    }
    private fun shot(name:String) {
        compose.waitForIdle()
        val inst=InstrumentationRegistry.getInstrumentation()
        val bitmap=requireNotNull(inst.uiAutomation.takeScreenshot())
        File(inst.targetContext.cacheDir,"$name.png").outputStream().use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it) }
        bitmap.recycle()
    }
}
private class HeaderRepository : AuthRepository {
    private var user=User(900001,null,"qa_header","QA Header")
    override suspend fun restoreSession()=AuthResult(user,"ui05-render-session")
    override suspend fun register(email:String,password:String,displayName:String,username:String):AuthResult=error("No network writes")
    override suspend fun login(email:String,password:String):AuthResult=error("No network writes")
    override suspend fun logout()=false
    override suspend fun currentUser()=user
    override suspend fun updateProfile(displayName:String?,bio:String?):User {
        user=user.copy(displayName=displayName?:user.displayName,bio=bio?:user.bio);return user
    }
}
