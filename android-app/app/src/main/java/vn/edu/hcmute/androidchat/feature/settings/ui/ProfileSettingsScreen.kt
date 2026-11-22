package vn.edu.hcmute.androidchat.feature.settings.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import vn.edu.hcmute.androidchat.R
import vn.edu.hcmute.androidchat.feature.auth.ui.UserAvatar
import vn.edu.hcmute.androidchat.feature.auth.ui.decodeScaledBitmapBytes
import vn.edu.hcmute.androidchat.feature.auth.viewmodel.AuthUiState

/** Existing profile editor. Avatar selection remains a draft until the explicit Save action succeeds. */
@Composable
fun ProfileSettingsScreen(
    uiState: AuthUiState,
    onDisplayNameChanged: (String) -> Unit,
    onBioChanged: (String) -> Unit,
    onSaveProfile: () -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
    avatarBaseUrl: String = "",
    onUploadAvatar: ((ByteArray, String) -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val avatarPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val upload = onUploadAvatar ?: return@rememberLauncherForActivityResult
        scope.launch {
            val bytes = withContext(Dispatchers.IO) {
                decodeScaledBitmapBytes(context.contentResolver, uri)
            }
            if (bytes != null && bytes.isNotEmpty()) upload(bytes, "image/jpeg")
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            SettingsRouteTopBar(
                title = stringResource(R.string.ui13_edit_profile),
                onBackClick = onBackClick,
                titleTag = "settings_edit_profile"
            )
        }
    ) { insets ->
        Column(
            modifier = Modifier.fillMaxSize()
                .padding(insets)
                .verticalScroll(rememberScrollState())
                .testTag("profile_content")
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.Top
        ) {
            val currentUser = uiState.authenticatedUser?.user
            Column(
                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp).testTag("actual_profile"),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                UserAvatar(
                    avatarUrl = currentUser?.avatarUrl,
                    displayName = uiState.profileDisplayName.ifBlank { currentUser?.displayName.orEmpty() },
                    baseUrl = avatarBaseUrl,
                    size = 88.dp,
                    previewBytes = uiState.pendingAvatar?.bytes,
                    modifier = if (onUploadAvatar != null && !uiState.isLoading) {
                        Modifier.clickable { avatarPickerLauncher.launch("image/*") }
                    } else Modifier
                )
                if (onUploadAvatar != null) {
                    androidx.compose.material3.TextButton(
                        onClick = { avatarPickerLauncher.launch("image/*") },
                        enabled = !uiState.isLoading
                    ) { Text(stringResource(R.string.profile_change_avatar)) }
                }
            }
            Text(
                text = currentUser?.email.orEmpty(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedTextField(
                value = uiState.profileDisplayName,
                onValueChange = onDisplayNameChanged,
                modifier = Modifier.fillMaxWidth().testTag("profile_display_name").padding(top = 16.dp),
                label = { Text(stringResource(R.string.profile_display_name)) },
                singleLine = true,
                enabled = !uiState.isLoading
            )
            OutlinedTextField(
                value = uiState.profileBio,
                onValueChange = onBioChanged,
                modifier = Modifier.fillMaxWidth().testTag("profile_bio").padding(top = 12.dp),
                label = { Text(stringResource(R.string.profile_bio)) },
                supportingText = { Text("${uiState.profileBio.length}/160") },
                enabled = !uiState.isLoading,
                minLines = 2,
                maxLines = 4
            )
            uiState.validationError?.let { error ->
                Text(
                    text = stringResource(error.toProfileStringResource()),
                    modifier = Modifier.padding(top = 8.dp),
                    color = MaterialTheme.colorScheme.error
                )
            }
            uiState.errorMessage?.let { error ->
                Text(
                    text = stringResource(error.toProfileStringResource()),
                    modifier = Modifier.padding(top = 8.dp),
                    color = MaterialTheme.colorScheme.error
                )
            }
            if (uiState.profileSaved) {
                Text(
                    text = stringResource(R.string.profile_saved),
                    modifier = Modifier.padding(top = 8.dp),
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Button(
                onClick = onSaveProfile,
                enabled = !uiState.isLoading,
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
            ) {
                if (uiState.isLoading) CircularProgressIndicator(strokeWidth = 2.dp)
                else Text(stringResource(R.string.profile_save))
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

private fun String.toProfileStringResource(): Int = when (this) {
    "invalid_display_name" -> R.string.auth_error_invalid_display_name
    "bio_too_long" -> R.string.auth_error_bio_too_long
    "invalid_credentials" -> R.string.auth_error_invalid_credentials
    "logout_failed" -> R.string.profile_logout_failed
    "network_unavailable" -> R.string.auth_error_network
    "service_unavailable" -> R.string.auth_error_service_unavailable
    else -> R.string.auth_error_request_failed
}
