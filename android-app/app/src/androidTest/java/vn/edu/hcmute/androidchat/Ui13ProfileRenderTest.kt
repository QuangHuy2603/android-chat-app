package vn.edu.hcmute.androidchat

import androidx.activity.ComponentActivity
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import vn.edu.hcmute.androidchat.core.session.*
import vn.edu.hcmute.androidchat.feature.auth.data.AuthRepository
import vn.edu.hcmute.androidchat.feature.auth.model.*
import vn.edu.hcmute.androidchat.feature.auth.viewmodel.AuthViewModel
import vn.edu.hcmute.androidchat.feature.settings.ui.*
import vn.edu.hcmute.androidchat.feature.settings.model.*
import vn.edu.hcmute.androidchat.ui.theme.AndroidChatTheme

class Ui13ProfileRenderTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    @Test fun centeredLongUsernameMultilineBioSevenNeutralFieldsAndPinnedChromeInBothThemesAndFonts() {
        var dark by mutableStateOf(false);var font by mutableFloatStateOf(1f);var gears=0;var language by mutableStateOf(AppLanguage.VIETNAMESE)
        val user=User(910013,null,"qa_username_that_is_long_enough_to_stress_the_centered_header", "QA Profile with a long saved display name",bio="QA line one\nQA line two\n"+"More QA bio. ".repeat(8))
        compose.setContent {
            val d=LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(d.density,font)) {
                AndroidChatTheme(darkTheme=dark,appLanguage=language) {
                    MainTabScaffold(MainTab.PROFILE,{}, {}, {}, {},profileTopBar={ProfileTopBar(user.username,{gears++})}) { ProfileScreen(user) }
                }
            }
        }
        for(mode in listOf(false,true)) for(scale in listOf(1f,1.3f)) {
            compose.runOnIdle {dark=mode;font=scale}
            compose.onNodeWithTag("main_search_top_bar").assertDoesNotExist();compose.onNodeWithTag("main_plus").assertDoesNotExist()
            compose.onNodeWithTag("profile_username").assertTextEquals(user.username)
            compose.onNodeWithTag("profile_username_cluster").assertHasNoClickAction()
            val header=compose.onNodeWithTag("profile_topbar").fetchSemanticsNode().boundsInRoot
            val cluster=compose.onNodeWithTag("profile_username_cluster").fetchSemanticsNode().boundsInRoot
            val gear=compose.onNodeWithTag("profile_settings").fetchSemanticsNode().boundsInRoot
            assertEquals(header.center.x,cluster.center.x,1f);assertTrue(cluster.right<=gear.left)
            compose.onNodeWithTag("profile_v1_content").performScrollToIndex(0)
            compose.onNodeWithTag("profile_v1_name").assertTextEquals(user.displayName)
            compose.onNodeWithTag("profile_v1_bio").assertTextEquals(user.bio!!)
            compose.onNodeWithTag("profile_v1_avatar").assertHasNoClickAction()
            compose.onAllNodes(hasSetTextAction()).assertCountEquals(0)
            for(label in listOf("Nơi sống","Quê quán","Ngày sinh","Tình trạng quan hệ","Giới tính","Nơi làm việc","Nghề nghiệp")) {
                compose.onNodeWithTag("profile_v1_content").performScrollToNode(hasText(label));compose.onNodeWithText(label).assertIsDisplayed()
            }
            compose.onNodeWithTag("profile_settings").assertIsDisplayed();compose.onNodeWithTag("main_tab_PROFILE").assertIsSelected()
            assertEquals(header,compose.onNodeWithTag("profile_topbar").fetchSemanticsNode().boundsInRoot)
            compose.onNodeWithTag("profile_settings").performClick()
        }
        assertEquals(4,gears)
        compose.runOnIdle {language=AppLanguage.ENGLISH}
        compose.onNodeWithTag("profile_v1_content").performScrollToNode(hasText("Occupation"))
        compose.onNodeWithText("Occupation").assertIsDisplayed();compose.onNodeWithText("Workplace").assertExists()
        compose.onAllNodesWithText("Not provided").fetchSemanticsNodes().let { assertTrue(it.isNotEmpty()) }
        compose.onNodeWithContentDescription("Settings").assertIsDisplayed()
    }

    @Test fun savedProfileIsSeparateFromEditorDraftAndExistingSaveFailureRetryStillWorks() {
        val repo=Ui13ProfileRepository();val vm=AuthViewModel(repo,Dispatchers.Main.immediate)
        var route by mutableStateOf("profile")
        compose.setContent {
            val auth by vm.uiState.collectAsState()
            AndroidChatTheme(appLanguage=AppLanguage.VIETNAMESE) {
                val isProfile = route == "profile"
                MainTabScaffold(if(isProfile) MainTab.PROFILE else null,{}, {}, {}, {},profileTopBar={ProfileTopBar(auth.authenticatedUser?.user?.username.orEmpty(),{route="settings"})}) {
                    when (route) {
                        "settings" -> SettingsScreen(
                            auth.authenticatedUser?.user?.displayName?.takeIf { it.isNotBlank() }
                                ?: auth.authenticatedUser?.user?.username.orEmpty(), auth,
                            onBackClick={route="profile"}, onAvatarClick={route="editor"}, onBioClick={route="editor"},
                            onPrivacyClick={}, onAppearanceLanguageClick={}, onLogout={}
                        )
                        "editor" -> ProfileSettingsScreen(auth,vm::onProfileDisplayNameChanged,vm::onProfileBioChanged,vm::saveProfile,
                            {vm.discardProfileDraft();route="settings"},onUploadAvatar=vm::uploadAvatar)
                        else -> ProfileScreen(auth.authenticatedUser?.user)
                    }
                }
            }
        }
        compose.onNodeWithTag("profile_v1_name").assertTextEquals("qa_owner") // Blank saved name falls back to username.
        compose.onNodeWithTag("profile_v1_bio").assertDoesNotExist()
        compose.onNodeWithTag("profile_settings").performClick()
        compose.onNodeWithTag("settings_user_name").assertTextEquals("qa_owner")
        compose.onNodeWithTag("settings_entry_bio").performClick()
        compose.onNodeWithTag("profile_display_name").performTextReplacement("QA unsaved")
        compose.runOnIdle { vm.uploadAvatar(byteArrayOf(1),"image/png") }
        assertEquals(0,repo.updates);assertEquals(0,repo.uploads)
        compose.onNodeWithTag("settings_back").performClick()
        assertNull(vm.uiState.value.pendingAvatar)
        compose.onNodeWithTag("settings_back").performClick()
        compose.onNodeWithTag("profile_v1_name").assertTextEquals("qa_owner")
        compose.onNodeWithTag("profile_settings").performClick()
        compose.onNodeWithTag("settings_entry_bio").performClick()
        compose.onNodeWithTag("profile_display_name").performTextReplacement("QA saved")
        compose.onNode(hasSetTextAction() and hasText("Tiểu sử")).performTextReplacement("QA saved bio\nSecond line")
        androidx.test.espresso.Espresso.closeSoftKeyboard()
        compose.onNodeWithText("Lưu thay đổi").performScrollTo().performClick()
        assertFalse(vm.uiState.value.profileSaved);assertEquals("",vm.uiState.value.authenticatedUser!!.user.displayName)
        compose.runOnIdle {repo.fail=false}
        compose.onNodeWithText("Lưu thay đổi").performClick()
        assertTrue(vm.uiState.value.profileSaved)
        compose.onNodeWithTag("settings_back").performClick()
        compose.onNodeWithTag("settings_back").performClick()
        compose.onNodeWithTag("profile_v1_name").assertTextEquals("QA saved")
        compose.onNodeWithTag("profile_v1_bio").assertTextEquals("QA saved bio\nSecond line")
        assertEquals(2,repo.updates)
    }
}
private class Ui13ProfileRepository:AuthRepository {
    var user=User(910013,"qa_owner@example.invalid","qa_owner","")
    var fail=true;var updates=0;var uploads=0
    override suspend fun restoreSession()=AuthResult(user,"ui13-controlled")
    override suspend fun login(email:String,password:String)=AuthResult(user,"ui13-controlled")
    override suspend fun register(email:String,password:String,displayName:String,username:String)=error("No registration")
    override suspend fun logout()=true
    override suspend fun currentUser()=user
    override suspend fun updateProfile(displayName:String?,bio:String?):User {
        updates++;if(fail) error("Synthetic QA failure")
        user=user.copy(displayName=displayName?:user.displayName,bio=bio?:user.bio);return user
    }
    override suspend fun uploadAvatar(imageBytes:ByteArray,contentType:String):User { uploads++;error("Not submitted") }
}
