package vn.edu.hcmute.androidchat.feature.media.call

import vn.edu.hcmute.androidchat.core.ui.UserErrors
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.contentColorFor
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import vn.edu.hcmute.androidchat.R
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.produceState
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.webrtc.EglBase
import org.webrtc.VideoTrack

@Composable
fun GroupCallScreen(state: GroupCallUiState) {
    GroupCallContent(
        state = state,
        localVideoTrack = null,
        remoteVideoTracks = emptyMap(),
        eglContext = null,
        onToggleMic = {},
        onToggleCamera = {},
        onLeave = {},
        onAccept = {},
        onDecline = {},
        onReconnect = {},
        onBackClick = null
    )
}

@Composable
fun GroupCallScreen(
    viewModel: GroupCallViewModel,
    modifier: Modifier = Modifier,
    onBackClick: () -> Unit = {}
) {
    val state by viewModel.uiState.collectAsState()
    CallToneEffect(state.callId, state.conversationId, state.localUserId,
        incoming = state.phase == GroupCallPhase.RINGING,
        outgoing = state.phase == GroupCallPhase.JOINED && state.callerId == state.localUserId && state.participantIds.none { it != state.localUserId })
    val localTrack by viewModel.localVideoTrack.collectAsState()
    val remoteTracks by viewModel.remoteVideoTracks.collectAsState()
    LaunchedEffect(state.callId, state.phase) {
        if (state.callId != null && state.phase == GroupCallPhase.LEFT) onBackClick()
    }
    val context = LocalContext.current
    var acceptingCallId by remember { mutableStateOf<String?>(null) }
    var permissionDenied by remember(state.callId) { mutableStateOf(false) }
    val permissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        val pendingId = acceptingCallId
        acceptingCallId = null
        val current = viewModel.uiState.value
        if (pendingId != null && current.callId == pendingId && current.phase == GroupCallPhase.RINGING) {
            if (hasCallPermissions(context, current.media)) viewModel.acceptIncoming(context)
            else permissionDenied = true
        }
    }

    GroupCallContent(
        state = if (permissionDenied) state.copy(error = stringResource(R.string.stable_call_permission_required)) else state,
        localVideoTrack = localTrack,
        remoteVideoTracks = remoteTracks,
        eglContext = viewModel.eglBaseContext,
        onToggleMic = viewModel::toggleMicrophone,
        onToggleCamera = viewModel::toggleCamera,
        onSwitchCamera = viewModel::switchCamera,
        onToggleSpeaker = viewModel::toggleSpeaker,
        onLeave = {
            viewModel.leaveCall()
            onBackClick()
        },
        onAccept = {
            permissionDenied = false
            if (hasCallPermissions(context, state.media)) viewModel.acceptIncoming(context)
            else { acceptingCallId = state.callId; permissions.launch(if (state.media == CallMedia.VIDEO)
                arrayOf(android.Manifest.permission.RECORD_AUDIO, android.Manifest.permission.CAMERA)
                else arrayOf(android.Manifest.permission.RECORD_AUDIO)) }
        },
        onDecline = { viewModel.declineIncoming(); onBackClick() },
        onReconnect = viewModel::reconnectCall,
        onBackClick = { if (state.phase == GroupCallPhase.RINGING) viewModel.declineIncoming() else viewModel.leaveCall(); onBackClick() },
        modifier = modifier
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GroupCallContent(
    state: GroupCallUiState,
    localVideoTrack: VideoTrack?,
    remoteVideoTracks: Map<Long, VideoTrack>,
    eglContext: EglBase.Context?,
    onToggleMic: () -> Unit,
    onToggleCamera: () -> Unit,
    onLeave: () -> Unit,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
    onReconnect: () -> Unit,
    onBackClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    onSwitchCamera: () -> Unit = {},
    onToggleSpeaker: () -> Unit = {}
) {
    val elapsed by produceState(0L, state.callId, state.connectedAtElapsedMs, state.phase) {
        while (state.connectedAtElapsedMs != null && state.phase in setOf(GroupCallPhase.JOINED, GroupCallPhase.RECONNECTING)) {
            value = (android.os.SystemClock.elapsedRealtime() - state.connectedAtElapsedMs).coerceAtLeast(0) / 1000
            kotlinx.coroutines.delay(1_000)
        }
    }
    val phaseLabel = stringResource(when(state.phase) {
        GroupCallPhase.IDLE -> R.string.group_call_idle
        GroupCallPhase.RINGING -> R.string.group_call_ringing
        GroupCallPhase.JOINING -> R.string.stable_call_joining
        GroupCallPhase.JOINED -> R.string.group_call_joined
        GroupCallPhase.RECONNECTING -> R.string.group_call_reconnecting
        GroupCallPhase.LEFT -> R.string.group_call_left
        GroupCallPhase.ERROR -> R.string.group_call_error
    })
    val orderedParticipants = state.participantIds.toList().sorted()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        // Header bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (onBackClick != null) {
                IconButton(onClick = onBackClick) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = stringResource(R.string.chat_back),
                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.stable_call_group),
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = stringResource(R.string.stable_call_people, state.participantIds.size, phaseLabel),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp
                )
                if(state.connectedAtElapsedMs != null) Text(
                    text = "%02d:%02d".format(elapsed / 60, elapsed % 60),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)

            }
        }

        val peerFailure = state.peerFailures.entries.firstOrNull()
        if (state.error != null || peerFailure != null) {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            ) {
                Text(
                    text = if (peerFailure != null) stringResource(
                        if (peerFailure.value == GroupPeerFailure.TIMEOUT) R.string.error_peer_timeout else R.string.error_peer_disconnected,
                        state.participantNames[peerFailure.key] ?: stringResource(R.string.error_peer_name)
                    ) else if (state.error == stringResource(R.string.stable_call_permission_required)) state.error.orEmpty()
                    else UserErrors.text(state.error),
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
            if (state.phase != GroupCallPhase.RINGING) OutlinedButton(onClick = onReconnect, modifier = Modifier.padding(horizontal = 16.dp)) {
                Text(stringResource(R.string.stable_call_reconnect))
            }
        }

        val isLandscape = androidx.compose.ui.platform.LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
        Column(
            Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp, vertical = if (isLandscape) 4.dp else 12.dp),
            verticalArrangement = Arrangement.spacedBy(if (isLandscape) 6.dp else 10.dp)
        ) {
            val rows = when {
                isLandscape && orderedParticipants.size <= 3 -> listOf(orderedParticipants)
                isLandscape && orderedParticipants.size == 4 -> orderedParticipants.chunked(2)
                isLandscape -> orderedParticipants.chunked(3)
                orderedParticipants.size <= 2 -> orderedParticipants.chunked(1)
                orderedParticipants.size == 3 -> listOf(listOf(orderedParticipants[0]), orderedParticipants.drop(1))
                else -> orderedParticipants.chunked(2)
            }
            rows.forEach { row ->
                Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(if (isLandscape) 6.dp else 10.dp)) {
                    row.forEach { participantId ->
                        androidx.compose.runtime.key(participantId) {
                            val isLocal = participantId == state.localUserId
                            ParticipantTile(
                                label = if (isLocal) stringResource(R.string.group_you) else state.participantNames[participantId] ?: stringResource(R.string.group_member),
                                videoTrack = if (isLocal) localVideoTrack.takeIf { state.cameraEnabled } else remoteVideoTracks[participantId],
                                eglContext = eglContext,
                                mirror = isLocal && state.isFrontCamera,
                                modifier = Modifier.weight(1f).fillMaxSize()
                            )
                        }
                    }
                }
            }
        }

        // Bottom Controls
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth().navigationBarsPadding()
                    .padding(horizontal = 12.dp, vertical = if (isLandscape) 6.dp else 16.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalArrangement = Arrangement.spacedBy(if (isLandscape) 6.dp else 12.dp)
            ) {
                if (state.phase == GroupCallPhase.RINGING) {
                    Button(onClick = onAccept) { Text(stringResource(R.string.stable_call_join)) }
                    OutlinedButton(onClick = onDecline) { Text(stringResource(R.string.stable_call_decline)) }
                } else if (state.phase == GroupCallPhase.JOINING) {
                    Text(stringResource(R.string.stable_call_joining))
                } else {
                GroupControlButton(
                    icon = if (state.microphoneMuted) Icons.Filled.MicOff else Icons.Filled.Mic,
                    label = stringResource(if (state.microphoneMuted) R.string.stable_call_mic_on else R.string.stable_call_mic_off),
                    containerColor = if (state.microphoneMuted) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                    onClick = onToggleMic
                )
                if(state.media == CallMedia.VIDEO) GroupControlButton(
                    icon = if (state.cameraEnabled) Icons.Filled.Videocam else Icons.Filled.VideocamOff,
                    label = stringResource(if (state.cameraEnabled) R.string.stable_call_camera_off else R.string.stable_call_camera_on),
                    containerColor = if (state.cameraEnabled) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.primaryContainer,
                    onClick = onToggleCamera
                )
                if(state.media == CallMedia.VIDEO) GroupControlButton(
                    icon = Icons.Filled.Cameraswitch, label = stringResource(R.string.group_switch_camera),
                    containerColor = MaterialTheme.colorScheme.surfaceVariant, onClick = onSwitchCamera)
                GroupControlButton(
                    icon = if(state.speakerEnabled) Icons.Filled.VolumeUp else Icons.Filled.VolumeOff,
                    label = stringResource(R.string.group_speaker), containerColor = if(state.speakerEnabled) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                    onClick = onToggleSpeaker)
                GroupControlButton(
                    icon = Icons.Filled.CallEnd,
                    label = stringResource(R.string.stable_call_leave),
                    containerColor = MaterialTheme.colorScheme.error,
                    onClick = onLeave
                )
                }
            }
        }
    }
}

@Composable
private fun ParticipantTile(
    label: String,
    videoTrack: VideoTrack?,
    eglContext: EglBase.Context?,
    mirror: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (videoTrack != null && eglContext != null) {
                WebRtcVideoSurface(
                    videoTrack = videoTrack,
                    eglContext = eglContext,
                    mirror = mirror,
                    zOrderMediaOverlay = false,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Person,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                    Spacer(Modifier.height(2.dp))
                }
            }

            Surface(
                color = Color.Black.copy(alpha = 0.55f),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(8.dp)
            ) {
                Text(
                    text = label,
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun GroupControlButton(
    icon: ImageVector,
    label: String,
    containerColor: Color,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier.widthIn(max = 76.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Surface(
            color = containerColor,
            shape = CircleShape,
            modifier = Modifier.size(52.dp)
        ) {
            IconButton(onClick = onClick, modifier = Modifier.fillMaxSize()) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = contentColorFor(containerColor),
                    modifier = Modifier.size(22.dp)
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
