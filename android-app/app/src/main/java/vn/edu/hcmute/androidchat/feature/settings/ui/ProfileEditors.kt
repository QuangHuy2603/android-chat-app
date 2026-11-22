package vn.edu.hcmute.androidchat.feature.settings.ui

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.*
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import vn.edu.hcmute.androidchat.R
import vn.edu.hcmute.androidchat.feature.auth.ui.UserAvatar
import vn.edu.hcmute.androidchat.feature.auth.ui.decodeScaledBitmapBytes
import vn.edu.hcmute.androidchat.feature.auth.viewmodel.AuthUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun TextProfileEditor(state:AuthUiState,bio:Boolean,onChange:(String)->Unit,onSave:()->Unit,onBack:()->Unit) {
    val value=if(bio)state.profileBio else state.profileDisplayName
    val original=if(bio)state.authenticatedUser?.user?.bio.orEmpty() else state.authenticatedUser?.user?.displayName.orEmpty()
    val focus=remember {FocusRequester()};val keyboard=LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit){focus.requestFocus();keyboard?.show()}
    LaunchedEffect(state.profileSaved){if(state.profileSaved)onBack()}
    Scaffold(topBar={CenterAlignedTopAppBar(colors=TopAppBarDefaults.centerAlignedTopAppBarColors(containerColor=settingsBarPalette().first,titleContentColor=settingsBarPalette().second,navigationIconContentColor=settingsBarPalette().second),title={Text(stringResource(if(bio)R.string.ui17_bio else R.string.ui17_name))},navigationIcon={IconButton(onClick=onBack,enabled=!state.isLoading){Icon(Icons.Default.Close,stringResource(R.string.chat_back))}},actions={TextButton(onClick=onSave,modifier=Modifier.testTag("profile_editor_save"),colors=ButtonDefaults.textButtonColors(contentColor=settingsBarPalette().second,disabledContentColor=settingsBarPalette().second.copy(alpha=0.5f)),enabled=!state.isLoading && value!=original && (if(bio)value.length<=160 else value.trim().length in 1..80)){Text(stringResource(R.string.ui17_save))}})}) {padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(20.dp).imePadding()) {
            OutlinedTextField(value,onValueChange={if(it.length<=(if(bio)160 else 80))onChange(it)},singleLine=!bio,minLines=if(bio)5 else 1,enabled=!state.isLoading,modifier=Modifier.fillMaxWidth().focusRequester(focus).testTag(if(bio)"bio_editor" else "display_name_editor"),supportingText={if(bio)Text("${value.length}/160")})
            if(state.isLoading)CircularProgressIndicator()
            if(state.errorMessage!=null || state.validationError!=null)Text(stringResource(R.string.ui14_error),color=MaterialTheme.colorScheme.error)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun AvatarEditor(state:AuthUiState,history:List<String>,baseUrl:String,onSelect:(ByteArray,String)->Unit,onPrevious:(String)->Unit,onSave:()->Unit,onBack:()->Unit,historyLoading:Boolean=false,historyFailed:Boolean=false,onRetryHistory:()->Unit={}) {
    var sheet by rememberSaveable {mutableStateOf(true)};var old by rememberSaveable {mutableStateOf(false)}
    var cameraUri by rememberSaveable {mutableStateOf<String?>(null)}
    var failure by rememberSaveable {mutableStateOf(false)}
    var decoding by remember {mutableStateOf(false)}
    val context=LocalContext.current;val scope=rememberCoroutineScope()
    fun cleanup(uri:Uri) {
        context.revokeUriPermission(uri,android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        val dir=java.io.File(context.cacheDir,"avatar_capture").canonicalFile
        val file=java.io.File(dir,uri.lastPathSegment.orEmpty()).canonicalFile
        if(file.parentFile==dir && file.name.startsWith("avatar-") && file.name.endsWith(".jpg"))file.delete()
    }
    fun read(uri:Uri,capture:Boolean=false) {scope.launch {
        decoding=true;failure=false
        try {val bytes=withContext(Dispatchers.IO){decodeScaledBitmapBytes(context.contentResolver,uri)}
            if(bytes!=null && bytes.isNotEmpty())onSelect(bytes,"image/jpeg")else failure=true
        }catch(cancel:CancellationException){throw cancel}catch(_:Exception){failure=true}finally{decoding=false;if(capture)cleanup(uri)}
    }}
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.GetContent()){uri ->if(uri!=null)read(uri)}
    val camera=rememberLauncherForActivityResult(object:ActivityResultContracts.TakePicture() {
        override fun createIntent(context:android.content.Context,input:Uri)=super.createIntent(context,input).apply {
            addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            clipData=android.content.ClipData.newRawUri("avatar",input)
        }
    }){ok ->cameraUri?.let {val uri=Uri.parse(it);if(ok)read(uri,true)else cleanup(uri)};cameraUri=null}
    fun launchCamera() {
        try {val dir=java.io.File(context.cacheDir,"avatar_capture").apply {mkdirs()};val file=java.io.File.createTempFile("avatar-",".jpg",dir)
            val uri=FileProvider.getUriForFile(context,context.packageName+".fileprovider",file);cameraUri=uri.toString();camera.launch(uri)
        }catch(_:Exception){failure=true}
    }
    val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){granted ->if(granted)launchCamera()else failure=true}
    LaunchedEffect(state.profileSaved){if(state.profileSaved)onBack()}
    Scaffold(topBar={SettingsRouteTopBar(stringResource(R.string.ui17_avatar),onBack,"avatar_title")},bottomBar={Button(onClick=onSave,enabled=!state.isLoading && !decoding && (state.pendingAvatar!=null || state.previousAvatarUrl!=null),modifier=Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp).testTag("avatar_save")){Text(stringResource(R.string.ui17_save))}}) {padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(24.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(20.dp)) {
            UserAvatar(avatarUrl=state.previousAvatarUrl?:state.authenticatedUser?.user?.avatarUrl,displayName=state.profileDisplayName,baseUrl=baseUrl,size=180.dp,previewBytes=state.pendingAvatar?.bytes)
            OutlinedButton(onClick={sheet=true},enabled=!state.isLoading && !decoding){Text(stringResource(R.string.profile_change_avatar))}
            if(state.isLoading || decoding)CircularProgressIndicator()
            if(failure || state.errorMessage!=null)Text(stringResource(R.string.ui17_image_error),color=MaterialTheme.colorScheme.error)
        }
    }
    if(sheet)ModalBottomSheet(onDismissRequest={sheet=false}) {
        listOf(R.string.ui17_camera,R.string.ui17_choose,R.string.ui17_history).forEachIndexed {index,title ->ListItem(headlineContent={Text(stringResource(title))},modifier=Modifier.clickable {sheet=false;when(index){0->if(ContextCompat.checkSelfPermission(context,Manifest.permission.CAMERA)==PackageManager.PERMISSION_GRANTED)launchCamera()else permission.launch(Manifest.permission.CAMERA);1->picker.launch("image/*");else->old=true}}.testTag("avatar_source_$index"))};Spacer(Modifier.height(24.dp))
    }
    if(old)ModalBottomSheet(onDismissRequest={old=false}) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.ui17_history),style=MaterialTheme.typography.titleLarge)
            if(historyLoading)CircularProgressIndicator()
            else if(historyFailed) {Text(stringResource(R.string.ui14_error),color=MaterialTheme.colorScheme.error);TextButton(onClick=onRetryHistory){Text(stringResource(R.string.ui14_retry))}}
            else if(history.isEmpty())Text(stringResource(R.string.ui17_empty))
            history.forEachIndexed {i,url -> Row(Modifier.fillMaxWidth().clickable {onPrevious(url);old=false}.testTag("avatar_history_$i").padding(8.dp),verticalAlignment=Alignment.CenterVertically){UserAvatar(url,state.profileDisplayName,baseUrl=baseUrl,size=64.dp);Text("${i+1}",Modifier.padding(start=16.dp))}}
        }
    }
}
