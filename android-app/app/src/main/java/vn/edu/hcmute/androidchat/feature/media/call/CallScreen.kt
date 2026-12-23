package vn.edu.hcmute.androidchat.feature.media.call

import vn.edu.hcmute.androidchat.core.ui.UserErrors
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.contentColorFor
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.stringResource
import vn.edu.hcmute.androidchat.R
import vn.edu.hcmute.androidchat.feature.auth.ui.UserAvatar
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import org.webrtc.EglBase
import org.webrtc.VideoTrack
import java.util.Locale

@Composable
fun CallScreen(
    viewModel: CallViewModel,
    modifier: Modifier = Modifier,
    onCallEnded: (() -> Unit)? = null,
    peerAvatarUrl: String? = null,
    localAvatarUrl: String? = null,
    localName: String = "",
    avatarBaseUrl: String = ""
) {
    val permissionContext = LocalContext.current
    var acceptingCallId by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<String?>(null) }
    var denied by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    val permissionLauncher = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions()) {
        val media = viewModel.uiState.value.media
        if (acceptingCallId == viewModel.uiState.value.callId && hasCallPermissions(permissionContext, media) && viewModel.uiState.value.phase == CallPhase.INCOMING_RINGING) viewModel.acceptWebRtcCall(permissionContext)
        else denied = true
    }
    val state by viewModel.uiState.collectAsState()
    CallToneEffect(state.callId, state.conversationId, viewModel.currentUserId,
        incoming = state.phase == CallPhase.INCOMING_RINGING,
        outgoing = state.phase == CallPhase.OUTGOING_RINGING)
    val localTrack by viewModel.localVideoTrack.collectAsState()
    val remoteTrack by viewModel.remoteVideoTrack.collectAsState()
    val context = LocalContext.current
    val eglContext = viewModel.eglBaseContext
    var remoteVideoReady by remember(state.callId, remoteTrack, state.remoteCameraEnabled) {
        androidx.compose.runtime.mutableStateOf(false)
    }
    val renderRemoteVideo = state.media == CallMedia.VIDEO && state.remoteCameraEnabled && remoteTrack != null && eglContext != null
    val hasVideoBackground = renderRemoteVideo && remoteVideoReady

    LaunchedEffect(state.phase) {
        if (state.phase == CallPhase.ERROR || state.phase == CallPhase.MISSED) {
            state.error?.let { android.widget.Toast.makeText(context, UserErrors.text(context, it), android.widget.Toast.LENGTH_SHORT).show() }
            onCallEnded?.invoke()
        } else if (state.phase == CallPhase.ENDED || state.phase == CallPhase.DECLINED) {
            onCallEnded?.invoke()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        if (renderRemoteVideo && eglContext != null) {
            WebRtcVideoSurface(
                videoTrack = remoteTrack,
                eglContext = eglContext,
                mirror = false,
                zOrderMediaOverlay = false,
                modifier = Modifier.fillMaxSize().alpha(if (remoteVideoReady) 1f else 0f),
                onFirstFrame = { remoteVideoReady = true }
            )
        }
        if (!hasVideoBackground) {
            AudioOrPlaceholderOverlay(
                state = state,
                avatarUrl = peerAvatarUrl,
                avatarBaseUrl = avatarBaseUrl,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        // Top call header (visible over video or audio screen)
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(top = 24.dp, start = 20.dp, end = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                color = if (hasVideoBackground) Color.Black.copy(alpha = 0.35f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = RoundedCornerShape(50)
            ) {
                Text(
                    text = callStatusLabel(state),
                    color = if (hasVideoBackground) Color.White else MaterialTheme.colorScheme.onSurface,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }
            if (state.error != null) {
                Spacer(Modifier.height(8.dp))
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.9f),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = UserErrors.text(state.error),
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }

        // Picture-in-picture local video preview
        if (state.media == CallMedia.VIDEO && state.cameraEnabled && localTrack != null && eglContext != null) {
            Surface(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 72.dp, end = 16.dp)
                    .size(width = 108.dp, height = 152.dp),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shadowElevation = 6.dp
            ) {
                WebRtcVideoSurface(
                    videoTrack = localTrack,
                    eglContext = eglContext,
                    mirror = state.isFrontCamera,
                    zOrderMediaOverlay = true,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        if (state.media == CallMedia.VIDEO && !state.cameraEnabled) {
            UserAvatar(localAvatarUrl, localName, avatarBaseUrl, 64.dp,
                Modifier.align(Alignment.TopEnd).padding(top = 94.dp, end = 16.dp))
        }

        if(denied) Text(androidx.compose.ui.res.stringResource(vn.edu.hcmute.androidchat.R.string.ui11_call_permission_denied),modifier=Modifier.align(Alignment.Center),color=MaterialTheme.colorScheme.error)

        // Bottom controls bar
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 28.dp)
        ) {
            if (state.phase == CallPhase.INCOMING_RINGING) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CallCircleButton(
                        icon = Icons.Filled.CallEnd,
                        label = "Từ chối",
                        containerColor = MaterialTheme.colorScheme.error,
                        onClick = viewModel::declineIncoming
                    )
                    CallCircleButton(
                        icon = Icons.Filled.Call,
                        label = "Chấp nhận",
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        onClick = {
                            if(hasCallPermissions(context,state.media)) viewModel.acceptWebRtcCall(context)
                            else { acceptingCallId=state.callId;permissionLauncher.launch(requiredCallPermissions(state.media)) }
                        }
                    )
                }
            } else {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.88f),
                    shape = RoundedCornerShape(28.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CallCircleButton(
                            icon = if (state.microphoneMuted) Icons.Filled.MicOff else Icons.Filled.Mic,
                            label = if (state.microphoneMuted) "Bật mic" else "Tắt mic",
                            containerColor = if (state.microphoneMuted) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                            onClick = viewModel::toggleMicrophone
                        )
                        CallCircleButton(
                            icon = Icons.AutoMirrored.Filled.VolumeUp,
                            label = if (state.speakerEnabled) "Loa ngoài" else "Loa trong",
                            containerColor = if (state.speakerEnabled) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                            onClick = viewModel::toggleSpeaker
                        )
                        if (state.media == CallMedia.VIDEO) {
                            CallCircleButton(
                                icon = if (state.cameraEnabled) Icons.Filled.Videocam else Icons.Filled.VideocamOff,
                                label = if (state.cameraEnabled) "Tắt cam" else "Bật cam",
                                containerColor = if (state.cameraEnabled) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.primaryContainer,
                                onClick = viewModel::toggleCamera
                            )
                            CallCircleButton(
                                icon = Icons.Filled.Cameraswitch,
                                label = "Đổi cam",
                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                onClick = viewModel::switchCamera
                            )
                        }
                        CallCircleButton(
                            icon = Icons.Filled.CallEnd,
                            label = "Kết thúc",
                            containerColor = MaterialTheme.colorScheme.error,
                            onClick = {
                                viewModel.end()
                                onCallEnded?.invoke()
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun WebRtcVideoSurface(
    videoTrack: VideoTrack?,
    eglContext: EglBase.Context,
    mirror: Boolean,
    zOrderMediaOverlay: Boolean,
    modifier: Modifier = Modifier,
    onFirstFrame: () -> Unit = {}
) {
    val context = LocalContext.current
    val firstFrameCallback by androidx.compose.runtime.rememberUpdatedState(onFirstFrame)
    val renderer = remember(eglContext, zOrderMediaOverlay) {
        CallVideoTextureView(context, eglContext, if (zOrderMediaOverlay) "local-preview" else "remote-video",
            onFirstFrame = { firstFrameCallback() }).apply {
            setMirror(mirror)
        }
    }

    DisposableEffect(renderer, videoTrack) {
        if (videoTrack != null) {
            renderer.resetFirstFrame()
            runCatching { CallVideoSinks.attach(videoTrack, renderer) }
        }
        onDispose {
            if (videoTrack != null) {
                runCatching { CallVideoSinks.detach(videoTrack, renderer) }
            }
        }
    }

    DisposableEffect(renderer) {
        onDispose {
            runCatching { renderer.release() }
        }
    }

    androidx.compose.runtime.key(renderer) {
        AndroidView(
            factory = { renderer },
            update = { it.setMirror(mirror) },
            modifier = modifier
        )
    }
}

@Composable
private fun AudioOrPlaceholderOverlay(
    state: CallUiState,
    avatarUrl: String? = null,
    avatarBaseUrl: String = "",
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        UserAvatar(avatarUrl, state.peerName.orEmpty(), avatarBaseUrl, 104.dp)
        Text(
            text = state.peerName?.takeIf { it.isNotBlank() }
                ?: "Cuộc gọi",
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 22.sp,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            text = if (state.media == CallMedia.VIDEO && !state.remoteCameraEnabled) stringResource(R.string.call_camera_off)
                else if (state.media == CallMedia.VIDEO && state.phase == CallPhase.CONNECTED) stringResource(R.string.call_waiting_video)
                else if (state.media == CallMedia.VIDEO) "Cuộc gọi Video" else "Cuộc gọi Thoại",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 14.sp
        )
    }
}

@Composable
private fun CallCircleButton(
    icon: ImageVector,
    label: String,
    containerColor: Color,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Surface(
            color = containerColor,
            shape = CircleShape,
            modifier = Modifier.size(54.dp)
        ) {
            IconButton(onClick = onClick, modifier = Modifier.fillMaxSize()) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = contentColorFor(containerColor),
                    modifier = Modifier.size(24.dp)
                )
            }
        }
        Text(
            text = label,
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 11.sp
        )
    }
}

private fun callStatusLabel(state: CallUiState): String = when (state.phase) {
    CallPhase.IDLE -> "Sẵn sàng"
    CallPhase.OUTGOING_RINGING -> "Đang đổ chuông..."
    CallPhase.INCOMING_RINGING -> "Cuộc gọi đến..."
    CallPhase.CONNECTING -> "Đang kết nối..."
    CallPhase.CONNECTED -> formatElapsed(state.elapsedSeconds)
    CallPhase.RECONNECTING -> "Đang kết nối lại..."
    CallPhase.DECLINED -> "Đã từ chối"
    CallPhase.ENDED -> "Đã kết thúc"
    CallPhase.ERROR -> "Lỗi kết nối"
    CallPhase.MISSED -> "Không có trả lời"
}

private fun formatElapsed(seconds: Long): String {
    val mins = seconds / 60L
    val secs = seconds % 60L
    return String.format(Locale.US, "%02d:%02d", mins, secs)
}
