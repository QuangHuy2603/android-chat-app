package vn.edu.hcmute.androidchat

import androidx.activity.ComponentActivity
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import vn.edu.hcmute.androidchat.feature.chat.ui.*
import vn.edu.hcmute.androidchat.feature.chat.model.*
import vn.edu.hcmute.androidchat.feature.settings.model.AppLanguage
import vn.edu.hcmute.androidchat.ui.theme.AndroidChatTheme

class Ui12InfoRenderTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    @Test fun mediaPreviewUsesOnlySuppliedRealMetadataAndRecalledAttachmentsAreExcluded() {
        val media=listOf(
            MessageUiModel("photo",1,"p",57,2,false,MessageType.IMAGE,"QA supplied image", "2026-11-18T10:00:00Z",mediaRef=10),
            MessageUiModel("file",2,"f",57,2,false,MessageType.FILE,"QA supplied document.pdf", "2026-11-18T10:00:00Z",mediaRef=11),
            MessageUiModel("recalled",3,"r",57,2,false,MessageType.IMAGE,"Recalled must not appear", "2026-11-18T10:00:00Z",mediaRef=12,isRecalled=true))
        compose.setContent { AndroidChatTheme(appLanguage=AppLanguage.VIETNAMESE) { ConversationInfoMediaSection(media) } }
        compose.onNodeWithText("QA supplied image").assertExists()
        compose.onNodeWithText("QA supplied document.pdf").assertExists()
        compose.onNodeWithText("Recalled must not appear").assertDoesNotExist()
        compose.onAllNodes(hasClickAction()).assertCountEquals(0)
    }

}
