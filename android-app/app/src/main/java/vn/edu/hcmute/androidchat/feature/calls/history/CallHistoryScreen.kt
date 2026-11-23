package vn.edu.hcmute.androidchat.feature.calls.history

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import vn.edu.hcmute.androidchat.R
import vn.edu.hcmute.androidchat.feature.auth.ui.UserAvatar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CallHistoryScreen(viewModel: CallHistoryViewModel, avatarBaseUrl: String, onDetails: (String) -> Unit) {
    val state by viewModel.uiState.collectAsState()
    var historyFilterOpen by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(viewModel) { if(!viewModel.uiState.value.loaded) viewModel.load() }
    Scaffold { insets ->
        LazyColumn(Modifier.fillMaxSize().padding(insets).consumeWindowInsets(insets).imePadding().testTag("call_history"),
            contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.calls_recents), style = MaterialTheme.typography.headlineSmall,
                        modifier = Modifier.weight(1f).testTag("calls_content_title"))
                    TextButton(onClick = { viewModel.load() }, enabled = !state.loading) { Text(stringResource(R.string.calls_refresh)) }
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = !state.missed, onClick = { viewModel.filter(false) },
                        modifier = Modifier.testTag("calls_all"), label = { Text(stringResource(R.string.calls_all)) })
                    FilterChip(selected = state.missed, onClick = { viewModel.filter(true) },
                        modifier = Modifier.testTag("calls_missed"), label = { Text(stringResource(R.string.calls_missed)) })
                }
            }
            if (!historyFilterOpen && state.query.isBlank()) item {
                TextButton(onClick = { historyFilterOpen = true }, modifier = Modifier.testTag("calls_history_filter")) {
                    Text(stringResource(R.string.calls_filter_history))
                }
            } else item {
                OutlinedTextField(state.query, viewModel::query, modifier = Modifier.fillMaxWidth().testTag("calls_search"),
                    singleLine = true, label = { Text(stringResource(R.string.calls_search)) },
                    supportingText = { Text(stringResource(R.string.calls_search_scope)) }, trailingIcon = {
                        IconButton(onClick = { viewModel.query(""); historyFilterOpen = false }) {
                            Icon(Icons.Filled.Close, stringResource(R.string.calls_close_filter))
                        }
                    })
            }
            if (state.missed && !state.missedSupported) item { Text(stringResource(R.string.calls_missed_unavailable)) }
            if (state.loading) item { CircularProgressIndicator(Modifier.size(28.dp)) }
            if (state.error) item {
                Text(stringResource(R.string.calls_load_error), color = MaterialTheme.colorScheme.error)
                TextButton(onClick = { viewModel.load(state.items.isNotEmpty() && state.hasMore) }) { Text(stringResource(R.string.calls_retry)) }
            }
            if (state.loaded && !state.loading && !state.error && state.visibleItems.isEmpty()) item {
                Text(stringResource(if(state.query.isNotBlank()) R.string.calls_no_match else R.string.calls_empty), style = MaterialTheme.typography.titleMedium)
                if (state.query.isBlank() && !state.missed) Text(stringResource(R.string.calls_empty_description))
            }
            items(state.visibleItems, key = CallHistoryItem::callId) { item ->
                val title = callTitle(item)
                Row(Modifier.fillMaxWidth().testTag("history_${item.callId}"), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    UserAvatar(item.avatarUrl, title, avatarBaseUrl, size = 48.dp)
                    Column(Modifier.weight(1f)) {
                        Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis,
                            color = if(item.state == "MISSED") MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
                        Text(callType(item), style = MaterialTheme.typography.bodyMedium)
                        Text(stringResource(if(item.direction == "OUTGOING") R.string.calls_outgoing else R.string.calls_incoming) + " · " + callStatus(item.state),
                            style = MaterialTheme.typography.bodySmall)
                        Text(stringResource(R.string.calls_updated, timeLabel(item.updatedAt)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { onDetails(item.callId) }, modifier = Modifier.size(48.dp).testTag("call_details_${item.callId}")) {
                        Icon(Icons.Outlined.Info, contentDescription = stringResource(R.string.calls_details_for, title))
                    }
                }
                HorizontalDivider(Modifier.padding(top = 12.dp))
            }
            if (state.hasMore) item {
                TextButton(onClick = { viewModel.load(true) }, enabled = !state.loading, modifier = Modifier.testTag("calls_more")) { Text(stringResource(R.string.calls_more)) }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CallHistoryDetailsScreen(viewModel: CallHistoryViewModel, callId: String, avatarBaseUrl: String, onBack: () -> Unit) {
    val state by viewModel.uiState.collectAsState()
    LaunchedEffect(callId) { viewModel.detail(callId) }
    DisposableEffect(viewModel) { onDispose { viewModel.closeDetail() } }
    Scaffold(topBar = { TopAppBar(title = { Text(stringResource(R.string.calls_details)) }, navigationIcon = {
        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.chat_back)) }
    }) }) { insets ->
        LazyColumn(Modifier.fillMaxSize().padding(insets).testTag("call_history_details"), contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            if(state.detailLoading) item { CircularProgressIndicator() }
            if(state.detailError) item {
                Text(stringResource(R.string.calls_load_error), color = MaterialTheme.colorScheme.error)
                TextButton(onClick = { viewModel.detail(callId) }) { Text(stringResource(R.string.calls_retry)) }
            }
            state.detail?.let { item ->
                item { UserAvatar(item.avatarUrl, callTitle(item), avatarBaseUrl, size = 64.dp) }
                item { Text(callTitle(item), style = MaterialTheme.typography.headlineSmall) }
                item.username?.let { name -> item { Text("@$name") } }
                item { Text(callType(item)) }
                item { Text(stringResource(if(item.direction == "OUTGOING") R.string.calls_outgoing else R.string.calls_incoming)) }
                item { Text(callStatus(item.state)) }
                item { Text(stringResource(R.string.calls_updated, timeLabel(item.updatedAt))) }
                item { Text(stringResource(R.string.calls_duration_unavailable), color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
    }
}

@Composable private fun callTitle(item: CallHistoryItem) = item.displayName?.takeIf(String::isNotBlank)
    ?: item.username?.takeIf(String::isNotBlank) ?: stringResource(if(item.mode == "GROUP") R.string.calls_unknown_group else R.string.calls_unknown_user)
@Composable private fun callType(item: CallHistoryItem): String {
    val media = stringResource(when(item.media) { "audio" -> R.string.calls_audio; "video" -> R.string.calls_video; else -> R.string.calls_unknown_type })
    return if(item.mode == "GROUP") stringResource(R.string.calls_group, media) else media
}
@Composable private fun callStatus(state: String) = stringResource(when(state) {
    "RINGING" -> R.string.calls_ringing; "ACCEPTED" -> R.string.calls_accepted; "ACTIVE" -> R.string.calls_active
    "DECLINED" -> R.string.calls_declined; "ENDED" -> R.string.calls_ended; "MISSED" -> R.string.calls_missed
    else -> R.string.calls_unknown_status
})
private fun timeLabel(value: String) = runCatching {
    DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm", Locale.getDefault()).withZone(ZoneId.systemDefault()).format(Instant.parse(value))
}.getOrDefault(value)
