package vn.edu.hcmute.androidchat.feature.chat.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import vn.edu.hcmute.androidchat.R
import vn.edu.hcmute.androidchat.feature.chat.data.DirectConversationSettings
import vn.edu.hcmute.androidchat.feature.chat.data.MuteDuration

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConversationNotificationSheet(
    settings: DirectConversationSettings,
    onChange: (DirectConversationSettings) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
            Text(stringResource(R.string.ui12_notifications), Modifier.padding(20.dp), style = MaterialTheme.typography.titleLarge)
            if(settings.muteUntil>System.currentTimeMillis()) {
                ListItem(headlineContent = { Text(stringResource(R.string.notify_resume)) }, modifier = Modifier
                    .clickable { onChange(settings.copy(muteUntil=0)); onDismiss() }.testTag("conversation_unmute"))
            }
            ListItem(headlineContent = { Text(stringResource(R.string.ui19_new_messages)) }, trailingContent = {
                Switch(checked = settings.muteUntil <= System.currentTimeMillis(),
                    onCheckedChange = { onChange(settings.copy(muteUntil = if (it) 0 else Long.MAX_VALUE)) }, modifier = Modifier.testTag("group_message_alerts"))
            })
            Text(stringResource(R.string.notify_mute_messages), Modifier.padding(horizontal = 20.dp), style = MaterialTheme.typography.titleSmall)
            listOf(MuteDuration.HOUR to R.string.ui19_hour, MuteDuration.FOUR_HOURS to R.string.ui19_four,
                MuteDuration.MORNING to R.string.ui19_morning, MuteDuration.FOREVER to R.string.ui19_forever).forEach { (duration, label) ->
                ListItem(headlineContent = { Text(stringResource(label)) }, modifier = Modifier
                    .clickable { onChange(settings.copy(muteUntil = duration.until())) }.testTag("group_mute_${duration.name}"))
            }
            HorizontalDivider()
            ListItem(headlineContent = { Text(stringResource(R.string.ui19_incoming)) }, trailingContent = {
                Switch(settings.callAlerts, { onChange(settings.copy(callAlerts = it)) }, modifier = Modifier.testTag("group_call_alerts"))
            })
            Text(stringResource(R.string.notify_separate_hint), Modifier.padding(horizontal = 20.dp), style = MaterialTheme.typography.bodySmall)
            TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.stable_chat_close)) }
        }
    }
}
