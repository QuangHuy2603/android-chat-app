package vn.edu.hcmute.androidchat.feature.settings.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import vn.edu.hcmute.androidchat.R
import vn.edu.hcmute.androidchat.feature.auth.ui.UserAvatar
import vn.edu.hcmute.androidchat.feature.contacts.viewmodel.ContactsViewModel
import vn.edu.hcmute.androidchat.feature.settings.ProfileToolsState

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun CommunicationPrivacyScreen(state:ProfileToolsState,contacts:ContactsViewModel,baseUrl:String,onPatch:(String,String)->Unit,onUnblock:(Long,String)->Unit,onReload:()->Unit,onBack:()->Unit,onProfileClick:((vn.edu.hcmute.androidchat.feature.auth.model.User)->Unit)?=null) {
    var sheet by rememberSaveable {mutableStateOf<String?>(null)}
    var channel by rememberSaveable {mutableStateOf<String?>(null)}
    val phone by contacts.uiState.collectAsState()
    LaunchedEffect(Unit){contacts.loadConnections()}
    BackHandler(channel!=null){channel=null}
    fun title(key:String)=when(key){"readReceipts"->R.string.ui17_read;"messages"->R.string.ui17_allow_messages;else->R.string.ui17_allow_calls}
    @Composable fun valueLabel(value:String)=stringResource(when(value){"true"->R.string.ui17_on;"false"->R.string.ui17_off;"FRIENDS"->R.string.ui14_friends;"CONTACTS"->R.string.ui17_contacts;else->R.string.ui17_everyone})
    Scaffold(topBar={SettingsRouteTopBar(stringResource(if(channel==null)R.string.ui17_privacy else if(channel=="messages")R.string.ui17_block_messages else R.string.ui17_block_calls),{if(channel!=null)channel=null else onBack()},"privacy_title")}) {padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).testTag(if(channel==null)"privacy_main" else "blocked_$channel").padding(bottom=24.dp)) {
            if(state.loading)CircularProgressIndicator(Modifier.padding(20.dp))
            if(state.failed){Text(stringResource(R.string.ui14_error),color=MaterialTheme.colorScheme.error,modifier=Modifier.padding(20.dp));TextButton(onClick=onReload){Text(stringResource(R.string.ui14_retry))}}
            if(channel!=null) {
                val users=if(channel=="messages")state.blockedMessages else state.blockedCalls
                if(users.isEmpty())Text(stringResource(R.string.ui17_empty),Modifier.padding(20.dp))
                users.forEach {user ->ListItem(headlineContent={Text(user.displayName)},leadingContent={UserAvatar(user.avatarUrl,user.displayName,baseUrl=baseUrl,size=48.dp)},trailingContent={TextButton(enabled=!state.loading,onClick={onUnblock(user.id,channel!!)} ){Text(stringResource(R.string.contacts_unblock_user))}})}
            }else {
                PrivacyHeading(R.string.ui17_messages_calls)
                listOf("readReceipts","messages","calls").forEach {key ->ListItem(headlineContent={Text(stringResource(title(key)))},trailingContent={Text(valueLabel(if(key=="calls") "FRIENDS" else state.privacy[key].orEmpty()),color=MaterialTheme.colorScheme.primary)},modifier=Modifier.clickable(enabled=!state.loading && state.privacy.isNotEmpty()){sheet=key}.testTag("privacy_$key"));HorizontalDivider(Modifier.padding(horizontal=20.dp))}
                PrivacyHeading(R.string.ui17_block)
                listOf("messages","calls").forEach {key ->ListItem(headlineContent={Text(stringResource(if(key=="messages")R.string.ui17_block_messages else R.string.ui17_block_calls))},modifier=Modifier.clickable {channel=key}.testTag("open_blocked_$key"))}
                PrivacyHeading(R.string.ui17_sources)
                ListItem(headlineContent={Text(stringResource(R.string.contacts_phone_discovery_label))},supportingContent={Text(stringResource(if(phone.phoneDiscovery?.phoneVerified==true)R.string.contacts_phone_verified else R.string.contacts_phone_not_verified))},trailingContent={Switch(checked=phone.phoneDiscovery?.discoverable==true,onCheckedChange=contacts::setPhoneDiscoverable,enabled=phone.phoneDiscovery?.phoneVerified==true && !phone.isUpdatingPhoneDiscovery,modifier=Modifier.testTag("privacy_discoverability"))})
                if(phone.phoneDiscovery?.phoneVerified!=true)Column(Modifier.padding(horizontal=20.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(phone.verificationPhone,contacts::onVerificationPhoneChanged,label={Text(stringResource(R.string.contacts_verification_phone_hint))},singleLine=true,modifier=Modifier.fillMaxWidth(),enabled=!phone.isRequestingPhoneVerification && !phone.isVerifyingPhone)
                    OutlinedButton(onClick=contacts::requestPhoneVerification,enabled=!phone.isRequestingPhoneVerification && !phone.isVerifyingPhone){Text(stringResource(R.string.contacts_request_phone_code))}
                    if (phone.phoneVerificationDemoMode) Text(stringResource(R.string.phone_demo_hint), style=MaterialTheme.typography.bodySmall)
                    else phone.developmentPhoneVerificationCode?.let {code ->Text(stringResource(R.string.contacts_development_phone_code,code),style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.tertiary)}
                    if(phone.phoneVerificationCodeRequested){OutlinedTextField(phone.verificationCode,contacts::onVerificationCodeChanged,label={Text(stringResource(R.string.contacts_verification_code_hint))},singleLine=true,modifier=Modifier.fillMaxWidth());TextButton(onClick=contacts::verifyPhone,enabled=phone.verificationCode.length==6 && !phone.isVerifyingPhone){Text(stringResource(R.string.contacts_verify_phone_action))}}
                }
                phone.errorMessage?.let {Text(stringResource(R.string.ui14_error),color=MaterialTheme.colorScheme.error,modifier=Modifier.padding(20.dp))}
                listOf("qrRequests" to R.string.ui17_qr_source,"commonGroupRequests" to R.string.ui17_group_source,"contactCardRequests" to R.string.ui17_card_source).forEach {(key,label)->ListItem(headlineContent={Text(stringResource(label))},trailingContent={Switch(checked=state.privacy[key]=="true",onCheckedChange={onPatch(key,it.toString())},enabled=!state.loading && state.privacy.isNotEmpty(),modifier=Modifier.testTag("privacy_$key"))})}
                Text(stringResource(R.string.ui17_sources_note),style=MaterialTheme.typography.bodySmall,modifier=Modifier.padding(20.dp))
                Column(Modifier.padding(horizontal=20.dp)){vn.edu.hcmute.androidchat.feature.contacts.ui.PhoneContactsSyncSection(contacts,onProfileClick,baseUrl)}
            }
        }
    }
    sheet?.let {key ->ModalBottomSheet(onDismissRequest={sheet=null}) {
        Text(stringResource(when(key){"messages"->R.string.ui17_message_question;"calls"->R.string.ui17_call_question;else->R.string.ui17_read}),style=MaterialTheme.typography.titleLarge,modifier=Modifier.padding(20.dp))
        val values=when(key){"readReceipts"->listOf("true","false");"messages"->listOf("FRIENDS","EVERYONE");else->listOf("FRIENDS")}
        values.forEach {value->ListItem(headlineContent={Text(valueLabel(value))},leadingContent={RadioButton((if(key=="calls") "FRIENDS" else state.privacy[key])==value,onClick=null)},modifier=Modifier.clickable {sheet=null;onPatch(key,value)}.testTag("privacy_option_$value"))}
        if(key=="calls")Text(stringResource(R.string.calls_friends_only),style=MaterialTheme.typography.bodySmall,modifier=Modifier.padding(20.dp))
        Spacer(Modifier.height(24.dp))
    }}
}
@Composable private fun PrivacyHeading(title:Int){Text(stringResource(title),style=MaterialTheme.typography.titleMedium,color=MaterialTheme.colorScheme.primary,modifier=Modifier.padding(horizontal=20.dp,vertical=20.dp))}
