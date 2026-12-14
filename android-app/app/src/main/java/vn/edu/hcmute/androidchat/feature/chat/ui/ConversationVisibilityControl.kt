package vn.edu.hcmute.androidchat.feature.chat.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import vn.edu.hcmute.androidchat.R
import vn.edu.hcmute.androidchat.feature.chat.viewmodel.DirectInfoViewModel

@Composable
internal fun ConversationVisibilityControl(vm: DirectInfoViewModel, tagPrefix: String = "info", onHidden: () -> Unit = {}) {
    val state by vm.state.collectAsState()
    var confirming by rememberSaveable(state.conversationId) { mutableStateOf(false) }
    var password by remember(state.conversationId) { mutableStateOf("") }
    Column {
        Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.ui19_hide), Modifier.weight(1f))
            Switch(state.settings.hidden, { hidden ->
                if (hidden) {
                    vm.clearPasswordError()
                    password = ""
                    confirming = true
                } else vm.updateSettings { it.copy(hidden = false) }
            }, enabled = !state.busy, modifier = Modifier.testTag("${tagPrefix}_hide"))
        }
        Text(stringResource(R.string.ui19_hide_detail), Modifier.padding(horizontal = 20.dp), style = MaterialTheme.typography.bodySmall)
    }
    if (confirming) AlertDialog(
        onDismissRequest = { if (!state.busy) { confirming = false; password = "" } },
        title = { Text(stringResource(R.string.ui19_hide)) },
        text = { Column {
            OutlinedTextField(password, { password = it; vm.clearPasswordError() },
                label = { Text(stringResource(R.string.ui19_password)) }, singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                modifier = Modifier.testTag("${tagPrefix}_password"))
            if (state.passwordError) Text(stringResource(R.string.ui19_wrong), color = MaterialTheme.colorScheme.error)
            if (state.error) Text(stringResource(R.string.ui19_error), color = MaterialTheme.colorScheme.error)
        } },
        confirmButton = { TextButton(enabled = password.isNotEmpty() && !state.busy, onClick = {
            val input = password
            password = ""
            vm.hide(input) { confirming = false; onHidden() }
        }, modifier = Modifier.testTag("${tagPrefix}_hide_confirm")) { Text(stringResource(R.string.ui19_apply)) } },
        dismissButton = { TextButton(enabled = !state.busy, onClick = { confirming = false; password = "" }) {
            Text(stringResource(R.string.ui19_cancel))
        } }
    )
}
