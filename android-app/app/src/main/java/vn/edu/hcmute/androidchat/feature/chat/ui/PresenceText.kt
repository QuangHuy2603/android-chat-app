package vn.edu.hcmute.androidchat.feature.chat.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import java.time.Instant
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import vn.edu.hcmute.androidchat.R

@Composable
internal fun rememberPresenceTime(): Instant {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val time by produceState(Instant.now(), lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (isActive) { value = Instant.now(); delay(30_000) }
        }
    }
    return time
}

@Composable
internal fun presenceStatusText(online: Boolean, lastSeen: String?, now: Instant): String {
    if (online) return stringResource(R.string.chat_presence_online)
    val context = LocalContext.current
    return ChatTimeFormatter.formatLastSeen(lastSeen,
        yesterdayLabel = stringResource(R.string.chat_date_yesterday), nowInstant = now,
        justNowLabel = stringResource(R.string.media_presence_just_now),
        minutesAgo = { context.resources.getQuantityString(R.plurals.media_presence_minutes, it.toInt(), it) },
        hoursAgo = { context.resources.getQuantityString(R.plurals.media_presence_hours, it.toInt(), it) }
    ) ?: stringResource(R.string.chat_presence_offline)
}
