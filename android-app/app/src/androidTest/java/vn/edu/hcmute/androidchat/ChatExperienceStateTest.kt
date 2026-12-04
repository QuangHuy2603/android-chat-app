package vn.edu.hcmute.androidchat

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import vn.edu.hcmute.androidchat.feature.auth.model.User
import vn.edu.hcmute.androidchat.feature.chat.data.DirectConversationPreferences
import vn.edu.hcmute.androidchat.feature.chat.data.DirectConversationSettings
import vn.edu.hcmute.androidchat.feature.settings.ui.ProfileScreen
import vn.edu.hcmute.androidchat.ui.theme.AndroidChatTheme

class ChatExperienceStateTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun emptyPeerProfileExplainsMissingDetails() {
        compose.setContent {
            AndroidChatTheme { ProfileScreen(User(42, null, "qa_peer", "QA peer"), hideEmptyFields = true) }
        }
        compose.onNodeWithTag("profile_empty_details").assertIsDisplayed()
        compose.onNodeWithTag("profile_v1_avatar").assertIsDisplayed()
    }

    @Test fun preferenceWritesNotifyAllInstancesWithoutWeakListeners() {
        val first = DirectConversationPreferences(compose.activity)
        val second = DirectConversationPreferences(compose.activity)
        val owner = 9_900_001L
        val conversation = 9_900_062L
        val before = second.revisions.value
        try {
            first.set(owner, conversation, DirectConversationSettings(alias = "QA nickname"))
            assertTrue(second.revisions.value > before)
            assertEquals("QA nickname", second.get(owner, conversation).alias)
            assertEquals("", second.get(owner + 1, conversation).alias)
        } finally {
            first.set(owner, conversation, DirectConversationSettings())
        }
    }
}
