package vn.edu.hcmute.androidchat.feature.chat.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import vn.edu.hcmute.androidchat.R
import vn.edu.hcmute.androidchat.feature.chat.model.ChatMessageFormatter
import vn.edu.hcmute.androidchat.feature.chat.model.MessageType
import vn.edu.hcmute.androidchat.feature.chat.model.MessageUiModel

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

