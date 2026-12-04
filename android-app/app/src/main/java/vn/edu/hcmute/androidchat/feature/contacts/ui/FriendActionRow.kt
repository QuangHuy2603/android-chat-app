package vn.edu.hcmute.androidchat.feature.contacts.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import vn.edu.hcmute.androidchat.R
import vn.edu.hcmute.androidchat.feature.auth.model.User
import vn.edu.hcmute.androidchat.feature.auth.ui.UserAvatar

/** Horizontal reveal never commits; long press and reveal share the same confirmed actions. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FriendActionRow(user: User, baseUrl: String, enabled: Boolean, revealed: Boolean,
    onReveal: (Boolean) -> Unit, onOpen: () -> Unit, onVoice: () -> Unit, onVideo: () -> Unit,
    onUnfriend: () -> Unit, onBlock: () -> Unit,
    presence: Pair<Boolean, String?>? = null, now: java.time.Instant = java.time.Instant.now()) {
    var menu by remember(user.id) { mutableStateOf(false) }
    var drag by remember(user.id) { mutableFloatStateOf(0f) }
    val width = with(LocalDensity.current) { 176.dp.toPx() }
    val threshold = with(LocalDensity.current) { 40.dp.toPx() }
    val openAction = { if(revealed) onReveal(false) else onOpen() }
    Box(Modifier.fillMaxWidth().clipToBounds().testTag("friend_${user.id}")) {
        if(revealed || drag < 0) Row(Modifier.align(Alignment.CenterEnd).width(176.dp)) {
            TextButton(onClick = onUnfriend, enabled = enabled, modifier = Modifier.weight(1f).heightIn(min=48.dp).testTag("friend_unfriend_${user.id}")) { Text(stringResource(R.string.ui04_unfriend)) }
            TextButton(onClick = onBlock, enabled = enabled, modifier = Modifier.weight(1f).heightIn(min=48.dp).testTag("friend_block_${user.id}")) { Text(stringResource(R.string.contacts_block_user)) }
        }
        Surface(shape=MaterialTheme.shapes.medium,color=MaterialTheme.colorScheme.surfaceContainerLow,
            modifier=Modifier.offset { IntOffset(((if(revealed) -width else 0f)+drag).coerceIn(-width,0f).roundToInt(),0) }
                .pointerInput(user.id,revealed,enabled) {
                    if(enabled) detectHorizontalDragGestures(onDragCancel={drag=0f},onDragEnd={
                        onReveal(when { drag < -threshold -> true; drag > threshold -> false; else -> revealed });drag=0f
                    }) { change, amount -> change.consume();drag+=amount }
                }) {
            Row(Modifier.fillMaxWidth().padding(8.dp),verticalAlignment=Alignment.CenterVertically) {
                Row(Modifier.weight(1f).heightIn(min=64.dp).testTag("friend_info_${user.id}")
                    .combinedClickable(enabled=enabled,onClick=openAction,onLongClick={onReveal(false);menu=true}),
                    verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                    UserAvatar(user.avatarUrl,user.displayName.ifBlank{user.username},baseUrl,42.dp)
                    Column(Modifier.weight(1f)) {
                        Text(user.displayName.ifBlank{user.username},fontWeight=FontWeight.SemiBold,maxLines=1,overflow=TextOverflow.Ellipsis)
                        Text("@${user.username}",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant,maxLines=1,overflow=TextOverflow.Ellipsis)
                        val online = presence?.first == true
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (online) Box(Modifier.size(6.dp).background(
                                vn.edu.hcmute.androidchat.feature.chat.ui.ChatStitchTokens.OnlineGreen,
                                androidx.compose.foundation.shape.CircleShape))
                            Text(vn.edu.hcmute.androidchat.feature.chat.ui.presenceStatusText(online, presence?.second, now),
                                style = MaterialTheme.typography.bodySmall,
                                color = if (online) vn.edu.hcmute.androidchat.feature.chat.ui.ChatStitchTokens.OnlineGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                IconButton(onClick={onReveal(false);onVoice()},enabled=enabled,modifier=Modifier.size(48.dp).testTag("friend_voice_${user.id}")) {
                    Icon(Icons.Filled.Call,stringResource(R.string.ui11_voice_call),tint=MaterialTheme.colorScheme.primary)
                }
                IconButton(onClick={onReveal(false);onVideo()},enabled=enabled,modifier=Modifier.size(48.dp).testTag("friend_video_${user.id}")) {
                    Icon(Icons.Filled.Videocam,stringResource(R.string.ui11_video_call),tint=MaterialTheme.colorScheme.primary)
                }
            }
        }
        DropdownMenu(expanded=menu,onDismissRequest={menu=false},modifier=Modifier.testTag("friend_menu_${user.id}")) {
            DropdownMenuItem(text={Text(stringResource(R.string.ui04_unfriend))},onClick={menu=false;onUnfriend()})
            DropdownMenuItem(text={Text(stringResource(R.string.contacts_block_user))},onClick={menu=false;onBlock()})
        }
    }
}
