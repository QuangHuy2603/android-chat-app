package vn.edu.hcmute.androidchat

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.*
import org.junit.Assert.*
import vn.edu.hcmute.androidchat.feature.auth.data.*
import vn.edu.hcmute.androidchat.feature.auth.session.AuthTokenProvider
import vn.edu.hcmute.androidchat.feature.chat.data.*
import vn.edu.hcmute.androidchat.feature.chat.viewmodel.DirectInfoViewModel
import vn.edu.hcmute.androidchat.feature.groups.model.*
import vn.edu.hcmute.androidchat.feature.groups.ui.GroupInfoScreen
import vn.edu.hcmute.androidchat.feature.groups.viewmodel.GroupMembersUiState
import vn.edu.hcmute.androidchat.feature.settings.model.AppLanguage
import vn.edu.hcmute.androidchat.ui.theme.AndroidChatTheme

class GroupVisibilityRenderTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private class Store : DirectConversationStore {
        private val items = mutableMapOf<Pair<Long, Long>, DirectConversationSettings>()
        override fun get(owner: Long, id: Long) = items[owner to id] ?: DirectConversationSettings()
        override fun set(owner: Long, id: Long, value: DirectConversationSettings) { items[owner to id] = value }
    }
    private val tokens = object : AuthTokenProvider {
        override suspend fun accessToken() = "test"
        override suspend fun refreshAfterUnauthorized() = "test"
    }

    @Test fun groupHideDialogWorksForMemberInVietnameseEnglishLightAndDark() {
        val store = Store()
        val requests = mutableListOf<String>()
        val http = object : AuthHttpTransport {
            override suspend fun execute(method: String, path: String, body: String?, bearerToken: String?): AuthHttpResponse {
                requests += "$method $path"
                return AuthHttpResponse(200, "{\"verified\":true}")
            }
        }
        val vm = DirectInfoViewModel("test", tokens, http, OkHttpChatApiService(), store)
        vm.openVisibility(20, 65)
        var language by mutableStateOf(AppLanguage.VIETNAMESE)
        var dark by mutableStateOf(false)
        compose.setContent { AndroidChatTheme(darkTheme = dark, appLanguage = language) {
            GroupInfoScreen("QA group", GroupMembersUiState(conversationId = 65, currentUserId = 20,
                members = listOf(GroupMemberUiModel(10, "Owner", GroupRole.OWNER), GroupMemberUiModel(20, "Member"))),
                emptyList(), {}, {}, {}, {}, {}, notificationSettings = vm.state.collectAsState().value.settings,
                onNotificationChange = { value -> vm.updateSettings { value } }, visibilityViewModel = vm)
        } }
        for (lang in listOf(AppLanguage.VIETNAMESE, AppLanguage.ENGLISH)) for (isDark in listOf(false, true)) {
            compose.runOnIdle { language = lang; dark = isDark }
            for (tag in listOf("board", "classify", "translate", "link")) compose.onNodeWithTag("group_info_$tag").assertDoesNotExist()
            compose.onNodeWithTag("group_info_hide").performScrollTo().assertIsOff().performClick()
            compose.onNodeWithTag("group_info_password").performTextInput("test-password")
            compose.onNodeWithTag("group_info_hide_confirm").performClick()
            compose.waitForIdle()
            compose.onNodeWithTag("group_info_hide").assertIsOn().performClick().assertIsOff()
            compose.runOnIdle { assertFalse(store.get(10, 65).hidden) }
        }
        compose.runOnIdle { assertEquals(List(4) { "POST /auth/verify-password" }, requests) }
    }

    @Test fun preferencesSurviveNewStoreAndRemainIsolatedFromOtherAccount() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val owner = 900000001L
        val other = 900000002L
        val id = 900000065L
        val prefs = context.getSharedPreferences("direct_conversation_settings", Context.MODE_PRIVATE)
        try {
            DirectConversationPreferences(context).set(owner, id, DirectConversationSettings(hidden = true))
            val restored = DirectConversationPreferences(context)
            assertTrue(restored.get(owner, id).hidden)
            assertFalse(restored.get(other, id).hidden)
            assertFalse(restored.get(owner, id + 1).hidden)
            restored.set(owner, id, restored.get(owner, id).copy(hidden = false))
            assertFalse(DirectConversationPreferences(context).get(owner, id).hidden)
        } finally {
            val edit = prefs.edit()
            listOf("alias", "mute", "calls", "hidden", "deleted").forEach { edit.remove("$owner:$id:$it") }
            edit.commit()
        }
    }
}
