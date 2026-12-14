package vn.edu.hcmute.androidchat.feature.settings.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import vn.edu.hcmute.androidchat.R
import vn.edu.hcmute.androidchat.feature.auth.viewmodel.AuthUiState
import vn.edu.hcmute.androidchat.feature.settings.model.AppLanguage
import vn.edu.hcmute.androidchat.feature.settings.model.AppThemePreference
import vn.edu.hcmute.androidchat.ui.theme.LightSearchBarBlue

/** Main account settings list. Preview-only rows intentionally have no click action. */
@Composable
fun SettingsScreen(
    displayName: String,
    uiState: AuthUiState,
    onBackClick: () -> Unit,
    onAvatarClick: () -> Unit,
    onBioClick: () -> Unit,
    onPrivacyClick: () -> Unit,
    onAppearanceLanguageClick: () -> Unit,
    onLogout: () -> Unit,
    onPersonalInformationClick: () -> Unit = {},
    onQrClick:()->Unit = {},
    onNameClick:()->Unit = {},
    onPasswordClick: () -> Unit = {},
    onAccountsClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var confirmLogout by rememberSaveable { mutableStateOf(false) }
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            SettingsRouteTopBar(
                title = displayName,
                onBackClick = onBackClick,
                titleTag = "settings_user_name"
            )
        }
    ) { insets ->
        Column(
            modifier = Modifier.fillMaxSize()
                .padding(insets)
                .testTag("settings_screen")
                .padding(top = 12.dp, bottom = 8.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
            ) {
                SettingsMenuRow(
                    title = R.string.ui13_personal_information,
                    onClick = onPersonalInformationClick,
                    tag = "settings_entry_information"
                )
                HorizontalDivider(Modifier.padding(horizontal = 20.dp))
                SettingsMenuRow(
                    title = R.string.ui131_change_avatar,
                    onClick = onAvatarClick,
                    tag = "settings_entry_avatar"
                )
                HorizontalDivider(Modifier.padding(horizontal = 20.dp))
                SettingsMenuRow(
                    title = R.string.ui131_update_bio,
                    onClick = onBioClick,
                    tag = "settings_entry_bio"
                )

                Spacer(Modifier.height(18.dp))
                SettingsSectionTitle(R.string.ui13_settings)
                SettingsMenuRow(
                    title = R.string.ui131_my_qr,
                    onClick = onQrClick,
                    tag = "settings_entry_qr"
                )
                HorizontalDivider(Modifier.padding(horizontal = 20.dp))
                SettingsMenuRow(
                    title = R.string.ui131_privacy,
                    onClick = onPrivacyClick,
                    tag = "settings_entry_privacy"
                )
                HorizontalDivider(Modifier.padding(horizontal = 20.dp))
                SettingsMenuRow(
                    title = R.string.ui17_name,
                    onClick = onNameClick,
                    tag = "settings_entry_account"
                )
                HorizontalDivider(Modifier.padding(horizontal = 20.dp))
                SettingsMenuRow(
                    title = R.string.ui131_appearance_language,
                    onClick = onAppearanceLanguageClick,
                    tag = "settings_entry_appearance_language"
                )
                HorizontalDivider(Modifier.padding(horizontal = 20.dp))
                SettingsMenuRow(title=R.string.password_change,onClick=onPasswordClick,tag="settings_change_password")
                HorizontalDivider(Modifier.padding(horizontal = 20.dp))
                SettingsMenuRow(title=R.string.account_switch_title,onClick=onAccountsClick,tag="settings_accounts")

                uiState.errorMessage?.let { error ->
                    Text(
                        text = stringResource(error.toSettingsStringResource()),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            HorizontalDivider(Modifier.padding(horizontal = 20.dp))
            Row(
                modifier = Modifier.fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .clickable(enabled = !uiState.isLoading, role = Role.Button) { confirmLogout = true }
                    .testTag("settings_logout")
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.ui131_logout),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.weight(1f)
                )
                Icon(Icons.Filled.ChevronRight, null, tint = MaterialTheme.colorScheme.error)
            }
        }
    }

    if (confirmLogout) {
        AlertDialog(
            modifier = Modifier.testTag("settings_logout_dialog"),
            onDismissRequest = { confirmLogout = false },
            title = { Text(stringResource(R.string.ui131_logout_confirmation)) },
            confirmButton = {
                TextButton(
                    enabled = !uiState.isLoading,
                    onClick = {
                        confirmLogout = false
                        onLogout()
                    }
                ) { Text(stringResource(R.string.ui131_logout)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmLogout = false }) {
                    Text(stringResource(R.string.profile_logout_cancel))
                }
            }
        )
    }
}

/** DataStore-backed preference controls; caller owns persistence and theme recreation. */
@Composable
fun AppearanceLanguageScreen(
    themePreference: AppThemePreference,
    onThemePreferenceChanged: (AppThemePreference) -> Unit,
    languagePreference: AppLanguage,
    onLanguagePreferenceChanged: (AppLanguage) -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            SettingsRouteTopBar(
                title = stringResource(R.string.ui131_appearance_language),
                onBackClick = onBackClick,
                titleTag = "appearance_language_title"
            )
        }
    ) { insets ->
        Column(
            modifier = Modifier.fillMaxSize()
                .padding(insets)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 20.dp)
                .testTag("appearance_language_screen"),
            verticalArrangement = Arrangement.Top
        ) {
            Text(stringResource(R.string.profile_theme_title), style = MaterialTheme.typography.titleLarge)
            Column(Modifier.selectableGroup().testTag("settings_theme_options")) {
                AppThemePreference.entries.forEach { preference ->
                    PreferenceRow(
                        selected = themePreference == preference,
                        label = stringResource(preference.toThemeStringResource()),
                        tag = "settings_theme_${preference.name.lowercase()}",
                        onClick = { onThemePreferenceChanged(preference) }
                    )
                }
            }
            Spacer(Modifier.height(20.dp))
            Text(stringResource(R.string.profile_language_title), style = MaterialTheme.typography.titleLarge)
            Column(Modifier.selectableGroup().testTag("profile_language_options")) {
                AppLanguage.entries.forEach { language ->
                    PreferenceRow(
                        selected = languagePreference == language,
                        label = stringResource(language.toLanguageStringResource()),
                        tag = "settings_language_${language.name.lowercase()}",
                        onClick = { onLanguagePreferenceChanged(language) }
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionTitle(title: Int) {
    Text(
        text = stringResource(title),
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 4.dp)
    )
}

@Composable
private fun SettingsMenuRow(
    title: Int,
    tag: String,
    onClick: (() -> Unit)? = null,
    previewOnly: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth()
            .heightIn(min = 56.dp)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .testTag(tag)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(title),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        if (previewOnly) {
            Text(
                text = stringResource(R.string.ui131_preview_only),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("${tag}_preview")
            )
        } else if (onClick != null) {
            Icon(
                imageVector = Icons.Filled.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun PreferenceRow(selected: Boolean, label: String, tag: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth()
            .heightIn(min = 52.dp)
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
            .testTag(tag)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(label, modifier = Modifier.padding(start = 8.dp))
    }
}

@Composable
internal fun settingsBarPalette():Pair<Color,Color> {
    val dark=MaterialTheme.colorScheme.background.luminance()<0.5f
    return (if(dark)MaterialTheme.colorScheme.primaryContainer else LightSearchBarBlue) to
        (if(dark)MaterialTheme.colorScheme.onPrimaryContainer else Color.White)
}

@Composable
internal fun SettingsRouteTopBar(title: String, onBackClick: () -> Unit, titleTag: String) {
    val (background,foreground)=settingsBarPalette()
    Surface(color = background, contentColor = foreground) {
        Row(
            modifier = Modifier.fillMaxWidth().statusBarsPadding()
                .heightIn(min = 56.dp).padding(end = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBackClick, modifier = Modifier.heightIn(min = 48.dp).testTag("settings_back")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.chat_back))
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(start = 8.dp).testTag(titleTag)
            )
        }
    }
}

private fun AppThemePreference.toThemeStringResource(): Int = when (this) {
    AppThemePreference.SYSTEM -> R.string.profile_theme_system
    AppThemePreference.LIGHT -> R.string.profile_theme_light
    AppThemePreference.DARK -> R.string.profile_theme_dark
}

private fun AppLanguage.toLanguageStringResource(): Int = when (this) {
    AppLanguage.SYSTEM -> R.string.profile_language_system
    AppLanguage.VIETNAMESE -> R.string.profile_language_vietnamese
    AppLanguage.ENGLISH -> R.string.profile_language_english
}

private fun String.toSettingsStringResource(): Int = when (this) {
    "logout_failed" -> R.string.profile_logout_failed
    "network_unavailable" -> R.string.auth_error_network
    "service_unavailable" -> R.string.auth_error_service_unavailable
    else -> R.string.auth_error_request_failed
}
