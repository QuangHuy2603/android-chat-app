package vn.edu.hcmute.androidchat.core.session

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import vn.edu.hcmute.androidchat.R

enum class MainTab { CHATS, CONTACTS, PROFILE }

@Composable
fun MainTabScaffold(selected: MainTab?, onSelect: (MainTab) -> Unit,
    onSearch: () -> Unit, onCreateGroup: () -> Unit, onFriendRequests: () -> Unit, profileTopBar: (@Composable () -> Unit)? = null, incomingRequestCount: Int = 0, onScanQr: (() -> Unit)? = null, content: @Composable () -> Unit) {
    val imeOpen = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    Scaffold(contentWindowInsets = WindowInsets(0.dp), topBar = {
        if(selected == MainTab.PROFILE) profileTopBar?.invoke()
        else if(selected != null) MainSearchTopBar(onSearch, onCreateGroup, onFriendRequests, incomingRequestCount, onScanQr)
    }, bottomBar = {
        if (selected != null && !imeOpen) NavigationBar(modifier = Modifier.testTag("main_bottom_nav")) {
            MainTab.entries.forEach { tab ->
                val label = stringResource(when(tab) {
                    MainTab.CHATS -> R.string.nav_chats; MainTab.CONTACTS -> R.string.nav_contacts
                    MainTab.PROFILE -> R.string.nav_profile
                })
                NavigationBarItem(selected = selected == tab, onClick = { if (selected != tab) onSelect(tab) },
                    modifier = Modifier.testTag("main_tab_${tab.name}"), icon = {
                        BadgedBox(badge = { if (tab == MainTab.CONTACTS && incomingRequestCount > 0) Badge { Text(incomingRequestCount.toString()) } }) {
                        Icon(when(tab) { MainTab.CHATS -> Icons.Filled.ChatBubble; MainTab.CONTACTS -> Icons.Outlined.People
                            MainTab.PROFILE -> Icons.Outlined.Person }, contentDescription = null)
                        }
                    }, label = { Text(label, maxLines = 1) })
            }
        }
    }) { insets ->
        Box(Modifier.fillMaxSize().padding(insets).consumeWindowInsets(insets)) { content() }
    }
}
