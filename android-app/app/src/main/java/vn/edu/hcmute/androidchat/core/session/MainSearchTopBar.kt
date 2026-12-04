package vn.edu.hcmute.androidchat.core.session

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import vn.edu.hcmute.androidchat.R
import vn.edu.hcmute.androidchat.feature.search.ui.SearchEntry
import androidx.compose.ui.graphics.Color
import vn.edu.hcmute.androidchat.ui.theme.LightSearchBarBlue


@Composable
fun MainSearchTopBar(onSearch: () -> Unit, onCreateGroup: () -> Unit, onFriendRequests: () -> Unit, incomingRequestCount: Int = 0, onScanQr: (() -> Unit)? = null) {
    val dark = MaterialTheme.colorScheme.background.luminance() < .5f
    val ink = if(dark) MaterialTheme.colorScheme.onPrimaryContainer else Color.White
    var menuOpen by remember { mutableStateOf(false) }
    Surface(color = if(dark) MaterialTheme.colorScheme.primaryContainer else LightSearchBarBlue,
        modifier = Modifier.testTag("main_search_top_bar")) {
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SearchEntry(onClick = onSearch, modifier = Modifier.weight(1f).testTag("main_search_entry"), contentColor = ink)
            Box {
                IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(48.dp).testTag("main_plus")) {
                    BadgedBox(badge = { if (incomingRequestCount > 0) Badge { Text(incomingRequestCount.toString()) } }) {
                    Icon(Icons.Filled.Add, stringResource(R.string.main_new_action),
                        tint = ink)
                    }
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }, modifier = Modifier.testTag("main_plus_menu")) {
                    onScanQr?.let { scan ->
                        DropdownMenuItem(text = { Text(stringResource(R.string.qr_scan)) },
                            modifier = Modifier.testTag("main_scan_qr"), onClick = { menuOpen = false; scan() })
                    }
                    DropdownMenuItem(text = { Text(stringResource(R.string.chat_new_group)) },
                        modifier = Modifier.testTag("main_create_group"), onClick = { menuOpen = false; onCreateGroup() })
                    DropdownMenuItem(text = { Text(stringResource(R.string.ui09_friend_requests)) },
                        trailingIcon = { if (incomingRequestCount > 0) Badge { Text(incomingRequestCount.toString()) } },
                        modifier = Modifier.testTag("main_friend_requests"), onClick = { menuOpen = false; onFriendRequests() })
                }
            }
        }
    }
}
