package vn.edu.hcmute.androidchat.feature.groups.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import vn.edu.hcmute.androidchat.R
import vn.edu.hcmute.androidchat.feature.chat.model.MessageUiModel
import vn.edu.hcmute.androidchat.feature.chat.ui.ConversationInfoMediaSection
import vn.edu.hcmute.androidchat.feature.groups.viewmodel.GroupMembersUiState
import vn.edu.hcmute.androidchat.ui.theme.LightSearchBarBlue
import vn.edu.hcmute.androidchat.feature.chat.data.DirectConversationSettings
import vn.edu.hcmute.androidchat.feature.chat.ui.ConversationNotificationSheet

/** Group overview with role-gated rename and member management. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable fun GroupInfoScreen(title:String,state:GroupMembersUiState,messages:List<MessageUiModel>,onBack:()->Unit,onMembers:()->Unit,onSearch:()->Unit,onAdd:()->Unit,onRetry:()->Unit,avatarUrl:String?=null,avatarBaseUrl:String="",onRename:(String)->Unit={},notificationSettings:DirectConversationSettings=DirectConversationSettings(),onNotificationChange:((DirectConversationSettings)->Unit)?=null) {
    var notificationsOpen by rememberSaveable(state.conversationId) { mutableStateOf(false) }
    var renameOpen by rememberSaveable { mutableStateOf(false) }
    var draftName by rememberSaveable(title) { mutableStateOf(title) }
    var observedRenameRevision by rememberSaveable { mutableStateOf(state.renameRevision) }
    LaunchedEffect(state.renameRevision) {
        if(state.renameRevision != observedRenameRevision) renameOpen = false
        observedRenameRevision = state.renameRevision
    }
    val dark=MaterialTheme.colorScheme.background.luminance()<.5f
    val ink=if(dark)MaterialTheme.colorScheme.onPrimaryContainer else Color.White
    val authorized=!state.isLoading && state.errorMessage==null && state.currentUserRole!=null && !state.hasLeftGroup
    Scaffold(modifier=Modifier.fillMaxSize().testTag("group_info_screen"),topBar={
        TopAppBar(title={Text(stringResource(R.string.ui12_info))},
            colors=TopAppBarDefaults.topAppBarColors(containerColor=if(dark)MaterialTheme.colorScheme.primaryContainer else LightSearchBarBlue,titleContentColor=ink,navigationIconContentColor=ink),
            navigationIcon={IconButton(onClick=onBack,modifier=Modifier.size(48.dp).testTag("group_info_back")){Icon(Icons.AutoMirrored.Filled.ArrowBack,stringResource(R.string.chat_back))}},
            actions={IconButton(onClick={draftName=title;renameOpen=true},enabled=authorized && state.canManageMembers,modifier=Modifier.size(48.dp).testTag("group_info_edit")){Icon(Icons.Default.Edit,stringResource(R.string.group_rename),tint=ink)}})
    }) {padding ->
        if(!authorized) {
            Column(Modifier.fillMaxSize().padding(padding).padding(24.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(16.dp)) {
                if(state.isLoading)CircularProgressIndicator()else {
                    Text(stringResource(R.string.ui18_group_unavailable))
                    TextButton(onClick=onRetry){Text(stringResource(R.string.ui14_retry))}
                }
            }
        }else LazyColumn(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding).testTag("group_info_content"),contentPadding=PaddingValues(bottom=24.dp)) {
            item {
                Column(Modifier.fillMaxWidth().padding(24.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(16.dp)) {
                    if(!avatarUrl.isNullOrBlank())vn.edu.hcmute.androidchat.feature.auth.ui.UserAvatar(avatarUrl,title,avatarBaseUrl,96.dp,modifier=Modifier.testTag("group_info_avatar"))
                    else Surface(shape=CircleShape,color=MaterialTheme.colorScheme.primaryContainer,modifier=Modifier.size(96.dp).testTag("group_info_avatar")) {
                        Box(contentAlignment=Alignment.Center){Icon(Icons.Default.Groups,null,Modifier.size(48.dp),tint=MaterialTheme.colorScheme.onPrimaryContainer)}
                    }
                    Text(title,style=MaterialTheme.typography.headlineSmall,textAlign=TextAlign.Center,modifier=Modifier.fillMaxWidth().testTag("group_info_name"))
                }
                Row(Modifier.fillMaxWidth().padding(horizontal=12.dp,vertical=12.dp),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    GroupQuickAction(Icons.Default.Search,R.string.ui12_search,"group_info_search",Modifier.weight(1f),onSearch)
                    GroupQuickAction(Icons.Default.PersonAdd,R.string.ui18_add_members,"group_info_add",Modifier.weight(1f),if(state.canManageMembers)onAdd else null)
                    GroupQuickAction(Icons.Default.NotificationsOff,if(notificationSettings.muteUntil>System.currentTimeMillis())R.string.notify_messages_muted else R.string.notify_mute_messages,"group_info_mute",Modifier.weight(1f),if(onNotificationChange!=null)({notificationsOpen=true})else null)
                }
                Text(stringResource(R.string.ui18_preview_notice),style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant,modifier=Modifier.padding(horizontal=20.dp,vertical=12.dp))
                HorizontalDivider()
            }
            item {ConversationInfoMediaSection(messages,"group_info_media",showHeaderIcon=true)}
            item {HorizontalDivider()}
            item {GroupInfoRow(Icons.Default.People,stringResource(R.string.ui18_members,state.members.size),"group_info_members",onMembers)}
            item {GroupInfoRow(Icons.Default.Link,stringResource(R.string.ui18_link),"group_info_link",null,stringResource(R.string.ui18_link_off))}
            item {GroupInfoRow(Icons.Default.Dashboard,stringResource(R.string.ui18_board),"group_info_board",null)}
            item {HorizontalDivider(Modifier.padding(vertical=8.dp))}
            item {GroupInfoRow(Icons.Default.Notifications,stringResource(R.string.ui12_notifications),"group_info_notifications",if(onNotificationChange!=null)({notificationsOpen=true})else null)}
            item {GroupInfoRow(Icons.Default.Folder,stringResource(R.string.ui12_classify),"group_info_classify",null)}
            item {GroupInfoRow(Icons.Default.Translate,stringResource(R.string.ui12_translate),"group_info_translate",null)}
            item {GroupInfoRow(Icons.Default.VisibilityOff,stringResource(R.string.ui12_hide),"group_info_hide",null)}
        }
    }
    if(notificationsOpen && authorized && onNotificationChange!=null) ConversationNotificationSheet(notificationSettings,onNotificationChange,{notificationsOpen=false})
    if(renameOpen && authorized && state.canManageMembers) AlertDialog(
        onDismissRequest={if(!state.isRenaming)renameOpen=false},
        title={Text(stringResource(R.string.group_rename))},
        text={Column {
            OutlinedTextField(value=draftName,onValueChange={if(it.length<=120)draftName=it},singleLine=true,enabled=!state.isRenaming,label={Text(stringResource(R.string.group_name))})
            if(state.renameFailed)Text(stringResource(R.string.group_rename_failed),color=MaterialTheme.colorScheme.error)
        }},
        confirmButton={TextButton(enabled=!state.isRenaming && draftName.trim().isNotBlank(),onClick={if(draftName.trim()==title)renameOpen=false else onRename(draftName.trim())}){Text(stringResource(R.string.group_save))}},
        dismissButton={TextButton(enabled=!state.isRenaming,onClick={renameOpen=false}){Text(stringResource(R.string.stable_chat_cancel))}}
    )

}

@Composable private fun GroupQuickAction(icon:ImageVector,label:Int,tag:String,modifier:Modifier,onClick:(()->Unit)?) {
    val unavailable=stringResource(R.string.ui12_unavailable)
    Column(modifier.heightIn(min=88.dp).testTag(tag).then(if(onClick==null)Modifier.semantics(mergeDescendants=true){disabled();stateDescription=unavailable}else Modifier.clickable(role=Role.Button,onClick=onClick)).padding(4.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(8.dp)) {
        Surface(shape=MaterialTheme.shapes.large,color=MaterialTheme.colorScheme.secondaryContainer){Box(Modifier.size(48.dp),contentAlignment=Alignment.Center){Icon(icon,null,tint=MaterialTheme.colorScheme.onSecondaryContainer)}}
        Text(stringResource(label),style=MaterialTheme.typography.labelMedium,textAlign=TextAlign.Center)
    }
}
@Composable private fun GroupInfoRow(icon:ImageVector,label:String,tag:String,onClick:(()->Unit)?,support:String?=null) {
    val unavailable=stringResource(R.string.ui12_unavailable)
    ListItem(headlineContent={Text(label)},leadingContent={Icon(icon,null,tint=MaterialTheme.colorScheme.primary)},
        supportingContent=if(support==null)null else ({Text(support)}),
        trailingContent={if(onClick!=null)Icon(Icons.Default.ChevronRight,null)else Text(stringResource(R.string.ui18_preview),style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)},
        modifier=Modifier.heightIn(min=64.dp).testTag(tag).then(if(onClick==null)Modifier.semantics(mergeDescendants=true){disabled();stateDescription=unavailable}else Modifier.clickable(role=Role.Button,onClick=onClick)))
    HorizontalDivider(Modifier.padding(start=60.dp,end=20.dp))
}
