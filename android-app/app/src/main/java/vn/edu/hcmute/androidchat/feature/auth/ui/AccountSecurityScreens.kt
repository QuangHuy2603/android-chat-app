package vn.edu.hcmute.androidchat.feature.auth.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import vn.edu.hcmute.androidchat.R
import vn.edu.hcmute.androidchat.feature.auth.viewmodel.AuthUiState
import vn.edu.hcmute.androidchat.feature.auth.viewmodel.AuthViewModel

@Composable
fun SavedAccounts(state: AuthUiState, onSelect: (Long) -> Unit) {
    if (state.savedAccounts.isNotEmpty()) {
        Text(stringResource(R.string.account_saved_title), style=MaterialTheme.typography.titleMedium)
        state.savedAccounts.forEach { user ->
            val active = state.authenticatedUser?.user?.id == user.id
            OutlinedButton(onClick={ onSelect(user.id) }, enabled=!state.isLoading && !active, modifier=Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) {
                    Text(user.displayName)
                    Text(user.email ?: "@${user.username}", style=MaterialTheme.typography.bodySmall)
                }
                if(active) Text(stringResource(R.string.account_current))
            }
        }
    }
}

@Composable
fun AccountManagerScreen(vm: AuthViewModel, onBack: () -> Unit, onSelect: (Long) -> Unit, onAdd: () -> Unit) {
    val state by vm.uiState.collectAsState()
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement=Arrangement.spacedBy(12.dp)) {
        TextButton(onClick=onBack, enabled=!state.isLoading) { Text(stringResource(R.string.chat_back)) }
        Text(stringResource(R.string.account_switch_title), style=MaterialTheme.typography.headlineSmall)
        Text(stringResource(R.string.account_saved_hint))
        SavedAccounts(state,onSelect)
        Button(onClick=onAdd,enabled=!state.isLoading,modifier=Modifier.fillMaxWidth()) { Text(stringResource(R.string.account_add)) }
        if(state.isLoading) CircularProgressIndicator()
        SecurityMessages(state)
    }
}

@Composable
fun PasswordScreen(vm: AuthViewModel, recovery: Boolean, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val state by vm.uiState.collectAsState()
    Column(modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding().verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement=Arrangement.spacedBy(12.dp)) {
        TextButton(onClick=onBack,enabled=!state.isLoading) { Text(stringResource(R.string.chat_back)) }
        Text(stringResource(if(recovery) R.string.password_forgot else R.string.password_change), style=MaterialTheme.typography.headlineSmall)
        if(recovery) {
            OutlinedTextField(state.email,vm::onEmailChanged, label={ Text(stringResource(R.string.auth_email)) },singleLine=true,
                enabled=!state.isLoading && state.recoveryId==null,modifier=Modifier.fillMaxWidth())
            Text(stringResource(R.string.password_recovery_hint))
            OutlinedButton(onClick=vm::requestRecovery,enabled=!state.isLoading,modifier=Modifier.fillMaxWidth()) {
                Text(stringResource(if(state.recoveryId==null) R.string.password_send_code else R.string.password_resend_code))
            }
            if(state.recoveryId!=null) {
                OutlinedTextField(state.recoveryCode,vm::onRecoveryCodeChanged,label={ Text(stringResource(R.string.password_code)) },singleLine=true,
                    enabled=!state.isLoading,modifier=Modifier.fillMaxWidth())
            }
        } else {
            SecretField(state.currentPassword,vm::onCurrentPasswordChanged,R.string.password_current,!state.isLoading)
        }
        if(!recovery || state.recoveryId!=null) {
            SecretField(state.newPassword,vm::onNewPasswordChanged,R.string.password_new,!state.isLoading)
            SecretField(state.confirmPassword,vm::onConfirmPasswordChanged,R.string.password_confirm,!state.isLoading)
            Text(stringResource(R.string.password_rule),style=MaterialTheme.typography.bodySmall)
            Button(onClick={ if(recovery) vm.resetPassword() else vm.changePassword() },enabled=!state.isLoading,modifier=Modifier.fillMaxWidth()) {
                Text(stringResource(if(recovery) R.string.password_reset else R.string.password_change))
            }
        }
        if(state.isLoading) CircularProgressIndicator()
        SecurityMessages(state)
    }
}

@Composable private fun SecretField(value: String,onValue: (String)->Unit,label: Int,enabled: Boolean) {
    OutlinedTextField(value,onValue,label={ Text(stringResource(label)) },singleLine=true,enabled=enabled,
        visualTransformation=PasswordVisualTransformation(),modifier=Modifier.fillMaxWidth(),
        keyboardOptions=androidx.compose.foundation.text.KeyboardOptions(keyboardType=androidx.compose.ui.text.input.KeyboardType.Password))
}

@Composable fun SecurityMessages(state: AuthUiState) {
    (state.validationError ?: state.errorMessage)?.let { Text(stringResource(securityText(it)),color=MaterialTheme.colorScheme.error) }
    state.securityNotice?.let { Text(stringResource(securityText(it)),color=MaterialTheme.colorScheme.primary) }
}

internal fun securityText(key: String): Int = when(key) {
    "password_mismatch" -> R.string.password_mismatch
    "wrong_current_password" -> R.string.password_wrong_current
    "invalid_recovery_code" -> R.string.password_invalid_code
    "security_rate_limited" -> R.string.password_rate_limited
    "recovery_unavailable" -> R.string.password_delivery_unavailable
    "recovery_sent" -> R.string.password_recovery_sent
    "password_reset_success" -> R.string.password_reset_success
    "password_changed_success" -> R.string.password_changed_success
    "saved_account_expired" -> R.string.account_expired
    "invalid_email" -> R.string.auth_error_invalid_email
    "password_too_short" -> R.string.auth_error_password_too_short
    "password_too_long" -> R.string.auth_error_password_too_long
    "invalid_credentials" -> R.string.auth_error_invalid_credentials
    "network_unavailable" -> R.string.auth_error_network
    "service_unavailable" -> R.string.auth_error_service_unavailable
    else -> R.string.auth_error_request_failed
}
