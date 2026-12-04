package vn.edu.hcmute.androidchat.feature.chat.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import vn.edu.hcmute.androidchat.R
import vn.edu.hcmute.androidchat.feature.auth.ui.UserAvatar
import vn.edu.hcmute.androidchat.feature.chat.data.MuteDuration
import vn.edu.hcmute.androidchat.feature.chat.model.*
import vn.edu.hcmute.androidchat.feature.chat.viewmodel.DirectInfoViewModel
import vn.edu.hcmute.androidchat.feature.media.wallpaper.*
import vn.edu.hcmute.androidchat.ui.theme.LightSearchBarBlue

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DirectInfoScreen(
    name:String,avatar:String?,baseUrl:String,vm:DirectInfoViewModel,
    onBack:()->Unit,onProfile:(()->Unit)?,onSearch:()->Unit,
    wallpaper:ChatWallpaper,onWallpaper:(ChatWallpaper)->Unit,
    onOpen:(MessageUiModel)->Unit,onLink:(String)->Unit,
    onGroup:(ConversationUiModel)->Unit,onDeleted:()->Unit,onBlocksChanged:()->Unit={}
) {
    val s by vm.state.collectAsState()
    var page by rememberSaveable(s.conversationId){mutableStateOf("info")}
    var sheet by rememberSaveable(s.conversationId){mutableStateOf("")}
    var menu by remember {mutableStateOf(false)}
    var alias by remember {mutableStateOf("")}
    var password by remember {mutableStateOf("")}
    var delete by remember {mutableStateOf(false)}
    var blockMessages by remember {mutableStateOf(false)}
    var blockCalls by remember {mutableStateOf(false)}
    var query by rememberSaveable {mutableStateOf("")}
    var selected by remember {mutableStateOf(setOf<Long>())}
    var mediaTab by rememberSaveable {mutableIntStateOf(0)}
    val display=s.settings.alias.ifBlank {name}
    LaunchedEffect(s.groups) {
        val eligible=s.groups.filter {it.canAdd && !it.joined}.map {it.conversation.id}.toSet()
        selected=selected.intersect(eligible)
    }
    val back={if(page=="info")onBack()else page="info"}
    BackHandler {if(sheet.isNotEmpty()){sheet="";password=""}else back()}
    val dark=MaterialTheme.colorScheme.background.luminance()<.5f
    val ink=if(dark)MaterialTheme.colorScheme.onPrimaryContainer else androidx.compose.ui.graphics.Color.White
    Scaffold(modifier=Modifier.testTag("conversation_info_screen"),topBar={
        TopAppBar(title={Text(when(page){"media"->stringResource(R.string.ui19_media);"groups"->stringResource(R.string.ui19_common,s.groups.count {it.joined});"add"->stringResource(R.string.ui19_choose_groups);"notifications"->stringResource(R.string.ui19_notifications);else->stringResource(R.string.ui12_info)})},
            colors=TopAppBarDefaults.topAppBarColors(containerColor=if(dark)MaterialTheme.colorScheme.primaryContainer else LightSearchBarBlue,titleContentColor=ink,navigationIconContentColor=ink,actionIconContentColor=ink),
            navigationIcon={IconButton(onClick=back,modifier=Modifier.testTag("info_back")){Icon(Icons.AutoMirrored.Filled.ArrowBack,stringResource(R.string.ui19_back))}},
            actions={if(page=="info")Box {
                IconButton(onClick={menu=true},modifier=Modifier.testTag("info_edit")){Icon(Icons.Default.Edit,stringResource(R.string.ui12_edit))}
                DropdownMenu(expanded=menu,onDismissRequest={menu=false}) {
                    DropdownMenuItem(text={Text(stringResource(R.string.ui19_alias))},onClick={menu=false;alias=s.settings.alias;sheet="alias"})
                    DropdownMenuItem(text={Text(stringResource(R.string.ui19_wallpaper))},onClick={menu=false;sheet="wallpaper"})
                }
            }})
    }) {padding->
        LazyColumn(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding).testTag("info_content"),contentPadding=PaddingValues(bottom=24.dp)) {
            if(s.busy)item{LinearProgressIndicator(Modifier.fillMaxWidth())}
            if(s.error)item {Column(Modifier.padding(16.dp)) {Text(stringResource(R.string.ui19_error),color=MaterialTheme.colorScheme.error);TextButton(onClick={vm.refresh()}){Text(stringResource(R.string.ui19_retry))}}}
            when(page) {
                "info"->{
                    item {Column(Modifier.fillMaxWidth().padding(24.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(12.dp)) {
                        UserAvatar(avatar,display,baseUrl,88.dp,modifier=Modifier.testTag("info_avatar"))
                        Text(display,style=MaterialTheme.typography.headlineSmall,modifier=Modifier.testTag("info_peer_name"))
                        Text(stringResource(R.string.ui19_local),style=MaterialTheme.typography.bodySmall)
                    }}
                    item {Row(Modifier.fillMaxWidth().padding(horizontal=12.dp,vertical=8.dp),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                        DirectInfoAction(Icons.Default.Search,stringResource(R.string.ui19_search),"info_search",Modifier.weight(1f),onSearch)
                        DirectInfoAction(Icons.Default.Person,stringResource(R.string.ui19_profile),"info_open_profile",Modifier.weight(1f),{onProfile?.invoke()},onProfile!=null)
                        DirectInfoAction(Icons.Default.NotificationsOff,stringResource(if(s.settings.muteUntil>System.currentTimeMillis())R.string.notify_messages_muted else R.string.notify_mute_messages),"info_mute",Modifier.weight(1f),{sheet="mute"})
                    }}
                    item {InfoAction(stringResource(R.string.ui19_media),"info_media"){page="media";if(s.messages.isEmpty())vm.loadMedia()}}
                    val common=s.groups.count {it.joined}
                    if(common>0)item {InfoAction(stringResource(R.string.ui19_common,common),"info_common_groups"){query="";page="groups"}}
                    item {InfoAction(stringResource(R.string.ui19_add,display),"info_add_group"){selected=emptySet();query="";page="add"}}
                    item {HorizontalDivider()}
                    item {InfoAction(stringResource(R.string.ui19_notifications),"info_notifications"){page="notifications"}}
                    item {InfoSwitch(stringResource(R.string.ui19_hide),s.settings.hidden,"info_hide",enabled=!s.busy){if(it){vm.clearPasswordError();password="";sheet="password"}else vm.updateSettings {v->v.copy(hidden=false)}}}
                    item {Text(stringResource(R.string.ui19_hide_detail),Modifier.padding(horizontal=20.dp),style=MaterialTheme.typography.bodySmall)}
                    item {InfoAction(stringResource(R.string.ui19_block,display),"info_block"){blockMessages=s.blockMessages;blockCalls=s.blockCalls;sheet="block"}}
                    item {TextButton(onClick={delete=true},modifier=Modifier.fillMaxWidth().heightIn(min=56.dp).testTag("info_delete"),colors=ButtonDefaults.textButtonColors(contentColor=MaterialTheme.colorScheme.error)) {Icon(Icons.Default.Delete,null);Spacer(Modifier.width(12.dp));Text(stringResource(R.string.ui19_delete))}}
                }
                "notifications"->{
                    item {Text(stringResource(R.string.ui19_messages),Modifier.padding(20.dp),style=MaterialTheme.typography.titleMedium)}
                    item {InfoSwitch(stringResource(R.string.ui19_new_messages),(s.settings.muteUntil==0L || s.settings.muteUntil<=System.currentTimeMillis()),"info_message_alerts"){if(it)vm.updateSettings {v->v.copy(muteUntil=0)}else sheet="mute"}}
                    item {Text(stringResource(if((s.settings.muteUntil==0L || s.settings.muteUntil<=System.currentTimeMillis()))R.string.ui19_enabled else R.string.ui19_muted),Modifier.padding(horizontal=20.dp))}
                    item {HorizontalDivider();Text(stringResource(R.string.ui19_calls),Modifier.padding(20.dp),style=MaterialTheme.typography.titleMedium)}
                    item {InfoSwitch(stringResource(R.string.ui19_incoming),s.settings.callAlerts,"info_call_alerts"){v->vm.updateSettings {it.copy(callAlerts=v)}}}
                    item {Text(stringResource(R.string.notify_separate_hint),Modifier.padding(20.dp),style=MaterialTheme.typography.bodySmall)}
                }
                "groups","add"->{
                    if(page=="add")item {OutlinedTextField(query,{query=it},label={Text(stringResource(R.string.ui19_find_group))},modifier=Modifier.fillMaxWidth().padding(16.dp).testTag("info_group_search"))}
                    val groups=s.groups.filter {(page=="add" || it.joined) && it.conversation.title.contains(query,true)}
                    if(groups.isEmpty())item {Text(stringResource(R.string.ui19_empty),Modifier.padding(20.dp))}
                    items(groups,key={it.conversation.id}) {g->
                        if(page=="groups")InfoAction(g.conversation.title,"info_group_${g.conversation.id}"){onGroup(g.conversation)}
                        else Row(Modifier.fillMaxWidth().padding(horizontal=12.dp),verticalAlignment=Alignment.CenterVertically) {
                            Checkbox(g.conversation.id in selected,{checked->selected=if(checked)selected+g.conversation.id else selected-g.conversation.id},enabled=g.canAdd && !g.joined && !s.busy)
                            Column(Modifier.weight(1f).padding(8.dp)){Text(g.conversation.title);if(g.joined || !g.canAdd)Text(stringResource(if(g.joined)R.string.ui19_joined else R.string.ui19_no_role),style=MaterialTheme.typography.bodySmall)}
                        }
                    }
                    if(page=="add")item {Button(onClick={vm.addGroups(selected){selected=emptySet();page="info"}},enabled=selected.isNotEmpty() && !s.busy,modifier=Modifier.padding(16.dp).testTag("info_add_confirm")){Text(stringResource(R.string.ui19_apply))}}
                }
                "media"->{
                    item {ScrollableTabRow(selectedTabIndex=mediaTab) {listOf(R.string.ui19_images,R.string.ui19_files,R.string.ui19_links,R.string.ui19_voice).forEachIndexed {i,label->Tab(selected=mediaTab==i,onClick={mediaTab=i},text={Text(stringResource(label))})}}}
                    val messages=s.messages.filter {m->when(mediaTab){0->m.type in setOf(MessageType.IMAGE,MessageType.VIDEO);1->m.type==MessageType.FILE;2->m.type==MessageType.TEXT && mediaLinks(m.content).isNotEmpty();else->m.type in setOf(MessageType.VOICE,MessageType.AUDIO)}}
                    if(messages.isEmpty())item {Text(stringResource(R.string.ui19_empty),Modifier.padding(20.dp))}
                    items(messages,key={it.localId}) {m->
                        if(mediaTab==2)mediaLinks(m.content).forEach {url->InfoAction(url,"info_link_${m.localId}"){onLink(url)}}
                        else InfoAction(m.content.ifBlank {m.type.name},"info_attachment_${m.localId}"){onOpen(m)}
                    }
                    if(s.hasMoreMedia)item {TextButton(onClick={vm.loadMedia()},enabled=!s.busy,modifier=Modifier.testTag("info_load_media")){Text(stringResource(R.string.ui19_load))}}
                }
            }
        }
    }
    if(sheet=="mute")ModalBottomSheet(onDismissRequest={sheet=""}) {
        Text(stringResource(R.string.notify_mute_messages),Modifier.padding(20.dp),style=MaterialTheme.typography.titleLarge)
        Text(stringResource(R.string.notify_separate_hint),Modifier.padding(horizontal=20.dp),style=MaterialTheme.typography.bodySmall)
        listOf(MuteDuration.HOUR to R.string.ui19_hour,MuteDuration.FOUR_HOURS to R.string.ui19_four,MuteDuration.MORNING to R.string.ui19_morning,MuteDuration.FOREVER to R.string.ui19_forever).forEach {(duration,label)->
            InfoAction(stringResource(label),"info_mute_${duration.name}"){vm.updateSettings {it.copy(muteUntil=duration.until())};sheet=""}
        }
    }
    if(sheet=="wallpaper")ModalBottomSheet(onDismissRequest={sheet=""}) {WallpaperPickerScreen(wallpaper,{onWallpaper(it);sheet=""},onDismiss={sheet=""})}
    if(sheet=="alias")AlertDialog(onDismissRequest={sheet=""},title={Text(stringResource(R.string.ui19_alias))},text={OutlinedTextField(alias,{alias=it.take(80)},singleLine=true,label={Text(stringResource(R.string.ui19_alias_hint))},modifier=Modifier.testTag("info_alias_input"))},
        confirmButton={TextButton(onClick={vm.updateSettings {it.copy(alias=alias)};sheet=""},modifier=Modifier.testTag("info_alias_save")){Text(stringResource(R.string.ui19_save))}},dismissButton={TextButton(onClick={sheet=""}){Text(stringResource(R.string.ui19_cancel))}})
    if(sheet=="password")AlertDialog(onDismissRequest={if(!s.busy){sheet="";password=""}},title={Text(stringResource(R.string.ui19_hide))},text={Column {
        OutlinedTextField(password,{password=it;vm.clearPasswordError()},label={Text(stringResource(R.string.ui19_password))},singleLine=true,visualTransformation=PasswordVisualTransformation(),keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Password),modifier=Modifier.testTag("info_password"))
        if(s.passwordError)Text(stringResource(R.string.ui19_wrong),color=MaterialTheme.colorScheme.error)
        if(s.error)Text(stringResource(R.string.ui19_error),color=MaterialTheme.colorScheme.error)
    }},confirmButton={TextButton(enabled=password.isNotEmpty() && !s.busy,onClick={val input=password;password="";vm.hide(input){sheet=""}},modifier=Modifier.testTag("info_hide_confirm")){Text(stringResource(R.string.ui19_apply))}},dismissButton={TextButton(enabled=!s.busy,onClick={sheet="";password=""}){Text(stringResource(R.string.ui19_cancel))}})
    if(sheet=="block")ModalBottomSheet(onDismissRequest={if(!s.busy)sheet=""}) {
        Text(stringResource(R.string.ui19_block,display),Modifier.padding(20.dp),style=MaterialTheme.typography.titleLarge)
        InfoSwitch(stringResource(R.string.ui19_block_messages),blockMessages,"info_block_messages",!s.busy){blockMessages=it}
        InfoSwitch(stringResource(R.string.ui19_block_calls),blockCalls,"info_block_calls",!s.busy){blockCalls=it}
        if(s.error)Text(stringResource(R.string.ui19_error),Modifier.padding(16.dp),color=MaterialTheme.colorScheme.error)
        Button(onClick={vm.blocks(blockMessages,blockCalls){sheet="";onBlocksChanged()}},enabled=!s.busy,modifier=Modifier.padding(16.dp).testTag("info_block_apply")){Text(stringResource(R.string.ui19_apply))}
    }
    if(delete)AlertDialog(onDismissRequest={delete=false},title={Text(stringResource(R.string.ui19_delete_question,display))},text={Text(stringResource(R.string.ui19_delete_detail))},
        confirmButton={TextButton(onClick={vm.updateSettings {it.copy(deleted=true)};delete=false;onDeleted()},modifier=Modifier.testTag("info_delete_confirm"),colors=ButtonDefaults.textButtonColors(contentColor=MaterialTheme.colorScheme.error)){Text(stringResource(R.string.ui19_delete))}},
        dismissButton={TextButton(onClick={delete=false},modifier=Modifier.testTag("info_delete_cancel")){Text(stringResource(R.string.ui19_cancel))}})
}

internal fun mediaLinks(text:String)=Regex("https?://[^\\s<>]+",RegexOption.IGNORE_CASE).findAll(text).map {it.value.trimEnd('.',',',')',']')}.distinct().toList()

@Composable
private fun InfoAction(label:String,tag:String,onClick:()->Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min=56.dp).clickable(onClick=onClick).testTag(tag).padding(horizontal=20.dp,vertical=16.dp),verticalAlignment=Alignment.CenterVertically) {Text(label,Modifier.weight(1f));Icon(Icons.Default.ChevronRight,null)}
}
@Composable
private fun InfoSwitch(label:String,checked:Boolean,tag:String,enabled:Boolean=true,onChange:(Boolean)->Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min=56.dp).padding(horizontal=20.dp),verticalAlignment=Alignment.CenterVertically){Text(label,Modifier.weight(1f));Switch(checked,onChange,enabled=enabled,modifier=Modifier.testTag(tag))}
}

@Composable
private fun DirectInfoAction(icon:androidx.compose.ui.graphics.vector.ImageVector,label:String,tag:String,modifier:Modifier,onClick:()->Unit,enabled:Boolean=true) {
    Column(modifier.heightIn(min=88.dp).clickable(enabled=enabled,role=androidx.compose.ui.semantics.Role.Button,onClick=onClick).testTag(tag),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(8.dp)) {
        Surface(shape=MaterialTheme.shapes.large,color=MaterialTheme.colorScheme.secondaryContainer) {
            Box(Modifier.size(48.dp),contentAlignment=Alignment.Center){Icon(icon,null,tint=MaterialTheme.colorScheme.onSecondaryContainer)}
        }
        Text(label,style=MaterialTheme.typography.labelMedium,textAlign=androidx.compose.ui.text.style.TextAlign.Center)
    }
}
