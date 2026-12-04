package vn.edu.hcmute.androidchat.feature.settings.qr

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import vn.edu.hcmute.androidchat.R
import vn.edu.hcmute.androidchat.feature.settings.ui.SettingsRouteTopBar

@Composable
fun QrScannerScreen(onResult: (String) -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    var granted by remember { mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) }
    var requested by rememberSaveable { mutableStateOf(false) }
    var error by remember { mutableStateOf<Int?>(null) }
    var decoding by remember { mutableStateOf(false) }
    var picking by remember { mutableStateOf(false) }
    var delivered by remember { mutableStateOf(false) }
    val latestResult by rememberUpdatedState(onResult)
    val accept: (String?) -> Unit = { payload ->
        if (!delivered) {
            if (payload != null && isProfileQrPayload(payload)) {
                delivered = true
                latestResult(payload.trim())
            } else error = if (payload == null) R.string.qr_no_code else R.string.qr_invalid
        }
    }
    val latestAccept by rememberUpdatedState(accept)
    val permissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        granted = it
        error = if (it) null else R.string.qr_permission
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        picking = false
        if (uri != null) {
            decoding = true
            scope.launch {
                try {
                    val payload = withContext(Dispatchers.IO) { runCatching { decodeQrImage(context.contentResolver, uri) }.getOrNull() }
                    latestAccept(payload)
                } finally { decoding = false }
            }
        }
    }
    LaunchedEffect(Unit) {
        if (!granted && !requested) { requested = true; permissions.launch(Manifest.permission.CAMERA) }
    }
    DisposableEffect(lifecycle, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                if (granted && error == R.string.qr_permission) error = null
            }
        }
        lifecycle.lifecycle.addObserver(observer)
        onDispose { lifecycle.lifecycle.removeObserver(observer) }
    }
    Scaffold(topBar = { SettingsRouteTopBar(stringResource(R.string.qr_scan), onBack, "qr_scan_title") }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding).verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(stringResource(R.string.qr_instruction))
            if (granted && !decoding && !picking && !delivered) {
                val previewView = remember(context) { PreviewView(context).apply { implementationMode = PreviewView.ImplementationMode.COMPATIBLE } }
                AndroidView(factory = { previewView }, modifier = Modifier.fillMaxWidth().height(320.dp).testTag("qr_camera"))
                DisposableEffect(previewView, lifecycle) {
                    val active = AtomicBoolean(true)
                    val pending = AtomicBoolean(false)
                    val executor = Executors.newSingleThreadExecutor()
                    val mainExecutor = ContextCompat.getMainExecutor(context)
                    val providerFuture = ProcessCameraProvider.getInstance(context)
                    var provider: ProcessCameraProvider? = null
                    val preview = Preview.Builder().build().also { it.setSurfaceProvider(previewView.surfaceProvider) }
                    val analysis = ImageAnalysis.Builder().setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
                    var lastAttempt = 0L
                    analysis.setAnalyzer(executor) { image ->
                        try {
                            val now = android.os.SystemClock.elapsedRealtime()
                            if (active.get() && !pending.get() && now - lastAttempt >= 250) {
                                lastAttempt = now
                                val crop = image.cropRect
                                val plane = image.planes[0]
                                val buffer = plane.buffer.duplicate()
                                val origin = buffer.position()
                                val bytes = ByteArray(crop.width() * crop.height())
                                for (y in 0 until crop.height()) for (x in 0 until crop.width()) {
                                    bytes[y * crop.width() + x] = buffer.get(origin + (y + crop.top) * plane.rowStride + (x + crop.left) * plane.pixelStride)
                                }
                                val payload = decodeQrLuma(bytes, crop.width(), crop.height())
                                if (payload != null && pending.compareAndSet(false, true)) mainExecutor.execute {
                                    if (active.get()) latestAccept(payload)
                                    pending.set(false)
                                }
                            }
                        } catch (_: Exception) {
                            // A malformed/dropped camera frame is skipped; the next frame is retried.
                        } finally { image.close() }
                    }
                    providerFuture.addListener({
                        if (active.get()) try {
                            provider = providerFuture.get()
                            provider?.bindToLifecycle(lifecycle, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
                        } catch (_: Exception) { error = R.string.qr_camera_failed }
                    }, mainExecutor)
                    onDispose {
                        active.set(false)
                        analysis.clearAnalyzer()
                        provider?.unbind(preview, analysis)
                        executor.shutdown()
                    }
                }
            } else if (!granted) {
                Text(stringResource(R.string.qr_permission))
                OutlinedButton(onClick = { permissions.launch(Manifest.permission.CAMERA) }) { Text(stringResource(R.string.qr_allow_camera)) }
                TextButton(onClick = { context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))) }) { Text(stringResource(R.string.qr_app_settings)) }
            }
            Button(onClick = {
                error = null
                picking = true
                try { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                catch (_: Exception) { picking = false; error = R.string.qr_no_code }
            }, enabled = !decoding && !picking && !delivered, modifier = Modifier.fillMaxWidth().testTag("qr_gallery")) {
                Text(stringResource(R.string.qr_choose_image))
            }
            if (decoding) LinearProgressIndicator(Modifier.fillMaxWidth())
            error?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("qr_scan_error")) }
        }
    }
}
