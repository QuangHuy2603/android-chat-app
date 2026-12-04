package vn.edu.hcmute.androidchat.feature.settings.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import vn.edu.hcmute.androidchat.R
import vn.edu.hcmute.androidchat.feature.settings.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun EditPersonalInformationScreen(state:PersonalInfoState,onEdit:(String,PersonalField)->Unit,onSave:()->Unit,onBack:()->Unit,onRetry:()->Unit=onSave) {
    var selected by rememberSaveable {mutableStateOf<String?>(null)}
    var audience by rememberSaveable {mutableStateOf(false)}
    var datePicker by remember {mutableStateOf(false)}
    val locale=LocalConfiguration.current.locales[0]
    val labels=listOf(R.string.ui13_lives_in,R.string.ui13_hometown,R.string.ui13_birthday,R.string.ui13_relationship,R.string.ui13_gender,R.string.ui13_workplace,R.string.ui13_occupation)
    val icons=listOf(Icons.Default.Home,Icons.Default.LocationOn,Icons.Default.Cake,Icons.Default.Favorite,Icons.Default.Person,Icons.Default.Business,Icons.Default.Work)
    fun discardField() {
        selected?.let {onEdit(it,state.saved[it]?:PersonalField())}
        selected=null;audience=false
    }
    BackHandler(selected!=null && !state.saving) {discardField()}
    LaunchedEffect(state.savedSuccessfully) {if(state.savedSuccessfully) selected=null}
    val key=selected
    val label=stringResource(if(key==null) R.string.ui13_personal_information else labels[personalFieldKeys.indexOf(key)])
    val field=state.draft[key]?:PersonalField()
    val dirty=key!=null && field!=(state.saved[key]?:PersonalField())
    val valid=field.value.length<=160 && (key!="birthDate" || field.value.isEmpty() || runCatching {LocalDate.parse(field.value).let {it.year>=1900 && it<=LocalDate.now()}}.getOrDefault(false))
    Scaffold(topBar={CenterAlignedTopAppBar(colors=TopAppBarDefaults.centerAlignedTopAppBarColors(containerColor=settingsBarPalette().first,titleContentColor=settingsBarPalette().second,navigationIconContentColor=settingsBarPalette().second),title={Text(label)},navigationIcon={IconButton(onClick={if(key==null)onBack() else discardField()},enabled=!state.saving) {Icon(if(key==null)Icons.Default.ArrowBack else Icons.Default.Close,stringResource(R.string.chat_back))}})},
        bottomBar={if(key!=null) Surface(Modifier.imePadding()) {Button(onClick=onSave,enabled=dirty && valid && !state.saving,modifier=Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp).testTag("personal_info_save")) {if(state.saving)CircularProgressIndicator(Modifier.size(20.dp)) else Text(stringResource(R.string.ui17_save))}}}) {insets ->
        Column(Modifier.fillMaxSize().padding(insets).consumeWindowInsets(insets).imePadding().verticalScroll(rememberScrollState()).testTag(if(key==null)"personal_information_list" else "personal_field_editor")) {
            if(state.loading) CircularProgressIndicator(Modifier.padding(20.dp))
            if(state.failed) {Text(stringResource(R.string.ui14_error),color=MaterialTheme.colorScheme.error,modifier=Modifier.padding(20.dp));if(key==null)TextButton(onClick=onRetry){Text(stringResource(R.string.ui14_retry))}}
            if(key==null) {
                personalFieldKeys.forEachIndexed {i,item ->
                    if(i==5) Text(stringResource(R.string.ui13_work),style=MaterialTheme.typography.titleMedium,modifier=Modifier.padding(20.dp))
                    val value=state.saved[item]?.value.orEmpty()
                    Row(Modifier.fillMaxWidth().heightIn(min=72.dp).clickable(enabled=!state.loading,role=Role.Button) {selected=item}.testTag("personal_row_$item").padding(horizontal=20.dp,vertical=14.dp),verticalAlignment=Alignment.CenterVertically) {
                        Icon(icons[i],null,tint=MaterialTheme.colorScheme.primary)
                        Column(Modifier.weight(1f).padding(horizontal=16.dp)) {
                            Text(stringResource(labels[i]))
                            Text(personalValue(item,value,locale),style=MaterialTheme.typography.bodyMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(audienceLabel(state.saved[item]?.visibility?:"ONLY_ME"),style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant,modifier=Modifier.testTag("personal_visibility_$item"))
                        }
                        Icon(Icons.Default.Edit,stringResource(R.string.ui14_edit),tint=MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    HorizontalDivider(Modifier.padding(horizontal=20.dp))
                }
            } else Column(Modifier.padding(20.dp),verticalArrangement=Arrangement.spacedBy(16.dp)) {
                when(key) {
                    "birthDate" -> OutlinedButton(onClick={datePicker=true},modifier=Modifier.fillMaxWidth().testTag("personal_birthDate"),enabled=!state.saving) {Text(personalValue(key,field.value,locale))}
                    "gender","relationshipStatus" -> {
                        val values=if(key=="gender")listOf("MALE","FEMALE","OTHER") else listOf("SINGLE","IN_RELATIONSHIP","MARRIED","OTHER")
                        values.forEach {value -> Row(Modifier.fillMaxWidth().heightIn(min=48.dp).clickable(enabled=!state.saving,role=Role.RadioButton){onEdit(key,field.copy(value=value))},verticalAlignment=Alignment.CenterVertically) {RadioButton(field.value==value,onClick=null);Text(personalValue(key,value,locale))}}
                    }
                    else -> OutlinedTextField(field.value,{if(it.length<=160)onEdit(key,field.copy(value=it))},label={Text(label)},singleLine=true,enabled=!state.saving,modifier=Modifier.fillMaxWidth().testTag("personal_$key"))
                }
                TextButton(onClick={onEdit(key,field.copy(value=""))},enabled=!state.saving && field.value.isNotEmpty()) {Text(stringResource(R.string.ui14_clear))}
                HorizontalDivider()
                ListItem(headlineContent={Text(stringResource(R.string.ui14_audience))},supportingContent={Text(audienceLabel(field.visibility))},trailingContent={Icon(Icons.Default.ChevronRight,null)},modifier=Modifier.clickable(enabled=!state.saving){audience=true}.testTag("personal_field_audience"))
                Text(stringResource(R.string.profile_audience_hint),style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    if(audience && key!=null) ModalBottomSheet(onDismissRequest={audience=false}) {
        Text(stringResource(R.string.ui14_audience),style=MaterialTheme.typography.titleLarge,modifier=Modifier.padding(20.dp))
        listOf("PUBLIC","FRIENDS","ONLY_ME").forEach {value -> ListItem(headlineContent={Text(audienceLabel(value))},leadingContent={RadioButton(field.visibility==value,onClick=null)},modifier=Modifier.clickable(role=Role.RadioButton){onEdit(key,field.copy(visibility=value));audience=false}.testTag("audience_$value"))}
        Spacer(Modifier.height(24.dp))
    }
    if(datePicker && key=="birthDate") {
        val picker=rememberDatePickerState(initialSelectedDateMillis=runCatching {LocalDate.parse(field.value).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()}.getOrNull(),yearRange=1900..LocalDate.now().year,selectableDates=object:SelectableDates {override fun isSelectableDate(utcTimeMillis:Long)=Instant.ofEpochMilli(utcTimeMillis).atZone(ZoneOffset.UTC).toLocalDate()<=LocalDate.now()})
        DatePickerDialog(onDismissRequest={datePicker=false},confirmButton={TextButton(onClick={picker.selectedDateMillis?.let {onEdit(key,field.copy(value=Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toString()))};datePicker=false},enabled=picker.selectedDateMillis!=null){Text(stringResource(android.R.string.ok))}},dismissButton={TextButton(onClick={datePicker=false}){Text(stringResource(android.R.string.cancel))}}){DatePicker(picker)}
    }
}
@Composable internal fun audienceLabel(value:String)=stringResource(when(value){"PUBLIC"->R.string.ui14_public;"FRIENDS"->R.string.ui14_friends;else->R.string.ui14_only_me})
@Composable private fun personalValue(key:String,value:String,locale:java.util.Locale):String {
    if(value.isEmpty())return stringResource(R.string.ui13_not_provided)
    if(key=="birthDate")return runCatching {LocalDate.parse(value).format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale))}.getOrDefault(value)
    val resource=when(value){"MALE"->R.string.ui14_male;"FEMALE"->R.string.ui14_female;"OTHER"->R.string.ui14_other;"SINGLE"->R.string.ui14_single;"IN_RELATIONSHIP"->R.string.ui14_relationship;"MARRIED"->R.string.ui14_married;else->null}
    return resource?.let {stringResource(it)}?:value
}
