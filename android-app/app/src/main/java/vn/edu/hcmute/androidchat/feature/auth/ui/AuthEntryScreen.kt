package vn.edu.hcmute.androidchat.feature.auth.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import vn.edu.hcmute.androidchat.R
import vn.edu.hcmute.androidchat.feature.auth.viewmodel.AuthFormMode
import vn.edu.hcmute.androidchat.feature.auth.viewmodel.AuthUiState
import vn.edu.hcmute.androidchat.feature.auth.viewmodel.AuthViewModel

/** UI reference: VISUAL_UNVERIFIED for email/password; Stitch currently exposes OTP/login concepts only. */
@Composable
fun AuthEntryScreen(
    viewModel: AuthViewModel,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsState()

    BackHandler(enabled = state.recoveringPassword || state.mode == AuthFormMode.REGISTER) {
        if(state.recoveringPassword) viewModel.cancelRecovery() else viewModel.setMode(AuthFormMode.LOGIN)
    }

    Scaffold(modifier = modifier.fillMaxSize()) { insets ->
        if (state.isRestoringSession) {
            androidx.compose.foundation.layout.Box(
                modifier = Modifier.fillMaxSize().padding(insets),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        } else if(state.recoveringPassword) {
            PasswordScreen(viewModel,true,viewModel::cancelRecovery,Modifier.padding(insets))
        } else {
            key(state.mode) {
                AuthForm(
                    state = state,
                    onEmailChanged = viewModel::onEmailChanged,
                    onPasswordChanged = viewModel::onPasswordChanged,
                    onUsernameChanged = viewModel::onUsernameChanged,
                    onDisplayNameChanged = viewModel::onDisplayNameChanged,
                    onModeChanged = viewModel::setMode,
                    onSubmit = viewModel::submit,
                    onForgot = viewModel::beginRecovery,
                    onSelectAccount = viewModel::selectAccount,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(insets)
                        .consumeWindowInsets(insets)
                        .imePadding()
                )
            }
        }
    }
}

@Composable
private fun AuthForm(
    state: AuthUiState,
    onEmailChanged: (String) -> Unit,
    onPasswordChanged: (String) -> Unit,
    onUsernameChanged: (String) -> Unit,
    onDisplayNameChanged: (String) -> Unit,
    onModeChanged: (AuthFormMode) -> Unit,
    onSubmit: () -> Unit,
    onForgot: () -> Unit,
    onSelectAccount: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var passwordVisible by remember { mutableStateOf(false) }
    val isRegister = state.mode == AuthFormMode.REGISTER
    val scrollState = rememberScrollState()
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(state.mode) {
        focusManager.clearFocus()
        keyboard?.hide()
        scrollState.scrollTo(0)
    }
    val changeMode: (AuthFormMode) -> Unit = { mode ->
        focusManager.clearFocus()
        keyboard?.hide()
        onModeChanged(mode)
    }

    Box(modifier = modifier, contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .widthIn(max = 480.dp)
                .fillMaxWidth()
                .verticalScroll(scrollState)
                .padding(horizontal = 24.dp, vertical = 32.dp),
            verticalArrangement = Arrangement.Top,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = stringResource(R.string.auth_title),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = stringResource(if (isRegister) R.string.auth_register_subtitle else R.string.auth_login_subtitle),
                modifier = Modifier.padding(top = 8.dp, bottom = 24.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if(!isRegister) SavedAccounts(state,onSelectAccount)
            state.securityNotice?.let { Text(stringResource(securityText(it)), color=MaterialTheme.colorScheme.primary) }

            if (isRegister) {
                OutlinedTextField(
                    value = state.displayName,
                    onValueChange = onDisplayNameChanged,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.auth_display_name)) },
                    singleLine = true,
                    enabled = !state.isLoading,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
                )
                OutlinedTextField(
                    value = state.username,
                    onValueChange = onUsernameChanged,
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                    label = { Text(stringResource(R.string.auth_username)) },
                    singleLine = true,
                    enabled = !state.isLoading,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
                )
            }

            OutlinedTextField(
                value = state.email,
                onValueChange = onEmailChanged,
                modifier = Modifier.fillMaxWidth().padding(top = if (isRegister) 12.dp else 4.dp),
                label = { Text(stringResource(R.string.auth_email)) },
                singleLine = true,
                enabled = !state.isLoading,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next)
            )
            OutlinedTextField(
                value = state.password,
                onValueChange = onPasswordChanged,
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                label = { Text(stringResource(R.string.auth_password)) },
                singleLine = true,
                enabled = !state.isLoading,
                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(
                        onClick = { passwordVisible = !passwordVisible },
                        enabled = !state.isLoading,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = if (passwordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                            contentDescription = stringResource(if (passwordVisible) R.string.auth_password_hide else R.string.auth_password_show),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus(); keyboard?.hide() })
            )

            if (state.registrationSucceeded) {
                Text(
                    text = stringResource(R.string.auth_registration_success),
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            state.validationError?.let { error ->
                Text(
                    text = stringResource(error.toResource()),
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            state.errorMessage?.let { error ->
                Text(
                    text = stringResource(error.toResource()),
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            Button(
                onClick = onSubmit,
                modifier = Modifier.fillMaxWidth().padding(top = 20.dp).heightIn(min = 52.dp),
                enabled = !state.isLoading
            ) {
                if (state.isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Text(stringResource(if (isRegister) R.string.auth_submit_register else R.string.auth_submit_login))
                }
            }

            Spacer(Modifier.height(8.dp))
            if(!isRegister) TextButton(onClick=onForgot,enabled=!state.isLoading) { Text(stringResource(R.string.password_forgot)) }
            TextButton(
                onClick = { changeMode(if (isRegister) AuthFormMode.LOGIN else AuthFormMode.REGISTER) },
                enabled = !state.isLoading,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(if (isRegister) R.string.auth_existing_account_prompt else R.string.auth_create_account_prompt))
            }
        }
    }
}

private fun String.toResource(): Int = when (this) {
    "saved_account_expired" -> R.string.account_expired
    "invalid_email" -> R.string.auth_error_invalid_email
    "password_too_short" -> R.string.auth_error_password_too_short
    "password_too_long" -> R.string.auth_error_password_too_long
    "invalid_display_name" -> R.string.auth_error_invalid_display_name
    "invalid_username" -> R.string.auth_error_invalid_username
    "invalid_credentials" -> R.string.auth_error_invalid_credentials
    "account_already_exists" -> R.string.auth_error_account_exists
    "network_unavailable" -> R.string.auth_error_network
    "service_unavailable" -> R.string.auth_error_service_unavailable
    else -> R.string.auth_error_request_failed
}
