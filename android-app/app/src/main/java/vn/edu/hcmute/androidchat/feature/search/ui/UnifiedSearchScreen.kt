package vn.edu.hcmute.androidchat.feature.search.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import vn.edu.hcmute.androidchat.R
import vn.edu.hcmute.androidchat.feature.auth.model.User
import vn.edu.hcmute.androidchat.feature.auth.ui.UserAvatar
import vn.edu.hcmute.androidchat.feature.chat.model.ConversationUiModel
import vn.edu.hcmute.androidchat.feature.chat.model.MessageUiModel
import vn.edu.hcmute.androidchat.feature.contacts.ui.toContactsStringResource
import vn.edu.hcmute.androidchat.feature.contacts.viewmodel.ContactsViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UnifiedSearchScreen(
    viewModel: ContactsViewModel,
    conversations: List<ConversationUiModel>,
    onQueryChanged: (String) -> Unit,
    onBack: () -> Unit,
    onConversationClick: (ConversationUiModel) -> Unit,
    onFriendClick: (User) -> Unit,
    avatarBaseUrl: String,
    openingChat: Boolean = false,
    chatOpenError: String? = null,
    messageResults: List<MessageUiModel> = emptyList(),
    onSubmitSearch: () -> Unit = {},
    onMessageClick: (MessageUiModel) -> Unit = {},
    onProfileClick: ((User) -> Unit)? = null
) {
    val state by viewModel.uiState.collectAsState()
    val contentScroll = rememberLazyListState()
    var previousQuery by rememberSaveable { mutableStateOf(state.query) }
    LaunchedEffect(state.query, state.isLoadingRecent) {
        if (state.query.isBlank() || previousQuery != state.query) {
            contentScroll.scrollToItem(0)
            previousQuery = state.query
        }
    }
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var active by remember { mutableStateOf(lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) }
    var selectedUser by remember { mutableStateOf<User?>(null) }
    LaunchedEffect(Unit) { focus.requestFocus(); keyboard?.show(); viewModel.loadConnections() }
    DisposableEffect(lifecycle, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            when(event) {
                Lifecycle.Event.ON_RESUME -> { active = true; viewModel.loadConnections() }
                Lifecycle.Event.ON_STOP -> active = false
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer); viewModel.cancelSearchSelection() }
    }
    // Refresh public metadata on entry/clear/resume and bound its lifetime while visible.
    LaunchedEffect(active, state.query.isBlank()) {
        if (active && state.query.isBlank()) while (isActive) { viewModel.loadRecentContacts(); delay(120_000) }
    }
    val back = { focusManager.clearFocus(); keyboard?.hide(); onBack() }
    val select: (User) -> Unit = { user ->
        viewModel.visitSearchedUser(user) { fresh ->
            if (viewModel.uiState.value.friends.any { it.id == fresh.id }) onFriendClick(fresh)
            else { focusManager.clearFocus(); keyboard?.hide(); if(onProfileClick!=null) onProfileClick(fresh) else selectedUser = fresh }
        }
    }
    Scaffold(
        modifier = Modifier.fillMaxSize().testTag("unified_search_screen"),
        topBar = {
            Surface(color = MaterialTheme.colorScheme.surface) {
                Row(Modifier.fillMaxWidth().statusBarsPadding().padding(end = 12.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = back, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.chat_back))
                    }
                    OutlinedTextField(value = state.query, onValueChange = onQueryChanged,
                        modifier = Modifier.weight(1f).focusRequester(focus).testTag("unified_search_field"),
                        placeholder = { Text(stringResource(R.string.chat_search_hint)) }, singleLine = true,
                        shape = MaterialTheme.shapes.large,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { if (state.query.trim().length >= 2) onSubmitSearch(); keyboard?.hide() }),
                        trailingIcon = if (state.query.isNotEmpty()) {{
                            IconButton(onClick = { onQueryChanged("") }, modifier = Modifier.size(48.dp)) {
                                Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.unified_clear))
                            }
                        }} else null)
                }
            }
        }
    ) { inner ->
        LazyColumn(Modifier.fillMaxSize().padding(inner).consumeWindowInsets(inner).imePadding().testTag("unified_search_content"),
            state = contentScroll,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (state.recentSaveFailed) item { Text(stringResource(R.string.unified_recent_save_error), color = MaterialTheme.colorScheme.error) }
            if (state.isSelectingUser || openingChat) item { CircularProgressIndicator(Modifier.size(28.dp)) }
            state.errorMessage?.let { error -> item { Text(stringResource(error.toContactsStringResource()), color = MaterialTheme.colorScheme.error) } }
            if (chatOpenError != null) item { Text(stringResource(R.string.ui04_open_chat_error), color = MaterialTheme.colorScheme.error) }
            if (state.query.isBlank()) {
                item { Text(stringResource(R.string.unified_recent_title), style = MaterialTheme.typography.titleMedium) }
                if (state.isLoadingRecent) item { CircularProgressIndicator(Modifier.size(28.dp)) }
                else if (state.recentLoadError) item {
                    Text(stringResource(R.string.ui04_search_error), color = MaterialTheme.colorScheme.error)
                    TextButton(onClick = viewModel::loadRecentContacts) { Text(stringResource(R.string.ui04_retry)) }
                } else if (state.recentContacts.isEmpty()) item { Text(stringResource(R.string.unified_recent_empty), color = MaterialTheme.colorScheme.onSurfaceVariant) }
                else item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.testTag("recent_contacts_row")) {
                        items(state.recentContacts, key = User::id) { user ->
                            Column(Modifier.width(80.dp).clickable(enabled = !state.isSelectingUser && !openingChat) { select(user) }
                                .padding(vertical = 8.dp).testTag("recent_contact_${user.id}"), horizontalAlignment = Alignment.CenterHorizontally) {
                                UserAvatar(user.avatarUrl, user.displayName.ifBlank { user.username }, avatarBaseUrl, size = 56.dp)
                                Spacer(Modifier.height(6.dp))
                                Text(user.displayName.ifBlank { user.username }, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            } else if (state.query.trim().length < 2) {
                item { Text(stringResource(R.string.unified_short_query), color = MaterialTheme.colorScheme.onSurfaceVariant) }
            } else {
                if (state.isLoading || !state.hasSearched) item { CircularProgressIndicator(Modifier.size(28.dp)) }
                if (conversations.isNotEmpty()) {
                    item { Text(stringResource(R.string.ui04_conversations), style = MaterialTheme.typography.titleMedium) }
                    items(conversations, key = { "conversation-${it.id}" }) { conversation ->
                        Column(Modifier.fillMaxWidth().clickable { onConversationClick(conversation) }.padding(vertical = 10.dp)
                            .testTag("conversation_result_${conversation.id}")) {
                            Text(conversation.title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            conversation.lastMessagePreview?.let { Text(it, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        }
                    }
                }
                if (state.users.isNotEmpty()) {
                    item { Text(stringResource(R.string.ui04_people), style = MaterialTheme.typography.titleMedium) }
                    items(state.users, key = { "user-${it.id}" }) { user ->
                        Row(Modifier.fillMaxWidth().clickable(enabled = !state.isSelectingUser && !openingChat) { select(user) }
                            .padding(vertical = 10.dp).testTag("user_result_${user.id}"),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            UserAvatar(user.avatarUrl, user.displayName.ifBlank { user.username }, avatarBaseUrl, size = 44.dp)
                            Column(Modifier.weight(1f)) {
                                Text(user.displayName.ifBlank { user.username }, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("@${user.username}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    if (state.hasMore) item { TextButton(onClick = viewModel::loadNextPage, enabled = !state.isLoading) { Text(stringResource(R.string.contacts_load_more)) } }
                }
                if (messageResults.isNotEmpty()) {
                    item { Text(stringResource(R.string.ui04_message_matches, messageResults.size), style = MaterialTheme.typography.titleMedium) }
                    items(messageResults, key = { "message-${it.localId}" }) { message ->
                        Column(Modifier.fillMaxWidth().clickable { onMessageClick(message) }.padding(vertical = 12.dp)) {
                            Text(vn.edu.hcmute.androidchat.feature.chat.model.ChatMessageFormatter.preview(message.type, message.content, message.metadataJson), maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(vn.edu.hcmute.androidchat.feature.chat.ui.ChatTimeFormatter.formatSearchTime(message.createdAt), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                if (state.hasSearched && !state.isLoading && state.errorMessage == null && state.users.isEmpty() && conversations.isEmpty() && messageResults.isEmpty()) {
                    item { Text(stringResource(R.string.ui04_search_empty), color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
                if (state.errorMessage != null) item { TextButton(onClick = viewModel::searchUsers) { Text(stringResource(R.string.ui04_retry)) } }
            }
        }
    }
    selectedUser?.let { selected ->
        val incoming = state.incomingRequests.firstOrNull { it.sender.id == selected.id }
        val outgoing = state.outgoingRequests.firstOrNull { it.recipient.id == selected.id }
        val friend = state.friends.any { it.id == selected.id }
        val blocked = state.blockedUsers.any { it.id == selected.id }
        val enabled = state.hasLoadedConnections && !state.isFriendRequestLoading && !state.isSendingFriendRequest && state.blockedUserInProgressId == null
        ModalBottomSheet(onDismissRequest = { selectedUser = null }) {
            Column(Modifier.fillMaxWidth().padding(24.dp).testTag("search_user_details"), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.unified_public_profile), style = MaterialTheme.typography.titleMedium)
                UserAvatar(selected.avatarUrl, selected.displayName.ifBlank { selected.username }, avatarBaseUrl, size = 56.dp)
                Text(selected.displayName.ifBlank { selected.username }, style = MaterialTheme.typography.titleLarge)
                Text("@${selected.username}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (state.isLoadingConnections) CircularProgressIndicator(Modifier.size(24.dp))
                state.connectionsLoadErrorMessage?.let { error ->
                    Text(stringResource(error.toContactsStringResource()), color = MaterialTheme.colorScheme.error)
                    TextButton(onClick = viewModel::loadConnections) { Text(stringResource(R.string.contacts_retry_connections)) }
                }
                when {
                    blocked -> TextButton(onClick = { viewModel.unblockUser(selected.id); selectedUser = null }, enabled = enabled) { Text(stringResource(R.string.contacts_unblock_user)) }
                    friend -> TextButton(onClick = { selectedUser = null; onFriendClick(selected) }, enabled = enabled) { Text(stringResource(R.string.unified_open_chat)) }
                    incoming != null -> Row {
                        TextButton(onClick = { viewModel.acceptRequest(incoming.id) }, enabled = enabled) { Text(stringResource(R.string.contacts_accept_request)) }
                        TextButton(onClick = { viewModel.rejectRequest(incoming.id) }, enabled = enabled) { Text(stringResource(R.string.contacts_reject_request)) }
                    }
                    outgoing != null -> TextButton(onClick = { viewModel.cancelRequest(outgoing.id) }, enabled = enabled) { Text(stringResource(R.string.contacts_cancel_request)) }
                    else -> TextButton(onClick = { viewModel.sendFriendRequest(selected.id) }, enabled = enabled) { Text(stringResource(R.string.contacts_add_friend)) }
                }
                if (!blocked) TextButton(onClick = { viewModel.blockUser(selected); selectedUser = null }, enabled = enabled) { Text(stringResource(R.string.contacts_block_user)) }
                state.errorMessage?.let { error -> Text(stringResource(error.toContactsStringResource()), color = MaterialTheme.colorScheme.error) }
            }
        }
    }
}
