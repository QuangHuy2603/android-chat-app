package vn.edu.hcmute.androidchat.feature.search.ui

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.ui.Alignment
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import vn.edu.hcmute.androidchat.R

/** Navigation entry only: editable text and keyboard focus belong to UnifiedSearchScreen. */
@Composable
fun SearchEntry(onClick: () -> Unit, modifier: Modifier = Modifier,
    contentColor: Color = MaterialTheme.colorScheme.onSurface) {
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().heightIn(min = 48.dp).semantics { role = Role.Button },
        color = Color.Transparent,
        contentColor = contentColor,
    ) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(20.dp), tint = contentColor)
        Text(
            stringResource(R.string.chat_search_hint),
            color = contentColor,
        )
        }
    }
}
