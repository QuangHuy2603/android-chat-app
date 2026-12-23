package vn.edu.hcmute.androidchat.feature.settings.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import vn.edu.hcmute.androidchat.R
import vn.edu.hcmute.androidchat.feature.auth.model.User
import vn.edu.hcmute.androidchat.feature.auth.ui.UserAvatar
import vn.edu.hcmute.androidchat.ui.theme.LightSearchBarBlue

/** Authenticated owner's saved profile only. No edit/picker/repository side effects. */
@Composable
fun ProfileScreen(user: User?,avatarBaseUrl:String="",personalFields:Map<String,vn.edu.hcmute.androidchat.feature.settings.PersonalField> = emptyMap(),hideEmptyFields:Boolean=false,actions:(@Composable ()->Unit)?=null) {
    val displayName=user?.displayName?.takeIf{it.isNotBlank()} ?: user?.username.orEmpty()
    val hasSharedDetails = listOf("livingPlace", "hometown", "birthDate", "relationshipStatus", "gender", "workplace", "occupation")
        .any { !personalFields[it]?.value.isNullOrBlank() }
    LazyColumn(Modifier.fillMaxSize().testTag("profile_v1_content"),contentPadding=PaddingValues(bottom=24.dp)) {
        item {
            Column(Modifier.fillMaxWidth().padding(horizontal=24.dp,vertical=24.dp),horizontalAlignment=Alignment.CenterHorizontally,
                verticalArrangement=Arrangement.spacedBy(12.dp)) {
                UserAvatar(user?.avatarUrl,displayName,avatarBaseUrl,96.dp,modifier=Modifier.testTag("profile_v1_avatar"))
                Text(displayName,style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.SemiBold,
                    textAlign=androidx.compose.ui.text.style.TextAlign.Center,maxLines=3,overflow=TextOverflow.Ellipsis,modifier=Modifier.testTag("profile_v1_name"))
                user?.bio?.takeIf{it.isNotBlank()}?.let { bio ->
                    Text(bio,style=MaterialTheme.typography.bodyMedium,color=MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign=androidx.compose.ui.text.style.TextAlign.Center,modifier=Modifier.testTag("profile_v1_bio"))
                }
            }
        }
        if(actions!=null) item { actions() }
        if (hideEmptyFields && user?.bio.isNullOrBlank() && !hasSharedDetails) {
            item {
                Surface(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).testTag("profile_empty_details"),
                    shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceVariant) {
                    Text(stringResource(R.string.profile_no_shared_details), modifier = Modifier.padding(20.dp),
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        if(!hideEmptyFields || listOf("livingPlace","hometown","birthDate","relationshipStatus","gender").any { !personalFields[it]?.value.isNullOrBlank() }) {
        item { HorizontalDivider(Modifier.padding(horizontal=20.dp)) }
        item {
            Column(Modifier.fillMaxWidth().padding(horizontal=20.dp,vertical=16.dp).testTag("profile_personal_info")) {
                Text(stringResource(R.string.ui13_personal_information),style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.SemiBold,
                    modifier=Modifier.padding(bottom=12.dp))
                if(!hideEmptyFields || !personalFields["livingPlace"]?.value.isNullOrBlank()) ProfileInformationRow(Icons.Filled.LocationOn,R.string.ui13_lives_in,personalFields["livingPlace"]?.value)
                if(!hideEmptyFields || !personalFields["hometown"]?.value.isNullOrBlank()) ProfileInformationRow(Icons.Filled.Home,R.string.ui13_hometown,personalFields["hometown"]?.value)
                if(!hideEmptyFields || !personalFields["birthDate"]?.value.isNullOrBlank()) ProfileInformationRow(Icons.Filled.Cake,R.string.ui13_birthday,personalFields["birthDate"]?.value)
                if(!hideEmptyFields || !personalFields["relationshipStatus"]?.value.isNullOrBlank()) ProfileInformationRow(Icons.Filled.FavoriteBorder,R.string.ui13_relationship,personalFields["relationshipStatus"]?.value)
                if(!hideEmptyFields || !personalFields["gender"]?.value.isNullOrBlank()) ProfileInformationRow(Icons.Filled.PersonOutline,R.string.ui13_gender,personalFields["gender"]?.value)
            }
        }
        }
        if(!hideEmptyFields || listOf("workplace","occupation").any { !personalFields[it]?.value.isNullOrBlank() }) {
        item { HorizontalDivider(Modifier.padding(horizontal=20.dp)) }
        item {
            Column(Modifier.fillMaxWidth().padding(horizontal=20.dp,vertical=16.dp).testTag("profile_work")) {
                Text(stringResource(R.string.ui13_work),style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.SemiBold,
                    modifier=Modifier.padding(bottom=12.dp))
                if(!hideEmptyFields || !personalFields["workplace"]?.value.isNullOrBlank()) ProfileInformationRow(Icons.Filled.Business,R.string.ui13_workplace,personalFields["workplace"]?.value)
                if(!hideEmptyFields || !personalFields["occupation"]?.value.isNullOrBlank()) ProfileInformationRow(Icons.Filled.WorkOutline,R.string.ui13_occupation,personalFields["occupation"]?.value)
            }
        }
        }
    }
}

@Composable
private fun ProfileInformationRow(icon:ImageVector,label:Int,value:String?) {
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    Row(Modifier.fillMaxWidth().heightIn(min=64.dp).padding(vertical=10.dp),verticalAlignment=Alignment.Top,
        horizontalArrangement=Arrangement.spacedBy(16.dp)) {
        Icon(icon,null,modifier=Modifier.padding(top=2.dp).size(22.dp),tint=MaterialTheme.colorScheme.onSurfaceVariant)
        Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)) {
            Text(stringResource(label),style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
            val text = when(value) {
                "SINGLE" -> stringResource(R.string.ui14_single)
                "IN_RELATIONSHIP" -> stringResource(R.string.ui14_relationship)
                "MARRIED" -> stringResource(R.string.ui14_married)
                "MALE" -> stringResource(R.string.ui14_male)
                "FEMALE" -> stringResource(R.string.ui14_female)
                "OTHER" -> stringResource(R.string.ui14_other)
                else -> if(label==R.string.ui13_birthday && !value.isNullOrBlank()) runCatching {
                    java.time.LocalDate.parse(value).format(java.time.format.DateTimeFormatter.ofLocalizedDate(java.time.format.FormatStyle.MEDIUM).withLocale(locale))
                }.getOrDefault(value) else value
            }
            Text(text?.takeIf { it.isNotBlank() } ?: stringResource(R.string.ui13_not_provided),style=MaterialTheme.typography.bodyLarge)
        }
    }
}

/** Center is the entire screen, with equal reserved margins on both sides of the identity. */
@Composable
fun ProfileTopBar(username:String,onSettings:()->Unit,onSwitchAccount:()->Unit={}) {
    val dark=MaterialTheme.colorScheme.background.luminance()<.5f
    val ink=if(dark) MaterialTheme.colorScheme.onPrimaryContainer else Color.White
    Surface(color=if(dark) MaterialTheme.colorScheme.primaryContainer else LightSearchBarBlue,
        contentColor=ink,modifier=Modifier.testTag("profile_topbar")) {
        Box(Modifier.fillMaxWidth().statusBarsPadding().heightIn(min=56.dp)) {
            Row(Modifier.align(Alignment.Center).padding(horizontal=64.dp)
                .clip(RoundedCornerShape(20.dp))
                .clickable(onClick=onSwitchAccount)
                .padding(horizontal=12.dp,vertical=8.dp)
                .testTag("profile_username_cluster"),
                verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                Text(username,style=MaterialTheme.typography.titleMedium,maxLines=1,overflow=TextOverflow.Ellipsis,
                    modifier=Modifier.weight(1f,fill=false).testTag("profile_username"))
                Icon(Icons.Filled.ExpandMore,null,modifier=Modifier.size(20.dp))
            }
            IconButton(onClick=onSettings,modifier=Modifier.align(Alignment.CenterEnd).padding(end=8.dp).size(48.dp).testTag("profile_settings")) {
                Icon(Icons.Filled.Settings,stringResource(R.string.ui13_settings))
            }
        }
    }
}
