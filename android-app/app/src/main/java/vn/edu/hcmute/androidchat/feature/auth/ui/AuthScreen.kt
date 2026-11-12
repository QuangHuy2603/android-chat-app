package vn.edu.hcmute.androidchat.feature.auth.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.safeDrawingPadding
import vn.edu.hcmute.androidchat.R
import vn.edu.hcmute.androidchat.feature.auth.viewmodel.AuthUiState

/** Temporary AUTH UI pending visual verification against the team's Stitch screens. */
@Composable
fun AuthScreen(state: AuthUiState, onSubmit: (String, String, String?, Boolean) -> Unit) {
    if (state.isCheckingSession) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator()
        }
        return
    }

    val focusManager = LocalFocusManager.current
    var isRegister by rememberSaveable { mutableStateOf(false) }
    var displayName by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    // Passwords are deliberately kept only in memory, never in Android saved state.
    var password by remember { mutableStateOf("") }

    val isEmailValid = EMAIL_REGEX.matches(email.trim())
    val isPasswordValid = password.length in 8..128
    val isDisplayNameValid = !isRegister || displayName.trim().length in 1..80
    val canSubmit = !state.isLoading && isEmailValid && isPasswordValid && isDisplayNameValid

    fun triggerSubmit() {
        if (canSubmit) {
            focusManager.clearFocus()
            onSubmit(email.trim(), password, displayName.trim().takeIf { isRegister }, isRegister)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 32.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = stringResource(if (isRegister) R.string.auth_register_title else R.string.auth_login_title),
            style = MaterialTheme.typography.headlineMedium
        )

        if (isRegister) {
            OutlinedTextField(
                value = displayName,
                onValueChange = { if (it.length <= 80) displayName = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 20.dp),
                label = { Text(stringResource(R.string.auth_display_name)) },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Text,
                    imeAction = ImeAction.Next
                ),
                singleLine = true
            )
        }

        OutlinedTextField(
            value = email,
            onValueChange = { if (it.length <= 254) email = it },
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp),
            label = { Text(stringResource(R.string.auth_email)) },
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Email,
                imeAction = ImeAction.Next
            ),
            singleLine = true
        )

        OutlinedTextField(
            value = password,
            onValueChange = { if (it.length <= 128) password = it },
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp),
            label = { Text(stringResource(R.string.auth_password)) },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Done
            ),
            keyboardActions = KeyboardActions(
                onDone = { triggerSubmit() }
            ),
            singleLine = true
        )

        val errorText = when {
            state.errorRes != null -> stringResource(state.errorRes)
            state.errorMessage != null -> state.errorMessage
            else -> null
        }

        if (errorText != null) {
            Text(
                text = errorText,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 12.dp)
            )
        }

        Button(
            onClick = { triggerSubmit() },
            enabled = canSubmit,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 20.dp)
        ) {
            if (state.isLoading) {
                CircularProgressIndicator(
                    color = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.padding(2.dp)
                )
            } else {
                Text(stringResource(if (isRegister) R.string.auth_register_action else R.string.auth_login_action))
            }
        }

        TextButton(
            onClick = {
                isRegister = !isRegister
                password = ""
            },
            enabled = !state.isLoading,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp)
        ) {
            Text(stringResource(if (isRegister) R.string.auth_switch_to_login else R.string.auth_switch_to_register))
        }
    }
}

private val EMAIL_REGEX = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
