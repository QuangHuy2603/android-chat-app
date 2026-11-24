package vn.edu.hcmute.androidchat
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.runtime.*
import org.junit.Rule
import org.junit.Test
import org.junit.Assert.*
import vn.edu.hcmute.androidchat.feature.settings.*
import vn.edu.hcmute.androidchat.feature.settings.ui.*
import vn.edu.hcmute.androidchat.feature.settings.model.AppLanguage
import vn.edu.hcmute.androidchat.ui.theme.AndroidChatTheme
class Ui14PersonalInformationTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    @Test fun sevenFieldsPrivacyChoicesAndBackAreDraftOnly() {
        var state by mutableStateOf(PersonalInfoState(loading=false))
        var saves=0; var backs=0
        compose.setContent { AndroidChatTheme(appLanguage=AppLanguage.VIETNAMESE) {
            EditPersonalInformationScreen(state,{key,value -> state=state.copy(draft=state.draft+(key to value))},{saves++},{backs++})
        } }
        compose.onNodeWithTag("personal_info_save").assertDoesNotExist()
        compose.onNodeWithTag("personal_row_livingPlace").performClick()
        compose.onNodeWithTag("personal_livingPlace").performTextInput("QA synthetic city")
        assertEquals(0,saves)
        compose.onNodeWithTag("personal_field_audience").performClick()
        compose.onNodeWithText("Công khai").assertIsDisplayed()
        compose.onNodeWithText("Bạn bè").assertIsDisplayed()
        compose.onAllNodesWithText("Chỉ mình tôi").onLast().assertExists()
        compose.onNodeWithText("Bạn bè").performClick()
        assertEquals("FRIENDS",state.draft["livingPlace"]!!.visibility)
        assertEquals(0,saves)
        compose.onNodeWithTag("personal_occupation").assertDoesNotExist()
        compose.onNodeWithTag("personal_info_save").performClick()
        assertEquals(1,saves)
        compose.onNodeWithContentDescription("Quay lại").performClick();assertEquals(0,backs)
        compose.onNodeWithTag("personal_information_list").assertIsDisplayed()
        compose.onNodeWithContentDescription("Quay lại").performClick();assertEquals(1,backs)
    }
    @Test fun fontScale13DarkFormKeepsFieldsAndSaveAccessible() {
        compose.setContent {
            val density=androidx.compose.ui.platform.LocalDensity.current.density
            CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(density,1.3f)) {
                AndroidChatTheme(darkTheme=true,appLanguage=AppLanguage.VIETNAMESE) {
                    EditPersonalInformationScreen(PersonalInfoState(loading=false),{_,_->},{},{})
                }
            }
        }
        listOf("personal_row_livingPlace","personal_row_hometown","personal_row_birthDate","personal_row_workplace","personal_row_occupation").forEach {
            compose.onNodeWithTag(it).performScrollTo().assertIsDisplayed()
        }
        compose.onNodeWithText("Tình trạng quan hệ").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Giới tính").performScrollTo().assertIsDisplayed()
    }
}
