package vn.edu.hcmute.androidchat

import androidx.activity.ComponentActivity
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import vn.edu.hcmute.androidchat.feature.auth.model.User
import vn.edu.hcmute.androidchat.feature.chat.data.DirectConversationSettings
import vn.edu.hcmute.androidchat.feature.groups.model.GroupMemberUiModel
import vn.edu.hcmute.androidchat.feature.groups.model.GroupRole
import vn.edu.hcmute.androidchat.feature.groups.ui.GroupInfoScreen
import vn.edu.hcmute.androidchat.feature.groups.viewmodel.GroupMembersUiState
import vn.edu.hcmute.androidchat.feature.settings.*
import vn.edu.hcmute.androidchat.feature.settings.model.AppLanguage
import vn.edu.hcmute.androidchat.feature.settings.ui.*
import vn.edu.hcmute.androidchat.ui.theme.AndroidChatTheme

class QrProfileNotificationRenderTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun chosenImageDecodesThroughContentResolverAndMalformedImageIsRejected() {
        val context = compose.activity
        val file = java.io.File(context.cacheDir, "qa-profile-qr.png")
        val bitmap = profileQrBitmap(104)
        try {
            file.outputStream().use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
            assertEquals("androidchat://profile/104", vn.edu.hcmute.androidchat.feature.settings.qr.decodeQrImage(
                context.contentResolver, android.net.Uri.fromFile(file)))
            file.writeText("not an image")
            assertNull(vn.edu.hcmute.androidchat.feature.settings.qr.decodeQrImage(context.contentResolver, android.net.Uri.fromFile(file)))
        } finally { bitmap.recycle(); file.delete() }
    }

    @Test fun profileQrShowsActionsInsteadOfTechnicalPayload() {
        var scans = 0
        compose.setContent { AndroidChatTheme(appLanguage = AppLanguage.VIETNAMESE) {
            MyQrScreen(User(104, null, "qa", "QA"), "", ProfileToolsState(), {}, {}, { scans++ })
        } }
        compose.onNodeWithText("androidchat://profile/104").assertDoesNotExist()
        compose.onNodeWithTag("qr_copy").assertExists()
        compose.onNodeWithTag("qr_share").assertExists()
        compose.onNodeWithTag("qr_scan").performScrollTo().performClick()
        assertEquals(1, scans)
    }

    @Test fun personalInformationShowsAudienceForEachField() {
        compose.setContent { AndroidChatTheme(appLanguage = AppLanguage.VIETNAMESE) {
            EditPersonalInformationScreen(PersonalInfoState(loading = false,
                saved = mapOf("livingPlace" to PersonalField("QA city", "FRIENDS"))), { _, _ -> }, {}, {})
        } }
        compose.onNodeWithTag("personal_visibility_livingPlace", useUnmergedTree = true).assertTextEquals("Bạn bè")
        compose.onNodeWithTag("personal_visibility_hometown", useUnmergedTree = true).assertTextEquals("Chỉ mình tôi")
    }

    @Test fun groupMemberCanConfigureMessageAndCallAlertsIndependently() {
        var settings by mutableStateOf(DirectConversationSettings())
        compose.setContent { AndroidChatTheme(appLanguage = AppLanguage.VIETNAMESE) {
            GroupInfoScreen("QA group", GroupMembersUiState(conversationId = 65, currentUserId = 20,
                members = listOf(GroupMemberUiModel(10, "Owner", GroupRole.OWNER), GroupMemberUiModel(20, "QA"))),
                emptyList(), {}, {}, {}, {}, {}, notificationSettings = settings, onNotificationChange = { settings = it })
        } }
        compose.onNodeWithTag("group_info_mute").performScrollTo().assertIsEnabled().performClick()
        compose.onNodeWithTag("group_mute_HOUR").performScrollTo().performClick()
        compose.runOnIdle {
            assertFalse(settings.messagesEnabled())
            assertTrue(settings.callsEnabled())
        }
        compose.onNodeWithTag("group_call_alerts").performScrollTo().performClick()
        compose.runOnIdle { assertFalse(settings.callsEnabled()) }
    }
}
