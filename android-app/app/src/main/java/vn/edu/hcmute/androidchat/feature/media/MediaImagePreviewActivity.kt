package vn.edu.hcmute.androidchat.feature.media

import android.os.Bundle
import android.graphics.BitmapFactory
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import vn.edu.hcmute.androidchat.R
import vn.edu.hcmute.androidchat.feature.auth.data.KeystoreAuthSessionStore
import vn.edu.hcmute.androidchat.feature.settings.data.AuthAppSettingsStore
import vn.edu.hcmute.androidchat.feature.settings.model.*
import vn.edu.hcmute.androidchat.ui.theme.AndroidChatTheme

/** Private viewer for one authorized URI. No storage enumeration, network URLs or automatic playback. */
class MediaImagePreviewActivity:ComponentActivity() {
    override fun onResume() {
        super.onResume()
        if(KeystoreAuthSessionStore(this).read()?.session?.id!=intent.getStringExtra("ownerSession"))finish()
    }
    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState:Bundle?) {
        super.onCreate(savedInstanceState)
        val uri=intent.data ?: run {finish();return}
        if(uri.scheme!="content" || uri.authority!="$packageName.fileprovider"){finish();return}
        setContent {
            val settings=remember {AuthAppSettingsStore(this)}
            val theme by settings.themePreference.collectAsState(initial=AppThemePreference.SYSTEM)
            val language by settings.languagePreference.collectAsState(initial=AppLanguage.VIETNAMESE)
            AndroidChatTheme(darkTheme=theme.resolveDarkTheme(androidx.compose.foundation.isSystemInDarkTheme()),appLanguage=language) {
                val mime=intent.type.orEmpty()
                var page by remember {mutableIntStateOf(0)}
                var pageCount by remember {mutableIntStateOf(0)}
                var decoded by remember(uri,page) {mutableStateOf(false)}
                var text by remember(uri) {mutableStateOf<String?>(null)}
                val bitmap by produceState<android.graphics.Bitmap?>(null,uri,page) {
                    value=withContext(Dispatchers.IO) {runCatching {
                        when(mime) {
                            "text/plain" -> {text=contentResolver.openInputStream(uri)?.use {String(it.readBytesLimited(),Charsets.UTF_8)};null}
                            "application/pdf" -> contentResolver.openFileDescriptor(uri,"r")?.use {descriptor ->
                                android.graphics.pdf.PdfRenderer(descriptor).use {renderer ->
                                    pageCount=renderer.pageCount
                                    renderer.openPage(page.coerceIn(0,renderer.pageCount-1)).use {pdf ->
                                        val scale=minOf(2f,2048f/maxOf(pdf.width,pdf.height))
                                        android.graphics.Bitmap.createBitmap((pdf.width*scale).toInt().coerceAtLeast(1),(pdf.height*scale).toInt().coerceAtLeast(1),android.graphics.Bitmap.Config.ARGB_8888).also {
                                            it.eraseColor(android.graphics.Color.WHITE);pdf.render(it,null,null,android.graphics.pdf.PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                        }
                                    }
                                }
                            }
                            else -> {
                                val bounds=BitmapFactory.Options().apply {inJustDecodeBounds=true}
                                contentResolver.openInputStream(uri)?.use {BitmapFactory.decodeStream(it,null,bounds)}
                                val options=BitmapFactory.Options().apply {inSampleSize=1;while(bounds.outWidth/inSampleSize>2048 || bounds.outHeight/inSampleSize>2048)inSampleSize*=2}
                                contentResolver.openInputStream(uri)?.use {BitmapFactory.decodeStream(it,null,options)}
                            }
                        }
                    }.getOrNull()}
                    decoded=true
                }
                Scaffold(topBar={TopAppBar(title={Text(stringResource(if(mime.startsWith("image/"))R.string.ui19_images else R.string.ui19_files))},navigationIcon={TextButton(onClick={finish()},modifier=Modifier.testTag("media_preview_back")){Text(stringResource(R.string.ui19_back))}})}) {padding->
                    Column(Modifier.fillMaxSize().padding(padding).testTag(if(mime=="text/plain")"media_text_preview" else if(mime=="application/pdf")"media_pdf_preview" else "media_image_preview")) {
                        if(pageCount>1)Row {
                            TextButton(onClick={page--},enabled=page>0){Text("‹")}
                            Text("${page+1} / $pageCount",Modifier.padding(12.dp))
                            TextButton(onClick={page++},enabled=page+1<pageCount){Text("›")}
                        }
                        when {
                            !decoded -> CircularProgressIndicator(Modifier.padding(20.dp))
                            text!=null -> androidx.compose.foundation.text.selection.SelectionContainer {
                                Text(text.orEmpty(),Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()).testTag("media_preview_text_content"))
                            }
                            bitmap!=null -> Image(bitmap!!.asImageBitmap(),null,modifier=Modifier.fillMaxSize().testTag("media_preview_image_content"),contentScale=ContentScale.Fit)
                            else -> Text(stringResource(R.string.ui19_error),Modifier.padding(20.dp))
                        }
                    }
                }
            }
        }
    }
}

private fun java.io.InputStream.readBytesLimited():ByteArray {
    val out=java.io.ByteArrayOutputStream();val buffer=ByteArray(8192)
    while(out.size()<128*1024) {val n=read(buffer,0,minOf(buffer.size,128*1024-out.size()));if(n<0)break;out.write(buffer,0,n)}
    return out.toByteArray()
}
