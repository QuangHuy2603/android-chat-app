package vn.edu.hcmute.androidchat.feature.settings.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import vn.edu.hcmute.androidchat.R
import vn.edu.hcmute.androidchat.feature.auth.model.User
import vn.edu.hcmute.androidchat.feature.auth.ui.UserAvatar
import vn.edu.hcmute.androidchat.feature.settings.ProfileToolsState

fun profileQrPayload(id:Long):String {require(id>0);return "androidchat://profile/$id"}
fun profileQrBitmap(id:Long):Bitmap {
    val matrix=QRCodeWriter().encode(profileQrPayload(id),BarcodeFormat.QR_CODE,384,384)
    val pixels=IntArray(matrix.width*matrix.height) {i->if(matrix[i%matrix.width,i/matrix.width])android.graphics.Color.BLACK else android.graphics.Color.WHITE}
    return Bitmap.createBitmap(pixels,matrix.width,matrix.height,Bitmap.Config.ARGB_8888)
}
@Composable fun MyQrScreen(user:User,baseUrl:String,state:ProfileToolsState,onResolve:(String)->Unit,onBack:()->Unit) {
    val qr=remember(user.id){profileQrBitmap(user.id).asImageBitmap()}
    var payload by rememberSaveable(user.id){mutableStateOf("")}
    Scaffold(topBar={SettingsRouteTopBar(stringResource(R.string.ui17_my_qr),onBack,"my_qr_title")}) {padding ->
        Column(Modifier.fillMaxSize().padding(padding).imePadding().verticalScroll(rememberScrollState()).padding(24.dp).testTag("my_qr_screen"),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(12.dp)) {
            UserAvatar(user.avatarUrl,user.displayName,baseUrl=baseUrl,size=72.dp)
            Text(user.displayName,style=MaterialTheme.typography.titleLarge);Text("@${user.username}")
            Image(qr,stringResource(R.string.ui17_my_qr),Modifier.size(240.dp).testTag("account_qr"))
            Text(profileQrPayload(user.id),style=MaterialTheme.typography.bodySmall)
            HorizontalDivider();Text(stringResource(R.string.ui17_resolve),style=MaterialTheme.typography.titleMedium)
            OutlinedTextField(payload,{if(it.length<=4096)payload=it},label={Text(stringResource(R.string.ui17_payload))},modifier=Modifier.fillMaxWidth().testTag("qr_payload"),singleLine=true)
            Button(onClick={onResolve(payload)},enabled=!state.loading && payload.isNotBlank(),modifier=Modifier.testTag("qr_resolve")){Text(stringResource(R.string.ui17_open))}
            if(state.loading)CircularProgressIndicator()
            if(state.failed)Text(stringResource(R.string.ui14_error),color=MaterialTheme.colorScheme.error)
        }
    }
}
