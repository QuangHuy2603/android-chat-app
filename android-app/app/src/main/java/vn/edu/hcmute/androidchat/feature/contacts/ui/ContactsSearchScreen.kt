package vn.edu.hcmute.androidchat.feature.contacts.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.material3.FilterChip
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import vn.edu.hcmute.androidchat.feature.contacts.model.orderedFriends
import vn.edu.hcmute.androidchat.feature.auth.ui.UserAvatar
import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException
import vn.edu.hcmute.androidchat.R
import vn.edu.hcmute.androidchat.feature.auth.model.User
import vn.edu.hcmute.androidchat.feature.contacts.model.FriendRequest
import vn.edu.hcmute.androidchat.feature.contacts.viewmodel.ContactsUiState
import vn.edu.hcmute.androidchat.feature.contacts.viewmodel.ContactsViewModel
import vn.edu.hcmute.androidchat.feature.contacts.sync.ContactPhoneNumberReader

enum class ContactsSection { FRIENDS, REQUESTS, PRIVACY }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContactsSearchScreen(
    viewModel: ContactsViewModel,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
    onFriendClick: (User) -> Unit = {},
    onProfileClick: ((User) -> Unit)? = null,
    onVoiceCall: (User) -> Unit = {},
    onVideoCall: (User) -> Unit = {},
    initialSection: ContactsSection = ContactsSection.FRIENDS,
    avatarBaseUrl: String = "",
    openingChat: Boolean = false,
    chatOpenError: String? = null,
    showBack: Boolean = true,
    presenceByUserId: Map<Long, Pair<Boolean, String?>> = emptyMap()
) {
    val state by viewModel.uiState.collectAsState()
    val section = initialSection
    val presenceNow = vn.edu.hcmute.androidchat.feature.chat.ui.rememberPresenceTime()
    var revealedFriend by remember { mutableStateOf<Long?>(null) }
    var pendingBlock by remember { mutableStateOf<User?>(null) }
    var pendingUnfriend by remember { mutableStateOf<User?>(null) }
    LaunchedEffect(viewModel) {
        viewModel.loadConnections()
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) viewModel.loadConnections()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Scaffold(
        modifier = modifier.fillMaxSize().testTag(when(section) {
            ContactsSection.FRIENDS -> "contacts_friends_only"
            ContactsSection.REQUESTS -> "friend_requests_screen"
            ContactsSection.PRIVACY -> "privacy_screen"
        }),
        topBar = {
            if (showBack) TopAppBar(
                title = { Text(stringResource(when(section) {
                    ContactsSection.FRIENDS -> R.string.contacts_search_title
                    ContactsSection.REQUESTS -> R.string.ui09_friend_requests
                    ContactsSection.PRIVACY -> R.string.ui04_privacy
                })) },
                navigationIcon = {
                    if (showBack) TextButton(onClick = onBackClick) { Text(stringResource(R.string.chat_back)) }
                }
            )
        }
    ) { insets ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(insets).imePadding().testTag("contacts_content"),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (section == ContactsSection.FRIENDS) {
                if (state.hasLoadedConnections && state.friends.isEmpty()) {
                    item {
                        Text(stringResource(R.string.contacts_no_friends), modifier = Modifier.testTag("contacts_empty"))
                    }
                }
                items(orderedFriends(state.friends), key = { "friend-${it.id}" }) { user ->
                    FriendActionRow(user, avatarBaseUrl,
                        revealed = revealedFriend == user.id, onReveal = { revealedFriend = if(it) user.id else null },
                        onVoice = { onVoiceCall(user) }, onVideo = { onVideoCall(user) },
                        enabled = !openingChat && state.unfriendInProgressId == null && state.blockedUserInProgressId == null,
                        onOpen = { onFriendClick(user) }, onUnfriend = { pendingUnfriend = user },
                        onBlock = { pendingBlock = user }, presence = presenceByUserId[user.id], now = presenceNow)
                }
            }
            if (openingChat) item { CircularProgressIndicator(modifier = Modifier.padding(8.dp)) }
            if (chatOpenError != null) item { Text(stringResource(R.string.ui04_open_chat_error), color = MaterialTheme.colorScheme.error) }
            state.errorMessage?.let { error ->
                item {
                    Text(
                        text = stringResource(error.toContactsStringResource()),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
            state.connectionsLoadErrorMessage?.let { error ->
                item {
                    Text(text = stringResource(error.toContactsStringResource()), color = MaterialTheme.colorScheme.error)
                    TextButton(onClick = viewModel::loadConnections) {
                        Text(stringResource(R.string.contacts_retry_connections))
                    }
                }
            }


            if (
                state.isLoading || state.isLoadingConnections || state.isSyncingPhoneContacts ||
                state.isUpdatingPhoneDiscovery || state.isRequestingPhoneVerification || state.isVerifyingPhone || state.isFriendRequestLoading ||
                state.isSendingFriendRequest || state.unfriendInProgressId != null || state.blockedUserInProgressId != null
            ) {
                item {
                    CircularProgressIndicator(modifier = Modifier.padding(vertical = 8.dp))
                }
            }

            if (section == ContactsSection.PRIVACY) {
            item { HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp)) }
            item { SectionTitle(stringResource(R.string.contacts_phone_discovery_title)) }
            val discovery = state.phoneDiscovery
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(stringResource(R.string.contacts_phone_discovery_label))
                        Text(
                            text = stringResource(
                                if (discovery?.phoneVerified == true) {
                                    R.string.contacts_phone_verified
                                } else {
                                    R.string.contacts_phone_not_verified
                                }
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = discovery?.discoverable == true,
                        modifier = Modifier.testTag("privacy_discoverability"),
                        onCheckedChange = viewModel::setPhoneDiscoverable,
                        enabled = discovery?.phoneVerified == true && !state.isUpdatingPhoneDiscovery
                    )
                }
            }
            item {
                Text(
                    text = stringResource(R.string.contacts_phone_discovery_explanation),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (discovery?.phoneVerified != true) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = state.verificationPhone,
                            onValueChange = viewModel::onVerificationPhoneChanged,
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text(stringResource(R.string.contacts_verification_phone_hint)) },
                            singleLine = true,
                            enabled = !state.isRequestingPhoneVerification && !state.isVerifyingPhone,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone)
                        )
                        OutlinedButton(
                            onClick = viewModel::requestPhoneVerification,
                            enabled = !state.isRequestingPhoneVerification && !state.isVerifyingPhone,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                stringResource(
                                    if (state.isRequestingPhoneVerification) R.string.contacts_requesting_phone_code
                                    else R.string.contacts_request_phone_code
                                )
                            )
                        }
                        if (state.phoneVerificationDemoMode) Text(stringResource(R.string.phone_demo_hint), style = MaterialTheme.typography.bodySmall)
                        else state.developmentPhoneVerificationCode?.let { code ->
                            Text(
                                stringResource(R.string.contacts_development_phone_code, code),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.tertiary
                            )
                        }
                        if (state.phoneVerificationCodeRequested) {
                            OutlinedTextField(
                                value = state.verificationCode,
                                onValueChange = viewModel::onVerificationCodeChanged,
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text(stringResource(R.string.contacts_verification_code_hint)) },
                                singleLine = true,
                                enabled = !state.isRequestingPhoneVerification && !state.isVerifyingPhone,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword)
                            )
                            Button(
                                onClick = viewModel::verifyPhone,
                                enabled = state.verificationCode.length == 6 &&
                                    !state.isRequestingPhoneVerification && !state.isVerifyingPhone,
                                modifier = Modifier.fillMaxWidth()
                            ) { Text(stringResource(R.string.contacts_verify_phone_action)) }
                        }
                    }
                }
            }
            item { PhoneContactsSyncSection(viewModel,onProfileClick,avatarBaseUrl) }

            }
            if (section == ContactsSection.REQUESTS) {
            item { HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp)) }
            item { SectionTitle(stringResource(R.string.contacts_incoming_requests)) }
            if (state.hasLoadedConnections && state.incomingRequests.isEmpty()) {
                item { Text(stringResource(R.string.contacts_no_incoming_requests)) }
            }
            items(state.incomingRequests, key = { "incoming-${it.id}" }) { request ->
                FriendRequestRow(
                    user = request.sender,
                    avatarBaseUrl = avatarBaseUrl, onProfileClick = onProfileClick,
                    createdAt = request.createdAt,
                    actionLabel = stringResource(R.string.contacts_accept_request),
                    secondaryActionLabel = stringResource(R.string.contacts_reject_request),
                    actionsEnabled = !state.isFriendRequestLoading,
                    onAction = { viewModel.acceptRequest(request.id) },
                    onSecondaryAction = { viewModel.rejectRequest(request.id) }
                )
            }

            item { SectionTitle(stringResource(R.string.contacts_outgoing_requests)) }
            if (state.hasLoadedConnections && state.outgoingRequests.isEmpty()) {
                item { Text(stringResource(R.string.contacts_no_outgoing_requests)) }
            }
            items(state.outgoingRequests, key = { "outgoing-${it.id}" }) { request ->
                FriendRequestRow(
                    user = request.recipient,
                    avatarBaseUrl = avatarBaseUrl, onProfileClick = onProfileClick,
                    createdAt = request.createdAt,
                    actionLabel = stringResource(R.string.contacts_cancel_request),
                    actionsEnabled = !state.isFriendRequestLoading,
                    onAction = { viewModel.cancelRequest(request.id) }
                )
            }

            }
            if (section == ContactsSection.PRIVACY) {
            item { SectionTitle(stringResource(R.string.contacts_blocked_users)) }
            if (state.hasLoadedConnections && state.blockedUsers.isEmpty()) {
                item { Text(stringResource(R.string.contacts_no_blocked_users)) }
            }
            items(state.blockedUsers, key = { "blocked-${it.id}" }) { user ->
                UserRow(
                    user = user,
                    secondaryActionLabel = stringResource(R.string.contacts_unblock_user),
                    secondaryActionEnabled = state.blockedUserInProgressId == null,
                    onSecondaryAction = { viewModel.unblockUser(user.id) }
                )
            }
            }
            item { Spacer(Modifier.height(8.dp)) }
        }
    }

    pendingBlock?.let { user ->
        AlertDialog(onDismissRequest = { pendingBlock = null },
            title = { Text(stringResource(R.string.contacts_block_user)) },
            text = { Text(stringResource(R.string.ui11_block_confirm, user.displayName.ifBlank { user.username })) },
            confirmButton = { TextButton(onClick = { pendingBlock = null; revealedFriend = null; viewModel.blockUser(user) }) { Text(stringResource(R.string.ui04_confirm)) } },
            dismissButton = { TextButton(onClick = { pendingBlock = null }) { Text(stringResource(R.string.ui04_cancel)) } })
    }
    pendingUnfriend?.let { user ->
        AlertDialog(onDismissRequest = { pendingUnfriend = null },
            title = { Text(stringResource(R.string.ui04_unfriend)) },
            text = { Text(stringResource(R.string.ui04_unfriend_confirm, user.displayName.ifBlank { user.username })) },
            confirmButton = { TextButton(onClick = { pendingUnfriend = null; viewModel.unfriend(user.id) }) { Text(stringResource(R.string.ui04_confirm)) } },
            dismissButton = { TextButton(onClick = { pendingUnfriend = null }) { Text(stringResource(R.string.ui04_cancel)) } })
    }

}

@Composable
private fun SectionTitle(text: String) {
    Text(text = text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
}

@Composable
private fun UserRow(
    user: User,
    actionLabel: String? = null,
    actionEnabled: Boolean = false,
    onAction: () -> Unit = {},
    secondaryActionLabel: String? = null,
    secondaryActionEnabled: Boolean = false,
    onSecondaryAction: () -> Unit = {},
    modifier: Modifier = Modifier,
    onProfileClick: ((User) -> Unit)? = null,
    avatarBaseUrl: String = ""
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(Modifier.weight(1f).clickable(enabled=onProfileClick!=null) { onProfileClick?.invoke(user) },
            verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
            UserAvatar(user.avatarUrl,user.displayName,avatarBaseUrl,42.dp)
            Column(Modifier.weight(1f)) {
                Text(user.displayName,fontWeight=FontWeight.SemiBold)
                Text("@${user.username}",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (actionLabel != null || secondaryActionLabel != null) {
            Column(horizontalAlignment = Alignment.End) {
                if (actionLabel != null) {
                    TextButton(onClick = onAction, enabled = actionEnabled) { Text(actionLabel) }
                }
                if (secondaryActionLabel != null) {
                    TextButton(onClick = onSecondaryAction, enabled = secondaryActionEnabled) {
                        Text(secondaryActionLabel)
                    }
                }
            }
        }
    }
}

@Composable
private fun ContactUserRow(
    user: User,
    state: ContactsUiState,
    actionLabel: String? = null,
    actionEnabled: Boolean = false,
    onAction: () -> Unit = {},
    onBlock: (User) -> Unit,
    onUnblock: (Long) -> Unit,
    onProfileClick: ((User) -> Unit)? = null,
    avatarBaseUrl: String = ""
) {
    val isBlocked = state.blockedUsers.any { it.id == user.id }
    UserRow(
        user = user, onProfileClick = onProfileClick, avatarBaseUrl = avatarBaseUrl,
        actionLabel = actionLabel?.takeUnless { isBlocked },
        actionEnabled = actionEnabled && !isBlocked && state.blockedUserInProgressId == null,
        onAction = onAction,
        secondaryActionLabel = stringResource(
            if (isBlocked) R.string.contacts_unblock_user else R.string.contacts_block_user
        ),
        secondaryActionEnabled = state.blockedUserInProgressId == null &&
            !state.isFriendRequestLoading && !state.isSendingFriendRequest,
        onSecondaryAction = {
            if (isBlocked) onUnblock(user.id) else onBlock(user)
        }
    )
}

@Composable
private fun FriendRequestRow(
    user: User,
    createdAt: String,
    actionLabel: String,
    secondaryActionLabel: String? = null,
    actionsEnabled: Boolean,
    onAction: () -> Unit,
    onSecondaryAction: () -> Unit = {},
    onProfileClick: ((User) -> Unit)? = null,
    avatarBaseUrl: String = ""
) {
    Column(Modifier.fillMaxWidth().padding(vertical=6.dp)) {
        Row(Modifier.fillMaxWidth().clickable(enabled=onProfileClick!=null) { onProfileClick?.invoke(user) }
            .padding(vertical=6.dp).testTag("friend_request_profile_${user.id}"),
            horizontalArrangement=Arrangement.spacedBy(12.dp),verticalAlignment=Alignment.CenterVertically) {
            UserAvatar(user.avatarUrl,user.displayName,avatarBaseUrl,42.dp)
            Column(Modifier.weight(1f)) {
                Text(user.displayName,fontWeight=FontWeight.SemiBold)
                Text("@${user.username}",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                FriendRequestTime(createdAt)
            }
        }
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.End) {
            if(secondaryActionLabel!=null) TextButton(onClick=onSecondaryAction,enabled=actionsEnabled) { Text(secondaryActionLabel) }
            TextButton(onClick=onAction,enabled=actionsEnabled) { Text(actionLabel) }
        }
    }
}

private fun User.canSendFriendRequest(state: ContactsUiState): Boolean {
    return state.friends.none { it.id == id } &&
        state.blockedUsers.none { it.id == id } &&
        state.outgoingRequests.none { it.recipient.id == id } &&
        state.incomingRequests.none { it.sender.id == id }
}

private fun User.friendActionLabel(state: ContactsUiState): Int = when {
    state.friends.any { it.id == id } -> R.string.contacts_already_friends
    state.incomingRequests.any { it.sender.id == id } -> R.string.contacts_request_received
    state.outgoingRequests.any { it.recipient.id == id } -> R.string.contacts_request_pending
    else -> R.string.contacts_add_friend
}

internal fun String.toContactsStringResource(): Int = when (this) {
    "invalid_search_query" -> R.string.contacts_error_invalid_query
    "invalid_phone" -> R.string.contacts_error_invalid_phone
    "user_not_found" -> R.string.contacts_user_not_found
    "session_expired" -> R.string.auth_error_invalid_credentials
    "network_unavailable" -> R.string.auth_error_network
    "service_unavailable" -> R.string.auth_error_service_unavailable
    "phone_verification_unavailable" -> R.string.contacts_phone_verification_unavailable
    "phone_verification_rate_limited" -> R.string.contacts_phone_verification_rate_limited
    "phone_verification_invalid_code" -> R.string.contacts_phone_verification_invalid_code
    "phone_verification_phone_in_use" -> R.string.contacts_phone_verification_phone_in_use
    "contacts_consent_required" -> R.string.contacts_error_consent_required
    "contacts_permission_required" -> R.string.contacts_error_permission_required
    "contacts_no_valid_phone_numbers" -> R.string.contacts_error_no_valid_phone_numbers
    "contacts_sync_failed" -> R.string.contacts_error_sync_failed
    "phone_not_verified" -> R.string.contacts_error_phone_not_verified
    "friend_request_invalid_source" -> R.string.profile_request_unavailable
    "friend_request_forbidden" -> R.string.contacts_error_friend_request_forbidden
    "friend_request_conflict" -> R.string.contacts_error_friend_request_conflict
    "invalid_friend_request_target" -> R.string.contacts_error_invalid_friend_request_target
    "invalid_friend_request_id" -> R.string.contacts_error_invalid_friend_request_id
    "invalid_block_target" -> R.string.contacts_error_block_failed
    "contacts_block_conflict" -> R.string.contacts_error_block_conflict
    "contacts_block_failed" -> R.string.contacts_error_block_failed
    else -> R.string.auth_error_request_failed
}

private fun String.toPhoneReadStringResource(): Int = when (this) {
    "permission_denied" -> R.string.contacts_permission_denied
    else -> R.string.contacts_read_failed
}



/** Existing consent/permission flow shared by the legacy contacts section and the UI17 privacy page. */
@Composable internal fun PhoneContactsSyncSection(viewModel:ContactsViewModel,onProfileClick:((User)->Unit)?=null,avatarBaseUrl:String="") {
    val state by viewModel.uiState.collectAsState()
    var showPhoneSyncConsent by rememberSaveable { mutableStateOf(false) }
    var pendingPhoneSyncConsent by rememberSaveable { mutableStateOf(false) }
    var isReadingPhoneNumbers by remember { mutableStateOf(false) }
    var phoneReadError by rememberSaveable { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    val readAndSyncPhoneNumbers = {
        phoneReadError = null
        isReadingPhoneNumbers = true
        coroutineScope.launch {
            try {
                val numbers = ContactPhoneNumberReader.readPhoneNumbers(context)
                viewModel.syncPhoneContacts(numbers)
            } catch (exception: CancellationException) {
                viewModel.revokePhoneContactsSyncConsent()
                throw exception
            } catch (_: SecurityException) {
                viewModel.revokePhoneContactsSyncConsent()
                phoneReadError = "permission_denied"
            } catch (_: Exception) {
                viewModel.revokePhoneContactsSyncConsent()
                phoneReadError = "read_failed"
            } finally {
                isReadingPhoneNumbers = false
            }
        }
    }

    val contactsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted && pendingPhoneSyncConsent) {
            viewModel.grantPhoneContactsSyncConsent(
                inAppConsentGranted = true,
                contactsPermissionGranted = true
            )
            pendingPhoneSyncConsent = false
            readAndSyncPhoneNumbers()
        } else {
            pendingPhoneSyncConsent = false
            viewModel.revokePhoneContactsSyncConsent()
            phoneReadError = "permission_denied"
        }
    }


    Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
        phoneReadError?.let {Text(stringResource(it.toPhoneReadStringResource()),color=MaterialTheme.colorScheme.error)}
        OutlinedButton(onClick={phoneReadError=null;showPhoneSyncConsent=true},enabled=!state.isLoading && !state.isSyncingPhoneContacts && !state.phoneContactsSyncConsentGranted && !isReadingPhoneNumbers,modifier=Modifier.fillMaxWidth().testTag("privacy_phone_contacts_sync")) {
            Text(stringResource(if(isReadingPhoneNumbers)R.string.contacts_syncing_phones else R.string.contacts_sync_phones))
        }
        if(state.hasSyncedPhoneContacts)Text(stringResource(R.string.contacts_phone_sync_status,state.phoneContactsProcessedCount,state.phoneContactsInvalidCount,state.phoneContactMatches.size),style=MaterialTheme.typography.bodySmall)
        if(state.isSyncingPhoneContacts)Text(stringResource(R.string.contacts_phone_sync_progress,state.phoneContactsProcessedCount,state.phoneContactsTotalCount),style=MaterialTheme.typography.bodySmall)
        state.phoneContactMatches.forEach {user ->ContactUserRow(user=user,state=state,onProfileClick=onProfileClick,avatarBaseUrl=avatarBaseUrl,actionLabel=stringResource(user.friendActionLabel(state)),actionEnabled=user.canSendFriendRequest(state) && !state.isFriendRequestLoading && !state.isSendingFriendRequest,onAction={viewModel.sendFriendRequest(user.id)},onBlock=viewModel::blockUser,onUnblock=viewModel::unblockUser)}
    }
    if (showPhoneSyncConsent) {
        AlertDialog(
            onDismissRequest = { showPhoneSyncConsent = false },
            title = { Text(stringResource(R.string.contacts_sync_consent_title)) },
            text = { Text(stringResource(R.string.contacts_sync_consent_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showPhoneSyncConsent = false
                        pendingPhoneSyncConsent = true
                        if (
                            ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.READ_CONTACTS
                            ) == PackageManager.PERMISSION_GRANTED
                        ) {
                            viewModel.grantPhoneContactsSyncConsent(
                                inAppConsentGranted = pendingPhoneSyncConsent,
                                contactsPermissionGranted = true
                            )
                            pendingPhoneSyncConsent = false
                            readAndSyncPhoneNumbers()
                        } else {
                            contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                        }
                    }
                ) { Text(stringResource(R.string.contacts_sync_consent_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { showPhoneSyncConsent = false }) {
                    Text(stringResource(R.string.contacts_sync_consent_cancel))
                }
            }
        )
    }
}
