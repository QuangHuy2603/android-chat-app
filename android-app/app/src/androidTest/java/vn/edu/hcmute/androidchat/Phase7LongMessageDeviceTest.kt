package vn.edu.hcmute.androidchat

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performScrollToNode
import org.junit.Rule
import org.junit.Test

/** Run explicitly on the QA account whose peer is named QA PC Peer; never runs audio/calls. */
class Phase7LongMessageDeviceTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    @Test
    fun longMessageIsEnteredWithoutImeTruncationAndSentThroughUi() {
        rule.waitUntil(25_000) {
            rule.onAllNodesWithText("QA PC Peer").fetchSemanticsNodes().isNotEmpty()
        }
        rule.onAllNodesWithText("QA PC Peer").onFirst()
            .performSemanticsAction(SemanticsActions.OnClick) { it() }
        rule.waitUntil(10_000) {
            rule.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().size == 1
        }
        val payload = "QA7-LONG-${System.currentTimeMillis()}-" + "0123456789abcdef".repeat(128)
        rule.onNode(hasSetTextAction()).performTextReplacement(payload)
        rule.onNodeWithText(payload).assertExists()
        rule.onNodeWithText("Gửi").performSemanticsAction(SemanticsActions.OnClick) { it() }
        rule.waitUntil(15_000) {
            rule.onNode(hasSetTextAction()).fetchSemanticsNode()
                    .config[androidx.compose.ui.semantics.SemanticsProperties.EditableText]
                    .text.isEmpty()
        }
        // The room may still be displaying older history; materialize the sent bubble.
        rule.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.ScrollToIndex))
            .performScrollToNode(hasText(payload))
        rule.onNodeWithText(payload).assertExists()
        val hash = java.security.MessageDigest.getInstance("SHA-256")
            .digest(payload.toByteArray()).joinToString("") { "%02x".format(it) }
        android.util.Log.i("Phase7QA", "LONG_SENT length=${payload.length} sha256=$hash")
    }
}
