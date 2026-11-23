package vn.edu.hcmute.androidchat.feature.chat.ui

import vn.edu.hcmute.androidchat.feature.contacts.viewmodel.ContactsUiState
import vn.edu.hcmute.androidchat.feature.auth.model.User
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.imePadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Badge
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import vn.edu.hcmute.androidchat.R
import vn.edu.hcmute.androidchat.feature.auth.ui.UserAvatar
import vn.edu.hcmute.androidchat.feature.chat.model.ChatListUiState
import vn.edu.hcmute.androidchat.feature.chat.model.ChatMessageFormatter
import vn.edu.hcmute.androidchat.feature.chat.model.ConversationType
import vn.edu.hcmute.androidchat.feature.chat.model.ConversationUiModel
import vn.edu.hcmute.androidchat.feature.chat.model.MessageUiModel
import vn.edu.hcmute.androidchat.feature.chat.model.WsConnectionState
import vn.edu.hcmute.androidchat.ui.theme.AndroidChatTheme

private enum class ChatFilterTab {
    ALL,
    UNREAD,
    GROUPS
}

/**
 * Chat list skeleton screen aligned with Stitch "Trang chủ — Danh sách đoạn chat" layout:
 * filter chips and conversation list; main search/navigation/actions are hosted by MainTabScaffold.
 * Note: VISUAL_UNVERIFIED against physical device render.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatListScreen(
    uiState: ChatListUiState,
    onConversationClick: (ConversationUiModel) -> Unit,
    modifier: Modifier = Modifier,
    onTogglePinClick: (ConversationUiModel) -> Unit = {},
) {
    var selectedFilter by rememberSaveable { mutableStateOf(ChatFilterTab.ALL) }

    val displayedConversations = uiState.conversations.filter { conversation ->
        when (selectedFilter) {
            ChatFilterTab.ALL -> true
            ChatFilterTab.UNREAD -> conversation.unreadCount > 0
            ChatFilterTab.GROUPS -> conversation.type == ConversationType.GROUP
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = ChatStitchTokens.ChatSurfaceBackground,

    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding).imePadding()
        ) {
            if (uiState.isOpeningDirect) CircularProgressIndicator(modifier = Modifier.padding(horizontal = 16.dp))
            if (uiState.directOpenError != null) Text(stringResource(R.string.ui04_open_chat_error), color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(16.dp))
            LazyRow(
                modifier = Modifier.testTag("chat_filters"),
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    ChatFilterChip(
                        label = stringResource(R.string.chat_filter_all),
                        selected = selectedFilter == ChatFilterTab.ALL,
                        onClick = { selectedFilter = ChatFilterTab.ALL }
                    )
                }
                item {
                    ChatFilterChip(
                        label = stringResource(R.string.chat_filter_unread),
                        selected = selectedFilter == ChatFilterTab.UNREAD,
                        onClick = { selectedFilter = ChatFilterTab.UNREAD }
                    )
                }
                item {
                    ChatFilterChip(
                        label = stringResource(R.string.chat_filter_groups),
                        selected = selectedFilter == ChatFilterTab.GROUPS,
                        onClick = { selectedFilter = ChatFilterTab.GROUPS }
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            val hasListContent = displayedConversations.isNotEmpty()
            if (uiState.errorMessage != null && hasListContent) {
                Surface(
                    color = ChatStitchTokens.AlertRed.copy(alpha = 0.1f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = uiState.errorMessage,
                        color = ChatStitchTokens.AlertRed,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            when {
                uiState.isLoading && !hasListContent -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = ChatStitchTokens.BrandBlue)
                    }
                }

                uiState.errorMessage != null && !hasListContent -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = uiState.errorMessage,
                            color = ChatStitchTokens.AlertRed
                        )
                    }
                }

                displayedConversations.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.chat_list_empty),
                            color = ChatStitchTokens.TextMuted
                        )
                    }
                }

                else -> {
                    LazyColumn(modifier = Modifier.fillMaxSize().testTag("chat_conversation_list")) {
                        items(displayedConversations, key = { it.id }) { conversation ->
                            ConversationRow(
                                conversation = conversation,
                                onClick = { onConversationClick(conversation) },
                                onTogglePinClick = { onTogglePinClick(conversation) }
                            )
                            HorizontalDivider(
                                color = ChatStitchTokens.SoftBlueContainer,
                                thickness = 0.5.dp
                            )
                        }

                    }
                }
            }
        }
    }
}

@Composable
private fun ChatFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, maxLines = 1) },
        shape = RoundedCornerShape(20.dp),
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = ChatStitchTokens.BrandBlue,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
            containerColor = ChatStitchTokens.SoftBlueContainer,
            labelColor = ChatStitchTokens.TextPrimary
        )
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ConversationRow(
    conversation: ConversationUiModel,
    onClick: () -> Unit,
    onTogglePinClick: () -> Unit = {}
) {
    var menuExpanded by rememberSaveable(conversation.id) { mutableStateOf(false) }

    Surface(
        color = ChatStitchTokens.CardWhite,
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onClick,
                onLongClick = { menuExpanded = true }
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(contentAlignment = Alignment.BottomEnd) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(ChatStitchTokens.SoftBlueContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = conversation.title.firstOrNull()?.uppercase() ?: "?",
                        color = ChatStitchTokens.BrandBlue,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp
                    )
                }
                if (conversation.isOnline) {
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(ChatStitchTokens.OnlineGreen)
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = conversation.title,
                        color = ChatStitchTokens.TextPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 16.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (conversation.isPinned) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.chat_pinned_badge),
                            color = ChatStitchTokens.BrandBlue,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    if (!conversation.lastMessageTime.isNullOrBlank()) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = ChatTimeFormatter.formatConversationListTime(conversation.lastMessageTime),
                            color = ChatStitchTokens.TextMuted,
                            fontSize = 12.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = ChatMessageFormatter.sanitizePreview(conversation.lastMessagePreview),
                        color = ChatStitchTokens.TextSecondary,
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (conversation.unreadCount > 0) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Badge(
                            containerColor = ChatStitchTokens.BrandBlue,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ) {
                            Text(conversation.unreadCount.toString())
                        }
                    }
                    Box {
                        IconButton(
                            onClick = { menuExpanded = true },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = if (conversation.isPinned) {
                                    Icons.Filled.PushPin
                                } else {
                                    Icons.Filled.MoreVert
                                },
                                contentDescription = if (conversation.isPinned) {
                                    "Bỏ ghim hội thoại"
                                } else {
                                    "Tùy chọn hội thoại"
                                },
                                tint = if (conversation.isPinned) {
                                    ChatStitchTokens.BrandBlue
                                } else {
                                    ChatStitchTokens.TextMuted
                                },
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        if (conversation.isPinned) "Bỏ ghim hội thoại"
                                        else "Ghim hội thoại"
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    onTogglePinClick()
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}


@Composable
private fun connectionLabel(state: WsConnectionState): String = when (state) {
    WsConnectionState.DISCONNECTED -> stringResource(R.string.chat_connection_disconnected)
    WsConnectionState.CONNECTING -> stringResource(R.string.chat_connection_connecting)
    WsConnectionState.CONNECTED -> stringResource(R.string.chat_connection_connected)
    WsConnectionState.RECONNECTING -> stringResource(R.string.chat_connection_reconnecting)
}

@Preview(showBackground = true)
@Composable
private fun ChatListScreenPreview() {
    AndroidChatTheme {
        ChatListScreen(
            uiState = ChatListUiState(
                conversations = listOf(
                    ConversationUiModel(
                        id = 1L,
                        type = ConversationType.DIRECT,
                        title = "Đinh Công Huy",
                        lastMessagePreview = "Chốt API contract ở D02 nhé",
                        lastMessageTime = "09:30",
                        unreadCount = 2,
                        isPinned = true,
                        isOnline = true
                    ),
                    ConversationUiModel(
                        id = 2L,
                        type = ConversationType.GROUP,
                        title = "Đồ Án Di Động Android",
                        lastMessagePreview = "Quang Huy: Đã dựng xong media skeleton",
                        lastMessageTime = "08:45",
                        unreadCount = 0
                    )
                )
            ),
            onConversationClick = {},
        )
    }
}


/** Public profile only: never accepts email, credentials or a selected conversation. */
internal fun accountHeaderName(displayName: String?, username: String?, placeholder: String): String =
    displayName?.trim()?.takeIf { it.isNotEmpty() }
        ?: username?.trim()?.takeIf { it.isNotEmpty() }
        ?: placeholder
