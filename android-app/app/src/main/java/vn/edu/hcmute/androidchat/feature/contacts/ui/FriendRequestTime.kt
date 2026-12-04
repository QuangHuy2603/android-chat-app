package vn.edu.hcmute.androidchat.feature.contacts.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import kotlinx.coroutines.delay
import vn.edu.hcmute.androidchat.R
import vn.edu.hcmute.androidchat.feature.contacts.model.RequestAgeUnit
import vn.edu.hcmute.androidchat.feature.contacts.model.friendRequestAge

@Composable
internal fun FriendRequestTime(createdAt: String) {
    val age by produceState(friendRequestAge(createdAt), createdAt) {
        while (true) {
            value = friendRequestAge(createdAt)
            delay(30_000)
        }
    }
    val current = age ?: return
    val text = when (current.unit) {
        RequestAgeUnit.NOW -> stringResource(R.string.friend_time_now)
        RequestAgeUnit.MINUTES -> pluralStringResource(R.plurals.friend_time_minutes, current.count, current.count)
        RequestAgeUnit.HOURS -> pluralStringResource(R.plurals.friend_time_hours, current.count, current.count)
        RequestAgeUnit.DAYS -> pluralStringResource(R.plurals.friend_time_days, current.count, current.count)
    }
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
