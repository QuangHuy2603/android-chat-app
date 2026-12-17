package vn.edu.hcmute.androidchat.feature.settings.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import vn.edu.hcmute.androidchat.R
import vn.edu.hcmute.androidchat.feature.auth.model.User
import vn.edu.hcmute.androidchat.feature.contacts.ui.toContactsStringResource
import vn.edu.hcmute.androidchat.feature.contacts.viewmodel.*
import vn.edu.hcmute.androidchat.feature.settings.OtherProfileState

@Composable
fun OtherUserProfileScreen(
    state: OtherProfileState,
    baseUrl: String,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    connections: ContactsUiState = ContactsUiState(),
    onMessage: (User) -> Unit = {},
    onAddFriend: () -> Unit = {},
    onAccept: () -> Unit = {},
    onReject: () -> Unit = {},
    onCancelRequest: () -> Unit = {},
    onVoiceCall: (User) -> Unit = {},
    onVideoCall: (User) -> Unit = {},
    onBlock: (User) -> Unit = {},
    onUnblock: () -> Unit = {},
    onReloadConnections: () -> Unit = {},
    openingChat: Boolean = false,
    chatOpenError: String? = null
) {
    val relationship = connections.relationshipTo(state.peerId ?: 0)
    val blocked = relationship == ContactRelationship.BLOCKED
    val user = state.profile?.user ?: connections.blockedUsers.firstOrNull { it.id == state.peerId }
    var confirmBlock by remember(state.peerId) { mutableStateOf(false) }
    val canMessage = state.profile?.canMessage ?: true
    val busy = connections.isFriendRequestLoading || connections.isSendingFriendRequest ||
        connections.blockedUserInProgressId != null || connections.isLoadingConnections || openingChat
    Scaffold(modifier=Modifier.testTag("other_user_profile"),topBar={SettingsRouteTopBar(stringResource(R.string.ui15_profile),onBack,"other_profile_title")}) { insets ->
        Box(Modifier.fillMaxSize().padding(insets)) {
            when {
                state.loading -> CircularProgressIndicator(Modifier.align(Alignment.Center).testTag("other_profile_loading"))
                user == null || (state.failed && !blocked) -> Column(Modifier.align(Alignment.Center),horizontalAlignment=Alignment.CenterHorizontally) {
                    Text(stringResource(R.string.ui15_unavailable))
                    TextButton(onClick=onRetry) { Text(stringResource(R.string.ui14_retry)) }
                }
                else -> ProfileScreen(user,baseUrl,if(blocked) emptyMap() else state.profile?.fields.orEmpty(),hideEmptyFields=true,actions={
                    Column(Modifier.fillMaxWidth().padding(horizontal=20.dp).testTag("profile_actions"),
                        verticalArrangement=Arrangement.spacedBy(8.dp)) {
                        if(busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                        if(relationship==ContactRelationship.UNKNOWN) {
                            Text(stringResource(R.string.profile_relationship_unknown),style=MaterialTheme.typography.bodySmall)
                            TextButton(onClick=onReloadConnections,enabled=!busy) { Text(stringResource(R.string.contacts_retry_connections)) }
                        }
                        if(!blocked) {
                            Button(onClick={onMessage(user)},enabled=!busy && canMessage,modifier=Modifier.fillMaxWidth().testTag("profile_message")) { Text(stringResource(R.string.unified_open_chat)) }
                            if(!canMessage && relationship!=ContactRelationship.FRIEND) {
                                Text(stringResource(R.string.messages_friends_only),style=MaterialTheme.typography.bodySmall)
                            }
                            when(relationship) {
                                ContactRelationship.INCOMING -> Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(onClick=onAccept,enabled=!busy,modifier=Modifier.weight(1f).testTag("profile_accept")) { Text(stringResource(R.string.contacts_accept_request)) }
                                    OutlinedButton(onClick=onReject,enabled=!busy,modifier=Modifier.weight(1f).testTag("profile_reject")) { Text(stringResource(R.string.contacts_reject_request)) }
                                }
                                ContactRelationship.OUTGOING -> OutlinedButton(onClick=onCancelRequest,enabled=!busy,modifier=Modifier.fillMaxWidth().testTag("profile_cancel_request")) { Text(stringResource(R.string.contacts_cancel_request)) }
                                ContactRelationship.FRIEND -> {
                                    Text(stringResource(R.string.contacts_already_friends),style=MaterialTheme.typography.bodySmall)
                                    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(onClick={onVoiceCall(user)},enabled=!busy,modifier=Modifier.weight(1f).testTag("profile_voice_call")) { Text(stringResource(R.string.ui11_voice_call)) }
                                        OutlinedButton(onClick={onVideoCall(user)},enabled=!busy,modifier=Modifier.weight(1f).testTag("profile_video_call")) { Text(stringResource(R.string.ui11_video_call)) }
                                    }
                                }
                                else -> {
                                    OutlinedButton(onClick=onAddFriend,enabled=!busy && relationship==ContactRelationship.STRANGER && state.friendRequestAllowed,modifier=Modifier.fillMaxWidth().testTag("profile_add_friend")) { Text(stringResource(R.string.contacts_add_friend)) }
                                    if(!state.friendRequestAllowed) Text(stringResource(R.string.profile_request_unavailable),style=MaterialTheme.typography.bodySmall)
                                    Text(stringResource(R.string.calls_friends_only),style=MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                        TextButton(onClick={if(blocked) onUnblock() else confirmBlock=true},enabled=!busy,
                            modifier=Modifier.fillMaxWidth().testTag(if(blocked) "profile_unblock" else "profile_block")) {
                            Text(stringResource(if(blocked) R.string.contacts_unblock_user else R.string.contacts_block_user))
                        }
                        connections.errorMessage?.let { Text(stringResource(it.toContactsStringResource()),color=MaterialTheme.colorScheme.error) }
                        if(chatOpenError!=null) Text(stringResource(R.string.ui04_open_chat_error),color=MaterialTheme.colorScheme.error)
                    }
                })
            }
        }
    }
    if(confirmBlock && user!=null) AlertDialog(onDismissRequest={confirmBlock=false},
        title={Text(stringResource(R.string.contacts_block_user))},
        text={Text(stringResource(R.string.ui11_block_confirm,user.displayName))},
        confirmButton={TextButton(onClick={confirmBlock=false;onBlock(user)},enabled=!busy) { Text(stringResource(R.string.ui04_confirm)) }},
        dismissButton={TextButton(onClick={confirmBlock=false}) { Text(stringResource(R.string.ui04_cancel)) }})
}
