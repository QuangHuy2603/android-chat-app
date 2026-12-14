package vn.edu.hcmute.androidchat.feature.chat.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import vn.edu.hcmute.androidchat.R
import vn.edu.hcmute.androidchat.ui.theme.LightSearchBarBlue

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DirectChatTopBar(title: String,onBack: () -> Unit,onVoice: () -> Unit,onVideo: () -> Unit,onInfo: () -> Unit,callsEnabled:Boolean=false) {
    ChatRoomTopBar(title,false,onBack,onVoice,onVideo,onInfo,callsEnabled=callsEnabled)
}

/** Shared direct/group chrome; the name region opens the conversation-specific Info destination; the three icon callbacks stay independent. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatRoomTopBar(title:String,isGroup:Boolean,onBack:()->Unit,onVoice:()->Unit,onVideo:()->Unit,onInfo:()->Unit,subtitle:String?=null,avatarUrl:String?=null,avatarBaseUrl:String="",callsEnabled:Boolean=false) {
    val dark=MaterialTheme.colorScheme.background.luminance()<.5f
    val ink=if(dark) MaterialTheme.colorScheme.onPrimaryContainer else Color.White
    TopAppBar(modifier=Modifier.testTag(if(isGroup) "group_chat_topbar" else "direct_chat_topbar"),
        colors=TopAppBarDefaults.topAppBarColors(containerColor=if(dark) MaterialTheme.colorScheme.primaryContainer else LightSearchBarBlue,
            titleContentColor=ink,navigationIconContentColor=ink,actionIconContentColor=ink),
        navigationIcon={ IconButton(onClick=onBack,modifier=Modifier.size(48.dp).testTag("chat_back")) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack,stringResource(R.string.chat_back)) } },
        title={ Box(Modifier.fillMaxWidth().heightIn(min=48.dp).testTag(if(isGroup) "group_chat_info_entry" else "direct_chat_info_entry")
            .clickable(role=Role.Button,onClickLabel=stringResource(if(isGroup) R.string.ui16_group_info else R.string.ui12_info),onClick=onInfo),contentAlignment=Alignment.CenterStart) {
                Row(verticalAlignment=Alignment.CenterVertically, horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                if(!isGroup) vn.edu.hcmute.androidchat.feature.auth.ui.UserAvatar(avatarUrl,title,avatarBaseUrl,36.dp)
                Column {
                    Text(title,maxLines=1,overflow=TextOverflow.Ellipsis,style=MaterialTheme.typography.titleMedium,modifier=Modifier.testTag(if(isGroup) "group_chat_title" else "direct_chat_title"))
                    if (!subtitle.isNullOrBlank()) Text(subtitle, maxLines=1, overflow=TextOverflow.Ellipsis, style=MaterialTheme.typography.labelSmall, modifier=Modifier.testTag("chat_presence_subtitle"))
                }
                }
            } },
        actions={
            if(isGroup || callsEnabled) {
            IconButton(onClick=onVoice,modifier=Modifier.size(48.dp).testTag("chat_voice")) { Icon(Icons.Filled.Call,stringResource(R.string.ui11_voice_call)) }
            IconButton(onClick=onVideo,modifier=Modifier.size(48.dp).testTag("chat_video")) { Icon(Icons.Filled.Videocam,stringResource(R.string.ui11_video_call)) }
            }
        })
}
