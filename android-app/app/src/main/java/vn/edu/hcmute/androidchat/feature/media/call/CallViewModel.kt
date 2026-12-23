package vn.edu.hcmute.androidchat.feature.media.call

import vn.edu.hcmute.androidchat.core.ui.UserErrors
import android.content.Context
import androidx.lifecycle.ViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.webrtc.EglBase
import org.webrtc.PeerConnection
import org.webrtc.SessionDescription
import org.webrtc.VideoTrack
import java.util.UUID

class CallViewModel(
    private var signalSender: CallSignalSender? = null,
    private val webRtcFactory: ((Context, CallViewModel) -> WebRtcCallClient)? = null,
    timerDispatcher: CoroutineDispatcher = Dispatchers.Main.immediate
) : ViewModel() {

    private val state = MutableStateFlow(CallUiState())
    val uiState: StateFlow<CallUiState> = state.asStateFlow()

    private val _localVideoTrack = MutableStateFlow<VideoTrack?>(null)
    val localVideoTrack: StateFlow<VideoTrack?> = _localVideoTrack.asStateFlow()

    private val _remoteVideoTrack = MutableStateFlow<VideoTrack?>(null)
    val remoteVideoTrack: StateFlow<VideoTrack?> = _remoteVideoTrack.asStateFlow()

    private val timerScope = CoroutineScope(SupervisorJob() + timerDispatcher)
    private var timerJob: Job? = null

    private val mediaGeneration = java.util.concurrent.atomic.AtomicLong()
    private var webRtcClient: WebRtcCallClient? = null
    private var audioFocus: CallAudioFocus? = null
    private var pendingOfferSdp: String? = null
    private val pendingRemoteIceCandidates = mutableListOf<String>()
    private val earlyIce = NegotiationIceBuffer()
    private var remoteOfferApplied = false
    private var remoteAnswerApplied = false
    private var lifecycleApi: CallSessionApi? = null
    private var localUserId: Long = 0
    val currentUserId: Long get() = localUserId
    private var latestRevision: Long = -1
    private var applicationContext: Context? = null
    private var deadlineJob: Job? = null
    private var negotiationSender: NegotiationSignalSender? = null
    private var negotiationId: String? = null
    private var offerSent = false
    private var connectedReported = false
    private var foreground = true
    private val dismissedCallIds = linkedSetOf<String>()

    fun configureLifecycle(api: CallSessionApi, userId: Long) {
        lifecycleApi = api
        localUserId = userId
    }

    fun attachNegotiationSignaling(sender: NegotiationSignalSender) { negotiationSender = sender }

    fun setAppForeground(visible: Boolean) {
        foreground = visible
        webRtcClient?.setCameraEnabled(visible && state.value.media == CallMedia.VIDEO && state.value.cameraEnabled)
    }

    fun onSessionSnapshot(context: Context?, snapshot: CallSessionSnapshot) {
        if (snapshot.mode != "DIRECT") return
        if (context != null) applicationContext = context.applicationContext
        if (snapshot.callId in dismissedCallIds && !snapshot.isTerminal()) return
        if (!isAvailableForCall && state.value.callId != snapshot.callId) return
        if (state.value.callId == snapshot.callId && snapshot.revision < latestRevision) return
        if (state.value.callId != snapshot.callId) latestRevision = -1
        latestRevision = snapshot.revision
        if (snapshot.isTerminal()) {
            val missed = snapshot.state in setOf("EXPIRED", "RINGING")
            if (state.value.callId == snapshot.callId && snapshot.callId !in dismissedCallIds) {
                if (missed && snapshot.calleeId == localUserId) applicationContext?.let {
                    vn.edu.hcmute.androidchat.feature.media.push.ChatNotificationManager(it).showMissedCallNotification(
                        snapshot.callId, state.value.peerName ?: snapshot.callerName.orEmpty(), snapshot.conversationId,
                        snapshot.media == CallMedia.VIDEO, localUserId)
                }
                stopTimer(); releaseMediaResources()
                state.update { it.copy(phase = when (snapshot.state) {
                    "DECLINED" -> CallPhase.DECLINED
                    "EXPIRED", "RINGING" -> CallPhase.MISSED
                    else -> CallPhase.ENDED
                }, error = if (missed && snapshot.callerId == localUserId) "Người nhận không bắt máy" else null) }
            }
            return
        }
        if (snapshot.calleeId == localUserId && isAvailableForCall) {
            showIncoming(snapshot.callId, snapshot.callerId, snapshot.media, snapshot.conversationId, incomingName(snapshot))
        }
        if (snapshot.callId == state.value.callId && snapshot.state == "RINGING" &&
            state.value.phase in setOf(CallPhase.INCOMING_RINGING, CallPhase.OUTGOING_RINGING)) {
            snapshot.expiresAt?.let { expiry ->
                val remaining = runCatching {
                    (java.time.Instant.parse(expiry).toEpochMilli() - System.currentTimeMillis()).coerceIn(1L, 30_000L)
                }.getOrDefault(30_000L)
                armDeadline(remaining)
            }
        }
        if (snapshot.callId == state.value.callId && snapshot.callerId != localUserId && !snapshot.callerName.isNullOrBlank()) {
            state.update { it.copy(peerName = incomingName(snapshot)) }
        }
        if (snapshot.callerId == localUserId && snapshot.state in setOf("ACCEPTED", "ACTIVE") && !offerSent) {
            val currentContext = context ?: applicationContext ?: return
            state.update { it.copy(phase = CallPhase.CONNECTING) }
            val client = ensureWebRtcClient(currentContext, snapshot.media == CallMedia.VIDEO) ?: return onSignalingFailure("WebRTC initialization failed")
            offerSent = true
            negotiationId = UUID.randomUUID().toString()
            armDeadline(20_000)
            client.createOffer(onSdp = { sdp -> sendSignal(snapshot.conversationId, snapshot.callId, CallSignalTypes.OFFER, snapshot.calleeId, sdp) },
                onError = ::onSignalingFailure)
        }
    }

    val eglBaseContext: EglBase.Context?
        get() = webRtcClient?.eglBaseContext

    private fun incomingName(snapshot: CallSessionSnapshot): String? {
        val app = applicationContext
        val alias = if (app != null && localUserId > 0 && snapshot.conversationId > 0)
            vn.edu.hcmute.androidchat.feature.chat.data.DirectConversationPreferences(app)
                .get(localUserId, snapshot.conversationId).alias.takeIf { it.isNotBlank() } else null
        return alias ?: snapshot.callerName?.takeIf { it.isNotBlank() }
            ?: state.value.peerName.takeIf { state.value.callId == snapshot.callId }
    }

    val isAvailableForCall: Boolean get() = state.value.phase in setOf(CallPhase.IDLE, CallPhase.ENDED, CallPhase.DECLINED, CallPhase.ERROR, CallPhase.MISSED)

    fun attachSignaling(sender: CallSignalSender?) {
        signalSender = sender
    }

    fun startOutgoing(
        calleeId: Long,
        media: CallMedia,
        callId: String,
        conversationId: Long? = null,
        peerName: String? = null
    ) {
        require(calleeId > 0L)
        if (!isAvailableForCall) return
        stopTimer()
        offerSent = false
        negotiationId = null
        latestRevision = -1
        state.value = CallUiState(
            callId = callId,
            peerId = calleeId,
            media = media,
            phase = CallPhase.OUTGOING_RINGING,
            cameraEnabled = (media == CallMedia.VIDEO),
            conversationId = conversationId,
            peerName = peerName
        )
        armDeadline(30_000)
    }

    fun showIncoming(
        callId: String,
        callerId: Long,
        media: CallMedia,
        conversationId: Long? = null,
        peerName: String? = null
    ) {
        require(callId.isNotBlank() && callerId > 0L)
        stopTimer()
        negotiationId = null
        offerSent = false
        remoteOfferApplied = false
        remoteAnswerApplied = false
        state.value = CallUiState(
            callId = callId,
            peerId = callerId,
            media = media,
            phase = CallPhase.INCOMING_RINGING,
            cameraEnabled = (media == CallMedia.VIDEO),
            conversationId = conversationId,
            peerName = peerName
        )
        armDeadline(30_000)
    }

    fun startWebRtcCall(
        context: Context,
        conversationId: Long,
        calleeId: Long,
        media: CallMedia,
        callId: String = UUID.randomUUID().toString(),
        peerName: String? = null
    ) {
        require(calleeId > 0L)
        if (!isAvailableForCall || !hasCallPermissions(context,media)) return
        val api = lifecycleApi
        if (api != null) {
            applicationContext = context.applicationContext
            startOutgoing(calleeId, media, callId, conversationId, peerName)
            timerScope.launch(Dispatchers.Main.immediate) {
                runCatching { api.invite(conversationId, calleeId, media) }.onSuccess { session ->
                    if (state.value.callId != callId || state.value.phase != CallPhase.OUTGOING_RINGING) {
                        runCatching { api.end(session.callId) }; return@onSuccess
                    }
                    state.update { it.copy(callId = session.callId) }
                    latestRevision = session.revision
                    if (!CallSessionRuntime.acquire(context, session.callId, media == CallMedia.VIDEO, ::end, ::setAppForeground)) {
                        runCatching { api.end(session.callId) }; onSignalingFailure("Call service unavailable"); return@onSuccess
                    }
                    CallSessionRuntime.retain(this@CallViewModel)
                    requestAudioFocusSafely(context)
                    if (ensureWebRtcClient(context, media == CallMedia.VIDEO) == null) onSignalingFailure("WebRTC initialization failed")
                    armDeadline(30_000)
                    runCatching { api.get(session.callId) }.onSuccess { onSessionSnapshot(context, it) }
                }.onFailure { if (state.value.callId == callId && !isAvailableForCall) onSignalingFailure(it.message ?: "Call unavailable") }
            }
            return
        }
        releaseMediaResources()
        startOutgoing(
            calleeId = calleeId,
            media = media,
            callId = callId,
            conversationId = conversationId,
            peerName = peerName
        )
        requestAudioFocusSafely(context)
        sendSignal(conversationId, callId, CallSignalTypes.INVITE, calleeId, media.name)

        val client = ensureWebRtcClient(context, media == CallMedia.VIDEO)
        if (client == null) {
            sendSignal(conversationId, callId, CallSignalTypes.END, calleeId, null)
            releaseMediaResources()
            state.update { it.copy(phase = CallPhase.ERROR, error = "error_call") }
        } else {
            client.createOffer(
                onSdp = { sdp ->
                    sendSignal(conversationId, callId, CallSignalTypes.OFFER, calleeId, sdp)
                },
                onError = { err ->
                    if(state.value.callId == callId) onSignalingFailure(err)
                }
            )
        }
    }

    fun acceptIncoming() {
        if (state.value.phase == CallPhase.INCOMING_RINGING) {
            state.update { it.copy(phase = CallPhase.CONNECTING, error = null) }
        }
    }

    fun acceptWebRtcCall(context: Context) {
        val current = state.value
        if (current.phase != CallPhase.INCOMING_RINGING || !hasCallPermissions(context,current.media)) return
        val api = lifecycleApi
        if (api != null && current.callId != null) {
            applicationContext = context.applicationContext
            if (!CallSessionRuntime.acquire(context, current.callId, current.media == CallMedia.VIDEO, ::end, ::setAppForeground)) {
                onSignalingFailure("Call service unavailable"); return
            }
            CallSessionRuntime.retain(this)
            requestAudioFocusSafely(context)
            if (ensureWebRtcClient(context, current.media == CallMedia.VIDEO) == null) {
                onSignalingFailure("WebRTC initialization failed"); return
            }
            acceptIncoming()
            armDeadline(20_000)
            pendingOfferSdp?.let { offer ->
                pendingOfferSdp = null
                onIncomingSignal(context, current.conversationId ?: return@let, current.callId,
                    CallSignalTypes.OFFER, current.peerId ?: return@let, offer, negotiationId)
            }
            timerScope.launch(Dispatchers.Main.immediate) {
                runCatching { api.answer(current.callId) }.onSuccess { onSessionSnapshot(context, it) }
                    .onFailure { if (state.value.callId == current.callId && !isAvailableForCall) onSignalingFailure(it.message ?: "Call unavailable") }
            }
            return
        }

        requestAudioFocusSafely(context)
        val isVideo = current.media == CallMedia.VIDEO
        val client = ensureWebRtcClient(context, isVideo)
        if(client == null) { releaseMediaResources();state.update { it.copy(phase=CallPhase.ERROR,error="WebRTC initialization failed") };return }

        val convId = current.conversationId
        val callId = current.callId
        val peerId = current.peerId

        acceptIncoming()

        if (convId != null && callId != null) {
            sendSignal(convId, callId, CallSignalTypes.ACCEPT, peerId, null)
        }

        val offer = pendingOfferSdp
        if (client != null && offer != null) {
            pendingOfferSdp = null
            client.setRemoteDescription(
                type = SessionDescription.Type.OFFER,
                sdp = offer,
                onDone = {
                    client.createAnswer(
                        onSdp = { answerSdp ->
                            if (convId != null && callId != null) {
                                sendSignal(convId, callId, CallSignalTypes.ANSWER, peerId, answerSdp)
                            }
                        },
                        onError = { err ->
                            state.update { it.copy(phase = CallPhase.ERROR, error = UserErrors.report("CallViewModel", "Call negotiation", IllegalStateException(err))) }
                        }
                    )
                },
                onError = { err ->
                    if(state.value.callId == callId) onSignalingFailure(err)
                }
            )
        }
    }

    fun onIncomingSignal(
        context: Context?,
        conversationId: Long,
        callId: String,
        signalType: String,
        fromUserId: Long,
        sdpOrCandidate: String?,
        negotiationId: String? = null
    ) {
        if (fromUserId <= 0L) return
        if (callId in dismissedCallIds) return
        val active = state.value
        if (signalType != CallSignalTypes.ICE_CANDIDATE) {
            runCatching { android.util.Log.d("CallSignaling", "receive type=$signalType call=$callId phase=${active.phase} epoch=$negotiationId") }
        }
        if (lifecycleApi != null && (active.callId != callId || signalType.uppercase() !in setOf(CallSignalTypes.OFFER, CallSignalTypes.ANSWER, CallSignalTypes.ICE_CANDIDATE))) return
        if (lifecycleApi != null) {
            if (negotiationId.isNullOrBlank()) return
            if (signalType == CallSignalTypes.OFFER) {
                if (remoteOfferApplied || (this.negotiationId != null && this.negotiationId != negotiationId)) {
                    runCatching { android.util.Log.d("CallSignaling", "ignore OFFER call=$callId duplicateOrStaleEpoch=true") }
                    return
                }
                this.negotiationId = negotiationId
            } else if (signalType == CallSignalTypes.ICE_CANDIDATE && this.negotiationId == null && sdpOrCandidate != null) {
                earlyIce.add(negotiationId, sdpOrCandidate)
                return
            } else if (negotiationId != this.negotiationId) return
        }
        if (!isAvailableForCall && (active.callId != callId || active.peerId != fromUserId || active.conversationId != conversationId)) return
        if (isAvailableForCall && signalType.uppercase() !in setOf(CallSignalTypes.INVITE,CallSignalTypes.OFFER)) return
        when (signalType.uppercase()) {
            CallSignalTypes.INVITE -> {
                if (!isAvailableForCall) return // Duplicate invite must not reset an active negotiation/media session.
                val media = if (sdpOrCandidate.equals(CallMedia.VIDEO.name, ignoreCase = true)) {
                    CallMedia.VIDEO
                } else {
                    CallMedia.AUDIO
                }
                showIncoming(
                    callId = callId,
                    callerId = fromUserId.coerceAtLeast(1L),
                    media = media,
                    conversationId = conversationId
                )
            }

            CallSignalTypes.OFFER -> {
                if (isAvailableForCall) {
                    val detectedMedia = if (sdpOrCandidate?.contains("m=video") == true) {
                        CallMedia.VIDEO
                    } else {
                        CallMedia.AUDIO
                    }
                    showIncoming(
                        callId = callId,
                        callerId = fromUserId.coerceAtLeast(1L),
                        media = detectedMedia,
                        conversationId = conversationId
                    )
                }
                val activeClient = webRtcClient
                if (activeClient != null && sdpOrCandidate != null && state.value.phase in setOf(CallPhase.CONNECTING, CallPhase.CONNECTED)) {
                    remoteOfferApplied = true
                    activeClient.setRemoteDescription(
                        type = SessionDescription.Type.OFFER,
                        sdp = sdpOrCandidate,
                        onDone = {
                            if (lifecycleApi != null && negotiationId != null) earlyIce.take(negotiationId).forEach(activeClient::addIceCandidateJson)
                            activeClient.createAnswer(onSdp = { answer ->
                                sendSignal(conversationId, callId, CallSignalTypes.ANSWER, fromUserId, answer)
                            }, onError = ::onSignalingFailure)
                        },
                        onError = ::onSignalingFailure
                    )
                } else if (sdpOrCandidate != null) {
                    pendingOfferSdp = sdpOrCandidate
                }
            }

            CallSignalTypes.ACCEPT -> {
                if (state.value.callId == callId && state.value.phase == CallPhase.OUTGOING_RINGING) {
                    state.update { it.copy(phase = CallPhase.CONNECTING) }
                }
            }

            CallSignalTypes.ANSWER -> {
                if (lifecycleApi != null && remoteAnswerApplied) return
                if (state.value.callId != null && state.value.callId != callId) return
                val client = webRtcClient // Never acquire media because an unsolicited ANSWER arrived.
                if (client != null && sdpOrCandidate != null) {
                    remoteAnswerApplied = true
                    client.setRemoteDescription(
                        type = SessionDescription.Type.ANSWER,
                        sdp = sdpOrCandidate,
                        onDone = { /* Native connection-state callback is the only media-connected signal. */ },
                        onError = { err -> if(state.value.callId == callId) onSignalingFailure(err) }
                    )
                }
            }

            CallSignalTypes.ICE_CANDIDATE -> {
                if (state.value.callId != null && state.value.callId != callId) return
                if (sdpOrCandidate.isNullOrBlank()) return
                val client = webRtcClient
                if (client != null) {
                    client.addIceCandidateJson(sdpOrCandidate)
                } else {
                    pendingRemoteIceCandidates.add(sdpOrCandidate)
                }
            }

            CallSignalTypes.DECLINE -> {
                if (state.value.callId == null || state.value.callId == callId) {
                    stopTimer()
                    releaseMediaResources()
                    state.update { it.copy(phase = CallPhase.DECLINED) }
                }
            }

            CallSignalTypes.END -> {
                if (state.value.callId == null || state.value.callId == callId) {
                    stopTimer()
                    releaseMediaResources()
                    state.update { it.copy(phase = CallPhase.ENDED) }
                }
            }
        }
    }

    fun declineIncoming() {
        val current = state.value
        if (current.phase == CallPhase.INCOMING_RINGING) {
            lifecycleApi?.let { api -> current.callId?.let { id -> timerScope.launch { runCatching { api.decline(id) } } } }
            if (current.conversationId != null && current.callId != null) {
                sendSignal(
                    current.conversationId,
                    current.callId,
                    CallSignalTypes.DECLINE,
                    current.peerId,
                    null
                )
            }
            stopTimer()
            releaseMediaResources()
            state.value = current.copy(phase = CallPhase.DECLINED)
        }
    }

    fun markConnected() {
        if (state.value.phase in setOf(CallPhase.OUTGOING_RINGING, CallPhase.CONNECTING, CallPhase.INCOMING_RINGING) ||
            state.value.phase == CallPhase.RECONNECTING
        ) {
            deadlineJob?.cancel()
            state.value = state.value.copy(phase = CallPhase.CONNECTED, error = null)
            if (!connectedReported) {
                connectedReported = true
                lifecycleApi?.let { api -> state.value.callId?.let { id ->
                    timerScope.launch { runCatching { api.connected(id) } }
                } }
            }
            startTimerIfNeeded()
        }
    }

    fun onSignalingFailure(message: String) {
        if (isAvailableForCall) return
        UserErrors.report("CallViewModel", "Call signaling", IllegalStateException(message))
        val failedId = state.value.callId
        lifecycleApi?.let { api -> failedId?.let { id -> timerScope.launch { runCatching { api.end(id, "FAILED") } } } }
        stopTimer();releaseMediaResources()
        runCatching { android.util.Log.w("CallSignaling", "call failed id=$failedId") }
        state.update { it.copy(phase=CallPhase.ERROR,error="error_unreachable") }
    }

    fun onTransportLost() {
        if (state.value.phase == CallPhase.CONNECTED) {
            stopTimer()
            state.value = state.value.copy(phase = CallPhase.RECONNECTING, error = "error_reconnecting")
            armDeadline(15_000)
        }
    }

    fun onTransportRestored() {
        if (state.value.phase == CallPhase.RECONNECTING && webRtcClient?.isConnected() == true) markConnected()
    }

    fun onTimeout() {
        if (state.value.phase == CallPhase.OUTGOING_RINGING ||
            state.value.phase == CallPhase.INCOMING_RINGING ||
            state.value.phase == CallPhase.RECONNECTING || state.value.phase == CallPhase.CONNECTING
        ) {
            val ringing = state.value.phase in setOf(CallPhase.INCOMING_RINGING, CallPhase.OUTGOING_RINGING)
            val incoming = state.value.phase == CallPhase.INCOMING_RINGING
            if (incoming) applicationContext?.let { context ->
                state.value.callId?.let { id ->
                    vn.edu.hcmute.androidchat.feature.media.push.ChatNotificationManager(context)
                        .showMissedCallNotification(id, state.value.peerName.orEmpty(), state.value.conversationId,
                            state.value.media == CallMedia.VIDEO, localUserId)
                }
            }
            lifecycleApi?.let { api -> state.value.callId?.let { id -> timerScope.launch { runCatching { api.end(id, if (ringing) "TIMEOUT" else "FAILED") } } } }
            stopTimer()
            releaseMediaResources()
            state.value = state.value.copy(phase = if (ringing) CallPhase.MISSED else CallPhase.ERROR,
                error = if (incoming) null else if (ringing) "Người nhận không bắt máy" else "Không liên lạc được")
        }
    }

    fun toggleMicrophone() {
        val nextMuted = !state.value.microphoneMuted
        state.value = state.value.copy(microphoneMuted = nextMuted)
        webRtcClient?.setMicEnabled(!nextMuted)
    }

    fun toggleCamera() {
        val nextEnabled = !state.value.cameraEnabled
        state.value = state.value.copy(cameraEnabled = nextEnabled)
        webRtcClient?.setCameraEnabled(nextEnabled && foreground)
    }

    fun toggleSpeaker() {
        val nextSpeaker = !state.value.speakerEnabled
        state.value = state.value.copy(speakerEnabled = nextSpeaker)
        audioFocus?.setSpeakerphoneOn(nextSpeaker)
    }

    fun switchCamera() {
        webRtcClient?.switchCamera { isFront ->
            state.value = state.value.copy(isFrontCamera = isFront)
        }
    }

    fun end() {
        val current = state.value
        if (!isAvailableForCall) {
            lifecycleApi?.let { api -> current.callId?.let { id -> timerScope.launch { runCatching { api.end(id) } } } }
            if (current.phase != CallPhase.ENDED &&
                current.phase != CallPhase.DECLINED &&
                current.conversationId != null &&
                current.callId != null
            ) {
                sendSignal(
                    current.conversationId,
                    current.callId,
                    CallSignalTypes.END,
                    current.peerId,
                    null
                )
            }
            stopTimer()
            releaseMediaResources()
            state.value = current.copy(phase = CallPhase.ENDED)
        }
    }

    private fun ensureWebRtcClient(context: Context, isVideo: Boolean): WebRtcCallClient? {
        webRtcClient?.let { return it }
        val generation = mediaGeneration.get()
        val created = runCatching {
            webRtcFactory?.invoke(context, this) ?: WebRtcCallClient(
                context = context,
                onLocalIceCandidate = { candidate ->
                    if (generation != mediaGeneration.get()) return@WebRtcCallClient
                    val current = state.value
                    val convId = current.conversationId
                    val callId = current.callId
                    if (convId != null && callId != null) {
                        sendSignal(
                            convId,
                            callId,
                            CallSignalTypes.ICE_CANDIDATE,
                            current.peerId,
                            WebRtcCallClient.iceCandidateToJson(candidate)
                        )
                    }
                },
                onLocalVideoTrack = { track ->
                    if (generation == mediaGeneration.get()) _localVideoTrack.value = track
                },
                onRemoteVideoTrack = { track ->
                    if (generation == mediaGeneration.get()) _remoteVideoTrack.value = track
                },
                onRemoteCameraEnabled = { enabled ->
                    if (generation == mediaGeneration.get()) onRemoteCameraChanged(enabled)
                },
                onConnectionStateChanged = { peerState ->
                    if (generation != mediaGeneration.get()) return@WebRtcCallClient
                    when (peerState) {
                        PeerConnection.PeerConnectionState.CONNECTED -> markConnected()
                        PeerConnection.PeerConnectionState.DISCONNECTED -> onTransportLost()
                        PeerConnection.PeerConnectionState.FAILED -> onSignalingFailure("WebRTC connection failed")
                        else -> Unit
                    }
                }
            )
        }.getOrNull() ?: return null

        if (!created.start(isVideo)) {
            created.close()
            return null
        }
        webRtcClient = created
        created.setCameraEnabled(foreground && isVideo && state.value.cameraEnabled)
        _localVideoTrack.value = created.localVideoTrackFlow.value
        _remoteVideoTrack.value = created.remoteVideoTrackFlow.value

        if (pendingRemoteIceCandidates.isNotEmpty()) {
            val queued = pendingRemoteIceCandidates.toList()
            pendingRemoteIceCandidates.clear()
            queued.forEach { created.addIceCandidateJson(it) }
        }
        return created
    }

    internal fun onRemoteCameraChanged(enabled: Boolean) {
        if (state.value.media == CallMedia.VIDEO && state.value.phase in setOf(
                CallPhase.CONNECTING, CallPhase.CONNECTED, CallPhase.RECONNECTING)) {
            state.update { it.copy(remoteCameraEnabled = enabled) }
        }
    }

    private fun requestAudioFocusSafely(context: Context) {
        runCatching {
            audioFocus?.abandon()
            audioFocus = CallAudioFocus(context) {
                if (!state.value.microphoneMuted && state.value.phase == CallPhase.CONNECTED) {
                    toggleMicrophone()
                }
            }.also { it.request() }
        }
    }

    private fun sendSignal(
        conversationId: Long,
        callId: String,
        signalType: String,
        targetUserId: Long?,
        sdpOrCandidate: String?
    ) {
        if(state.value.callId != callId) return
        if (signalType != CallSignalTypes.ICE_CANDIDATE) {
            runCatching { android.util.Log.d("CallSignaling", "send type=$signalType call=$callId epoch=$negotiationId") }
        }
        if(state.value.phase in setOf(CallPhase.IDLE,CallPhase.ENDED,CallPhase.DECLINED,CallPhase.ERROR,CallPhase.MISSED) && signalType !in setOf(CallSignalTypes.END,CallSignalTypes.DECLINE)) return
        if (lifecycleApi != null) {
            if (signalType !in setOf(CallSignalTypes.OFFER, CallSignalTypes.ANSWER, CallSignalTypes.ICE_CANDIDATE)) return
            negotiationSender?.invoke(conversationId, callId, signalType, targetUserId, sdpOrCandidate, negotiationId)
                ?: signalSender?.invoke(conversationId, callId, signalType, targetUserId, sdpOrCandidate)
            return
        }
        signalSender?.invoke(conversationId, callId, signalType, targetUserId, sdpOrCandidate)
    }

    private fun startTimerIfNeeded() {
        if (timerJob?.isActive == true) return
        timerJob = timerScope.launch {
            while (isActive && state.value.phase == CallPhase.CONNECTED) {
                delay(1_000L)
                if (state.value.phase == CallPhase.CONNECTED) {
                    state.update { it.copy(elapsedSeconds = it.elapsedSeconds + 1L) }
                }
            }
        }
    }

    private fun stopTimer() {
        timerJob?.cancel()
        timerJob = null
    }

    private fun armDeadline(milliseconds: Long) {
        deadlineJob?.cancel()
        val callId = state.value.callId
        deadlineJob = timerScope.launch { delay(milliseconds); if (state.value.callId == callId) onTimeout() }
    }

    private fun releaseMediaResources() {
        state.value.callId?.let { dismissedCallIds.add(it) }
        if (dismissedCallIds.size > 100) dismissedCallIds.remove(dismissedCallIds.first())
        deadlineJob?.cancel()
        CallSessionRuntime.release(state.value.callId)
        mediaGeneration.incrementAndGet()
        pendingOfferSdp = null
        pendingRemoteIceCandidates.clear()
        earlyIce.clear()
        remoteOfferApplied = false
        remoteAnswerApplied = false
        negotiationId = null
        offerSent = false
        connectedReported = false
        runCatching { webRtcClient?.close() }
        webRtcClient = null
        _localVideoTrack.value = null
        _remoteVideoTrack.value = null
        runCatching { audioFocus?.abandon() }
        audioFocus = null
    }

    override fun onCleared() {
        if (CallSessionRuntime.owns(state.value.callId)) return
        end()
        timerScope.cancel()
    }
}
