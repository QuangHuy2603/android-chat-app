package vn.edu.hcmute.androidchat.feature.chat.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import vn.edu.hcmute.androidchat.R
import vn.edu.hcmute.androidchat.feature.auth.ui.UserAvatar
import vn.edu.hcmute.androidchat.feature.chat.model.MessageUiModel
import vn.edu.hcmute.androidchat.feature.chat.model.ChatMessageFormatter
import vn.edu.hcmute.androidchat.feature.chat.model.MessageType
import vn.edu.hcmute.androidchat.ui.theme.LightSearchBarBlue

/** Read-only overview. Optional existing profile navigation; other unsupported actions remain previews. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConversationInfoScreen(displayName:String,avatarUrl:String?,avatarBaseUrl:String,messages:List<MessageUiModel>,onBack:()->Unit,onProfile:(()->Unit)?=null) {
    val dark=MaterialTheme.colorScheme.background.luminance()<.5f
    val ink=if(dark) MaterialTheme.colorScheme.onPrimaryContainer else Color.White
    val unavailable=stringResource(R.string.ui12_unavailable)
    Scaffold(modifier=Modifier.fillMaxSize().testTag("conversation_info_screen"),topBar={
        TopAppBar(title={Text(stringResource(R.string.ui12_info))},
            colors=TopAppBarDefaults.topAppBarColors(containerColor=if(dark) MaterialTheme.colorScheme.primaryContainer else LightSearchBarBlue,
                titleContentColor=ink,navigationIconContentColor=ink,actionIconContentColor=ink),
            navigationIcon={IconButton(onClick=onBack,modifier=Modifier.size(48.dp).testTag("info_back")) {Icon(Icons.AutoMirrored.Filled.ArrowBack,stringResource(R.string.chat_back))}},
            actions={Box(Modifier.size(48.dp).semantics { disabled();stateDescription=unavailable }.testTag("info_edit"),contentAlignment=Alignment.Center) {
                Icon(Icons.Filled.Edit,stringResource(R.string.ui12_edit),tint=ink.copy(alpha=.65f))
            }})
    }) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding).testTag("info_content"),
            contentPadding=PaddingValues(bottom=24.dp)) {
            item {
                Column(Modifier.fillMaxWidth().padding(horizontal=24.dp,vertical=24.dp),horizontalAlignment=Alignment.CenterHorizontally,
                    verticalArrangement=Arrangement.spacedBy(12.dp)) {
                    UserAvatar(avatarUrl,displayName,avatarBaseUrl,88.dp,modifier=Modifier.testTag("info_avatar"))
                    Text(displayName,style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.SemiBold,maxLines=2,overflow=TextOverflow.Ellipsis,modifier=Modifier.testTag("info_peer_name"))
                    Text(stringResource(if(onProfile==null)R.string.ui12_preview_notice else R.string.ui18_direct_preview_notice),style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Row(Modifier.fillMaxWidth().padding(horizontal=12.dp).padding(bottom=20.dp),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    InfoQuickAction(Icons.Filled.Search,R.string.ui12_search,Modifier.weight(1f))
                    InfoQuickAction(Icons.Filled.Person,R.string.ui12_profile,Modifier.weight(1f),onProfile)
                    InfoQuickAction(Icons.Filled.NotificationsOff,R.string.ui12_mute,Modifier.weight(1f))
                }
                HorizontalDivider()
            }
            item { ConversationInfoMediaSection(messages) }
            item { HorizontalDivider(Modifier.padding(vertical=8.dp)) }
            item { InfoMenuRow(Icons.Filled.Groups,stringResource(R.string.ui12_common_groups),"info_common_groups") }
            item { InfoMenuRow(Icons.Filled.GroupAdd,stringResource(R.string.ui12_add_to_group,displayName),"info_add_group") }
            item { HorizontalDivider(Modifier.padding(vertical=8.dp)) }
            item { InfoMenuRow(Icons.Filled.Notifications,stringResource(R.string.ui12_notifications),"info_notifications") }
            item { InfoMenuRow(Icons.Filled.Folder,stringResource(R.string.ui12_classify),"info_classify") }
            item { InfoMenuRow(Icons.Filled.Translate,stringResource(R.string.ui12_translate),"info_translate") }
            item { InfoMenuRow(Icons.Filled.VisibilityOff,stringResource(R.string.ui12_hide),"info_hide") }
            item { InfoMenuRow(Icons.Filled.Lock,stringResource(R.string.ui12_protect),"info_protect") }
            item { HorizontalDivider(Modifier.padding(vertical=8.dp)) }
            item { InfoMenuRow(Icons.Filled.Report,stringResource(R.string.ui12_report),"info_report") }
        }
    }
}

@Composable
private fun InfoQuickAction(icon:ImageVector,label:Int,modifier:Modifier,onClick:(()->Unit)?=null) {
    val unavailable=stringResource(R.string.ui12_unavailable)
    Column(modifier.heightIn(min=80.dp).then(if(onClick==null)Modifier.semantics(mergeDescendants=true) {disabled();stateDescription=unavailable} else Modifier.clickable(role=Role.Button,onClick=onClick).testTag("info_open_profile")),
        horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(8.dp)) {
        Surface(shape=MaterialTheme.shapes.large,color=MaterialTheme.colorScheme.secondaryContainer) {
            Box(Modifier.size(48.dp),contentAlignment=Alignment.Center) {Icon(icon,null,tint=MaterialTheme.colorScheme.onSecondaryContainer)}
        }
        Text(stringResource(label),style=MaterialTheme.typography.labelMedium,textAlign=androidx.compose.ui.text.style.TextAlign.Center)
    }
}

@Composable
internal fun ConversationInfoMediaSection(messages:List<MessageUiModel>,tag:String="info_media",showHeaderIcon:Boolean=false) {
    // Only already-loaded real attachment metadata; no gallery/download side effects.
    val attachments=messages.filter { !it.isRecalled && it.mediaRef!=null && it.type in setOf(MessageType.IMAGE,MessageType.VIDEO,MessageType.FILE,MessageType.AUDIO,MessageType.VOICE) }.takeLast(4)
    Column(Modifier.fillMaxWidth().padding(vertical=16.dp).testTag(tag),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        Row(Modifier.padding(horizontal=20.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
            if(showHeaderIcon)Icon(Icons.Filled.PhotoLibrary,null,tint=MaterialTheme.colorScheme.primary)
            Text(stringResource(R.string.ui12_media),style=MaterialTheme.typography.titleMedium)
        }
        if(attachments.isEmpty()) Text(stringResource(R.string.ui12_media_empty),style=MaterialTheme.typography.bodyMedium,
            color=MaterialTheme.colorScheme.onSurfaceVariant,modifier=Modifier.padding(horizontal=20.dp))
        else {
            Text(stringResource(R.string.ui12_loaded_media),style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant,modifier=Modifier.padding(horizontal=20.dp))
            LazyRow(contentPadding=PaddingValues(horizontal=20.dp),horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                items(attachments,key={it.localId}) { message ->
                    Surface(color=MaterialTheme.colorScheme.surfaceContainerLow,shape=MaterialTheme.shapes.medium) {
                        Column(Modifier.width(112.dp).heightIn(min=100.dp).padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                            Icon(if(message.type==MessageType.IMAGE) Icons.Filled.Image else if(message.type==MessageType.VIDEO) Icons.Filled.Videocam else Icons.AutoMirrored.Filled.InsertDriveFile,null,tint=MaterialTheme.colorScheme.primary)
                            Text(ChatMessageFormatter.sanitizePreview(message.content),maxLines=2,overflow=TextOverflow.Ellipsis,style=MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoMenuRow(icon:ImageVector,label:String,tag:String) {
    val unavailable=stringResource(R.string.ui12_unavailable)
    Row(Modifier.fillMaxWidth().heightIn(min=56.dp).testTag(tag).semantics(mergeDescendants=true){disabled();stateDescription=unavailable}
        .padding(horizontal=20.dp,vertical=14.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(16.dp)) {
        Icon(icon,null,tint=MaterialTheme.colorScheme.onSurfaceVariant,modifier=Modifier.size(24.dp))
        Text(label,modifier=Modifier.weight(1f),style=MaterialTheme.typography.bodyLarge,maxLines=2,overflow=TextOverflow.Ellipsis)
    }
}
