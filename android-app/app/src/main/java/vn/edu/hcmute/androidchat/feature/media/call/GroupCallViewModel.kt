package vn.edu.hcmute.androidchat.feature.media.call

import vn.edu.hcmute.androidchat.core.ui.UserErrors

import android.content.Context
import androidx.lifecycle.ViewModel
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
import kotlinx.coroutines.launch
import org.webrtc.EglBase
import org.webrtc.PeerConnection
import org.webrtc.SessionDescription
import org.webrtc.VideoTrack
import java.util.UUID

class GroupCallViewModel(
    private var signalSender: CallSignalSender? = null,
    private val peerClientFactory: ((Context, Long, GroupCallViewModel) -> WebRtcCallClient)? = null,
    dispatcher: kotlinx.coroutines.CoroutineDispatcher = Dispatchers.Main.immediate
) : ViewModel() {
    private val state = MutableStateFlow(GroupCallUiState())
    val uiState: StateFlow<GroupCallUiState> = state.asStateFlow()
    private val localTrack = MutableStateFlow<VideoTrack?>(null)
    val localVideoTrack: StateFlow<VideoTrack?> = localTrack.asStateFlow()
    private val remoteTracks = MutableStateFlow<Map<Long, VideoTrack>>(emptyMap())
    val remoteVideoTracks: StateFlow<Map<Long, VideoTrack>> = remoteTracks.asStateFlow()
    private val scope = CoroutineScope(SupervisorJob() + dispatcher)
    private var api: CallSessionApi? = null
    private var localId = 0L
    private var context: Context? = null
    private val dismissedCalls = mutableSetOf<String>()
    private var consented = false
    @Volatile private var generation = 0L
    private var media: LocalCallMedia? = null
    private var focus: CallAudioFocus? = null
    private var foreground = true
    private val peers = java.util.concurrent.ConcurrentHashMap<Long, WebRtcCallClient>()
    private val negotiations = java.util.concurrent.ConcurrentHashMap<Long, String>()
    private val pendingIce = java.util.concurrent.ConcurrentHashMap<Long, java.util.concurrent.CopyOnWriteArrayList<Pair<String?, String>>>()
    private val peerRecoveryJobs = mutableMapOf<Long, Job>()
    private val peerRecoveryAttempts = mutableMapOf<Long, Int>()
    private val peerDeadlines = mutableMapOf<Long, Job>()
    private val peerEpochs = java.util.concurrent.ConcurrentHashMap<Long, Long>()
    private val receivedOffers = java.util.concurrent.ConcurrentHashMap.newKeySet<Pair<Long, String>>()
    private val receivedAnswers = java.util.concurrent.ConcurrentHashMap.newKeySet<Pair<Long, String>>()
    private var nextPeerEpoch = 0L
    private var heartbeatJob: Job? = null
    private var mediaOrphanJob: Job? = null
    private var invitationDeadline: Job? = null
    private var transportDeadline: Job? = null
    private var recoveryJob: Job? = null
    private var negotiationSender: NegotiationSignalSender? = null
    private val membership = GroupCallMembership()
    private val peerRecovery = GroupPeerRecovery(
        localId = { localId },
        rebuild = { peer, epoch ->
            removePeer(peer)
            ensurePeer(peer, initiateOffer = epoch != null, offerEpoch = epoch)
        },
        requestOffer = { peer, epoch ->
            val current = state.value
            current.conversationId?.let { conv -> current.callId?.let { call ->
                negotiationSender?.invoke(conv, call, CallSignalTypes.RENEGOTIATE, peer, null, epoch)
            } }
        }
    )
    val eglBaseContext: EglBase.Context? get() = media?.eglContext ?: peers.values.firstOrNull()?.eglBaseContext
    val isAvailableForCall: Boolean get() = state.value.phase in setOf(GroupCallPhase.IDLE, GroupCallPhase.LEFT, GroupCallPhase.ERROR)

    fun configureLifecycle(api: CallSessionApi, userId: Long) { this.api = api; localId = userId }
    fun attachSignaling(sender: CallSignalSender?) { signalSender = sender }
    fun attachNegotiationSignaling(sender: NegotiationSignalSender) { negotiationSender = sender }

    private var namesJob: Job? = null
    private fun loadParticipantNames(conversationId: Long, callId: String) {
        val service = api ?: return
        namesJob?.cancel()
        val epoch = generation
        namesJob = scope.launch {
            runCatching { service.memberNames(conversationId) }.onSuccess { names ->
                state.update { if (it.callId == callId && generation == epoch) it.copy(participantNames = it.participantNames + names) else it }
            }
        }
    }

    fun switchCamera() {
        if (state.value.media == CallMedia.VIDEO && state.value.cameraEnabled) {
            media?.switchCamera { isFront -> state.update { it.copy(isFrontCamera = isFront) } }
        }
    }
    fun toggleSpeaker() {
        state.update { it.copy(speakerEnabled = !it.speakerEnabled) }
        focus?.setSpeakerphoneOn(state.value.speakerEnabled)
    }

    fun onSessionSnapshot(context: Context?, snapshot: CallSessionSnapshot, restartPeers: Boolean = false) {
        if (snapshot.mode != "GROUP" || (!consented && snapshot.callId in dismissedCalls)) return
        val current = state.value
        if (!isAvailableForCall && current.callId != snapshot.callId) return
        if (current.callId == snapshot.callId && snapshot.revision < current.revision) return
        if (snapshot.isTerminal() || localId in snapshot.declinedParticipantIds) {
            if (current.callId == snapshot.callId) finishLocal(GroupCallPhase.LEFT)
            return
        }
        if (!restartPeers && recoveryJob?.isActive == true) return
        if (consented && localId !in snapshot.activeParticipantIds) {
            if (current.phase != GroupCallPhase.JOINING) {
                finishLocal(GroupCallPhase.ERROR)
                state.update { it.copy(error = "error_call") }
            }
            return
        }
        if (context != null) this.context = context.applicationContext
        state.value = current.copy(callId = snapshot.callId, conversationId = snapshot.conversationId,
            localUserId = localId, callerId = snapshot.callerId, media = snapshot.media, participantIds = snapshot.activeParticipantIds,
            revision = snapshot.revision, expiresAt = snapshot.expiresAt,
            participantNames = (if (current.callId == snapshot.callId) current.participantNames else emptyMap()) + snapshot.callerName?.let { mapOf(snapshot.callerId to it) }.orEmpty(),
            speakerEnabled = if (current.callId == snapshot.callId) current.speakerEnabled else true,
            connectedAtElapsedMs = if (current.callId == snapshot.callId) current.connectedAtElapsedMs else null,
            phase = if (consented) GroupCallPhase.JOINED else GroupCallPhase.RINGING,
            cameraEnabled = if (current.callId == snapshot.callId) current.cameraEnabled else snapshot.media == CallMedia.VIDEO)
        val connected = snapshot.connectedAt?.let { raw -> runCatching {
            android.os.SystemClock.elapsedRealtime() - java.time.Duration.between(java.time.Instant.parse(raw), java.time.Instant.now()).toMillis().coerceAtLeast(0)
        }.getOrNull() }
        state.update { it.copy(connectedAtElapsedMs = it.connectedAtElapsedMs ?: connected) }
        if (current.callId != snapshot.callId || snapshot.activeParticipantIds.any { it != localId && it !in current.participantNames }) loadParticipantNames(snapshot.conversationId, snapshot.callId)
        if (!consented) {
            invitationDeadline?.cancel()
            invitationDeadline = scope.launch { delay(30_000); if (!consented && state.value.callId == snapshot.callId) declineIncoming() }
            return
        }
        invitationDeadline?.cancel()
        if (heartbeatJob?.isActive != true) heartbeatJob = scope.launch {
            val callId = snapshot.callId
            while (consented && state.value.callId == callId) {
                try { api?.heartbeatGroup(callId) }
                catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
                catch (failure: Exception) { UserErrors.report("GroupCallViewModel", "Call heartbeat", failure) }
                delay(5_000)
            }
        }
        val allowed = snapshot.activeParticipantIds - localId
        state.update { it.copy(peerFailures = it.peerFailures.filterKeys { peer -> peer in allowed }) }
        (peers.keys - allowed).toList().forEach { peerRecovery.forget(it); removePeer(it) }
        if (restartPeers) peerRecovery.restart(allowed)
        else allowed.forEach { peer -> ensurePeer(peer, initiateOffer = localId < peer) }
    }

    fun joinCall(context: Context?, conversationId: Long, callId: String, localUserId: Long,
        media: CallMedia = CallMedia.VIDEO, initialParticipants: Set<Long> = emptySet()) {
        require(conversationId > 0 && localUserId > 0 && callId.isNotBlank())
        val lifecycle = api
        if (lifecycle == null) {
            if (context != null && !hasCallPermissions(context, media)) return
            state.value = GroupCallUiState(callId, initialParticipants + localUserId, GroupCallPhase.JOINED,
                conversationId, localUserId, media, cameraEnabled = media == CallMedia.VIDEO)
            consented = true
            signalSender?.invoke(conversationId, callId, CallSignalTypes.GROUP_JOIN, null, media.name)
            return
        }
        if (context == null || !hasCallPermissions(context, media) || consented || state.value.phase == GroupCallPhase.JOINING) return
        val pending = state.value.takeIf { it.phase == GroupCallPhase.RINGING && it.conversationId == conversationId }
        this.context = context.applicationContext
        localId = localUserId
        state.update { it.copy(phase = GroupCallPhase.JOINING, error = null) }
        val requestGeneration = ++generation
        scope.launch {
            var session: CallSessionSnapshot? = null
            runCatching {
                session = pending?.callId?.let { lifecycle.get(it) }
                    ?: callId.takeIf { runCatching { UUID.fromString(it) }.isSuccess }?.let { lifecycle.get(it) }
                    ?: lifecycle.active(conversationId).firstOrNull { !it.isTerminal() && it.mode == "GROUP" }
                    ?: lifecycle.inviteGroup(conversationId, lifecycle.members(conversationId).ifEmpty { initialParticipants } - localId, media)
                val resolved = requireNotNull(session)
                dismissedCalls.remove(resolved.callId)
                check(!resolved.isTerminal()) { "Call has ended" }
                check(requestGeneration == generation) { "Call cancelled" }
                state.value = GroupCallUiState(callId = resolved.callId, conversationId = conversationId,
                    localUserId = localId, media = resolved.media, cameraEnabled = resolved.media == CallMedia.VIDEO,
                    participantIds = resolved.activeParticipantIds + localId,
                    phase = GroupCallPhase.JOINING)
                check(CallSessionRuntime.acquire(context, resolved.callId, resolved.media == CallMedia.VIDEO,
                    ::leaveCall, ::setAppForeground)) { "Another call is active" }
                CallSessionRuntime.retain(this@GroupCallViewModel)
                if (peerClientFactory == null) this@GroupCallViewModel.media = LocalCallMedia(context, resolved.media == CallMedia.VIDEO)
                localTrack.value = this@GroupCallViewModel.media?.videoTrack
                focus = CallAudioFocus(context) { if (!state.value.microphoneMuted) toggleMicrophone() }.also { check(it.request()) { "Audio focus unavailable" }; it.setSpeakerphoneOn(true) }
                consented = true
                val joined = membership.join(lifecycle, resolved.callId) { requestGeneration == generation }
                    ?: return@launch
                if (requestGeneration == generation) onSessionSnapshot(context, joined)
                else runCatching { membership.leave(lifecycle, resolved.callId) }
            }.onFailure { failure ->
                session?.let { runCatching { membership.leave(lifecycle, it.callId) } }
                if (requestGeneration == generation) {
                    finishLocal(GroupCallPhase.ERROR)
                    state.update { it.copy(error = UserErrors.report("GroupCallViewModel", "Call unavailable", failure)) }
                }
            }
        }
    }

    fun acceptIncoming(context: Context) {
        val current = state.value
        joinCall(context, current.conversationId ?: return, current.callId ?: return,
            localId, current.media, current.participantIds)
    }

    fun declineIncoming() {
        val id = state.value.callId
        api?.let { service -> if (id != null) scope.launch { runCatching { service.declineGroup(id) } } }
        finishLocal(GroupCallPhase.LEFT)
    }

    fun onParticipantJoined(context: Context?, participantId: Long, initiateOffer: Boolean = true) {
        if (!consented || participantId <= 0) return
        state.update { it.copy(participantIds = it.participantIds + participantId) }
        if (context != null) this.context = context.applicationContext
        if (api != null) ensurePeer(participantId, initiateOffer)
    }

    fun onParticipantLeft(participantId: Long) {
        peerRecoveryAttempts.remove(participantId)
        peerRecovery.forget(participantId)
        state.update { it.copy(participantIds = it.participantIds - participantId, peerFailures = it.peerFailures - participantId) }
        removePeer(participantId)
    }

    fun onIncomingSignal(context: Context?, conversationId: Long, callId: String, signalType: String,
        fromUserId: Long, targetUserId: Long? = null, sdpOrCandidate: String? = null, negotiationId: String? = null) {
        val current = state.value
        if (!consented || current.callId != callId || current.conversationId != conversationId ||
            (targetUserId != null && targetUserId != current.localUserId) || fromUserId == current.localUserId) return
        if (api == null) {
            when (signalType) {
                CallSignalTypes.GROUP_JOIN -> onParticipantJoined(context, fromUserId)
                CallSignalTypes.GROUP_LEAVE, CallSignalTypes.END -> onParticipantLeft(fromUserId)
            }
            return
        }
        if (fromUserId !in current.participantIds) return
        if (context != null) this.context = context.applicationContext
        when (signalType.uppercase()) {
            CallSignalTypes.RENEGOTIATE -> {
                if (negotiationId == null) return
                peerRecovery.onRequest(fromUserId, negotiationId)
            }
            CallSignalTypes.OFFER -> {
                if (fromUserId > localId || negotiationId.isNullOrBlank() || sdpOrCandidate == null) return
                if (!peerRecovery.acceptOffer(fromUserId, negotiationId)) return
                if (negotiations[fromUserId] != null && negotiations[fromUserId] != negotiationId) removePeer(fromUserId)
                if (!receivedOffers.add(fromUserId to negotiationId)) return
                negotiations[fromUserId] = negotiationId
                val client = ensurePeer(fromUserId, false) ?: return
                val sessionGeneration = generation
                client.setRemoteDescription(SessionDescription.Type.OFFER, sdpOrCandidate, onDone = offerReady@ {
                    if (sessionGeneration != generation || peers[fromUserId] !== client) return@offerReady
                    flushIce(fromUserId, client)
                    client.createAnswer(onSdp = {
                        if (sessionGeneration == generation && peers[fromUserId] === client) send(fromUserId, CallSignalTypes.ANSWER, it)
                    }, onError = { if (sessionGeneration == generation && peers[fromUserId] === client) failPeer(fromUserId, it) })
                }, onError = { if (sessionGeneration == generation && peers[fromUserId] === client) failPeer(fromUserId, it) })
            }
            CallSignalTypes.ANSWER -> {
                if (negotiationId == null || negotiations[fromUserId] != negotiationId || sdpOrCandidate == null) return
                if (!receivedAnswers.add(fromUserId to negotiationId)) return
                val client = peers[fromUserId] ?: return
                val sessionGeneration = generation
                client.setRemoteDescription(SessionDescription.Type.ANSWER, sdpOrCandidate,
                    onDone = { if (sessionGeneration == generation && peers[fromUserId] === client) flushIce(fromUserId, client) },
                    onError = { if (sessionGeneration == generation && peers[fromUserId] === client) failPeer(fromUserId, it) })
            }
            CallSignalTypes.ICE_CANDIDATE -> {
                if (negotiationId == null || sdpOrCandidate == null) return
                val client = peers[fromUserId]
                if (client != null && negotiations[fromUserId] == negotiationId) client.addIceCandidateJson(sdpOrCandidate)
                else pendingIce.getOrPut(fromUserId) { java.util.concurrent.CopyOnWriteArrayList() }.let { if (it.size < 64) it.add(negotiationId to sdpOrCandidate) }
            }
        }
    }

    private fun ensurePeer(peerId: Long, initiateOffer: Boolean, offerEpoch: String? = null): WebRtcCallClient? {
        if (!consented || peerId == localId) return null
        peers[peerId]?.let { return it }
        val app = context ?: return null
        val epoch = generation
        val peerEpoch = ++nextPeerEpoch
        peerEpochs[peerId] = peerEpoch
        val client = peerClientFactory?.invoke(app, peerId, this) ?: WebRtcCallClient(app,
            onLocalIceCandidate = { if (epoch == generation && peerEpochs[peerId] == peerEpoch) send(peerId, CallSignalTypes.ICE_CANDIDATE, WebRtcCallClient.iceCandidateToJson(it)) },
            onRemoteVideoTrack = { track -> if (epoch == generation && peerEpochs[peerId] == peerEpoch) remoteTracks.update { if (track == null) it - peerId else it + (peerId to track) } },
            onConnectionStateChanged = { connection -> scope.launch {
                if (epoch != generation || peerEpochs[peerId] != peerEpoch) return@launch
                when (connection) {
                    PeerConnection.PeerConnectionState.CONNECTED -> {
                        onPeerConnected(peerId)
                        val callId = state.value.callId
                        if (callId != null) api?.let { service -> runCatching { service.connected(callId) } }
                    }
                    PeerConnection.PeerConnectionState.DISCONNECTED -> {
                        state.update { it.copy(connectedParticipantIds = it.connectedParticipantIds - peerId) }
                        schedulePeerRecovery(peerId, 5_000)
                        checkMediaOrphan()
                    }
                    PeerConnection.PeerConnectionState.FAILED -> failPeer(peerId, "Participant disconnected")
                    else -> Unit
                }
            } }, sharedMedia = media)
        if (!client.start(state.value.media == CallMedia.VIDEO)) { client.close(); return null }
        peers[peerId] = client
        armPeerDeadline(peerId, 30_000)
        if (initiateOffer) {
            negotiations[peerId] = offerEpoch ?: UUID.randomUUID().toString()
            client.createOffer(onSdp = { if (epoch == generation && peerEpochs[peerId] == peerEpoch) send(peerId, CallSignalTypes.OFFER, it) },
                onError = { if (epoch == generation && peerEpochs[peerId] == peerEpoch) failPeer(peerId, it) })
        }
        return client
    }

    private fun flushIce(peerId: Long, client: WebRtcCallClient) {
        pendingIce.remove(peerId)?.filter { it.first == negotiations[peerId] }?.forEach { client.addIceCandidateJson(it.second) }
    }

    private fun send(peerId: Long, type: String, payload: String?) {
        val current = state.value
        val conv = current.conversationId ?: return
        val id = current.callId ?: return
        negotiationSender?.invoke(conv, id, type, peerId, payload, negotiations[peerId])
            ?: signalSender?.invoke(conv, id, type, peerId, payload)
    }

    internal fun onPeerConnected(peerId: Long, connectedAt: Long = android.os.SystemClock.elapsedRealtime()) {
        if (!consented || peerId !in state.value.participantIds) return
        mediaOrphanJob?.cancel(); mediaOrphanJob = null
        peerRecoveryJobs.remove(peerId)?.cancel()
        peerRecoveryAttempts.remove(peerId)
        peerDeadlines.remove(peerId)?.cancel()
        state.update {
            val connected = it.connectedParticipantIds + peerId
            val allConnected = connected.containsAll(it.participantIds - localId)
            it.copy(connectedParticipantIds = connected, connectedAtElapsedMs = it.connectedAtElapsedMs ?: connectedAt,
                peerFailures = if (allConnected) emptyMap() else it.peerFailures - peerId,
                error = if (allConnected) null else it.error)
        }
    }

    internal fun onPeerTimedOut(peerId: Long) {
        if (!consented || peerId !in state.value.participantIds) return
        state.update { it.copy(peerFailures = it.peerFailures + (peerId to GroupPeerFailure.TIMEOUT)) }
        schedulePeerRecovery(peerId, 0)
    }

    private fun armPeerDeadline(peerId: Long, millis: Long) {
        peerDeadlines.remove(peerId)?.cancel()
        peerDeadlines[peerId] = scope.launch {
            delay(millis)
            // Keep the peer alive: delayed ICE may still connect after the grace period.
            onPeerTimedOut(peerId)
        }
    }

    private fun failPeer(peerId: Long, message: String) {
        UserErrors.report("GroupCallViewModel", "Call peer $peerId", IllegalStateException(message))
        state.update { it.copy(connectedParticipantIds = it.connectedParticipantIds - peerId, peerFailures = it.peerFailures + (peerId to GroupPeerFailure.DISCONNECTED)) }
        schedulePeerRecovery(peerId, 0)
        checkMediaOrphan()
    }

    fun retryPeer(peerId: Long) {
        if (peerId !in state.value.participantIds || !consented) return
        peerRecoveryAttempts.remove(peerId)
        schedulePeerRecovery(peerId, 0)
    }

    private fun checkMediaOrphan() {
        if (state.value.connectedAtElapsedMs == null || state.value.connectedParticipantIds.isNotEmpty() || mediaOrphanJob?.isActive == true) return
        mediaOrphanJob = scope.launch {
            delay(20_000)
            if (consented && state.value.connectedParticipantIds.isEmpty()) leaveCall()
        }
    }

    private fun schedulePeerRecovery(peerId: Long, waitMs: Long) {
        if (!consented || peerId !in state.value.participantIds || peerRecoveryJobs[peerId]?.isActive == true) return
        val epoch = generation
        peerRecoveryJobs[peerId] = scope.launch {
            delay(waitMs)
            if (epoch != generation || !consented || peerId !in state.value.participantIds || peerId in state.value.connectedParticipantIds) return@launch
            val attempts = peerRecoveryAttempts[peerId] ?: 0
            if (attempts >= 3) return@launch
            peerRecoveryAttempts[peerId] = attempts + 1
            // A fresh peer creates new ICE credentials; only this pair renegotiates.
            peerRecoveryJobs.remove(peerId)
            peerRecovery.restart(setOf(peerId))
        }
    }

    fun reconnectCall() {
        if (recoveryJob?.isActive == true || state.value.phase == GroupCallPhase.JOINING) return
        val current = state.value
        if (current.phase == GroupCallPhase.JOINED && current.peerFailures.isNotEmpty()) {
            current.peerFailures.keys.forEach(::retryPeer)
            return
        }
        val callId = current.callId ?: return
        val conversationId = current.conversationId ?: return
        val app = context
        if (!consented && app == null) return
        val service = api ?: return
        val epoch = ++generation
        transportDeadline?.cancel()
        state.update { it.copy(phase = GroupCallPhase.RECONNECTING, error = null, peerFailures = emptyMap()) }
        peers.keys.toList().forEach(::removePeer)
        negotiations.clear(); pendingIce.clear(); receivedOffers.clear(); receivedAnswers.clear()
        recoveryJob = scope.launch {
            try {
                val snapshot = service.get(callId)
                if (generation != epoch || state.value.callId != callId) return@launch
                if (snapshot.isTerminal()) {
                    onSessionSnapshot(app, snapshot)
                } else if (consented) {
                    val joined = if (localId in snapshot.activeParticipantIds) snapshot else
                        membership.join(service, callId) { generation == epoch && state.value.callId == callId } ?: return@launch
                    if (generation == epoch && state.value.callId == callId) onSessionSnapshot(app, joined, restartPeers = true)
                } else {
                    joinCall(app, conversationId, callId, localId, current.media, current.participantIds)
                }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                if (generation == epoch && state.value.callId == callId)
                    state.update { it.copy(phase = GroupCallPhase.ERROR, error = UserErrors.report("GroupCallViewModel", "Call unavailable", failure)) }
            }
        }
    }

    fun setAppForeground(visible: Boolean) {
        foreground = visible
        media?.setCameraEnabled(visible && state.value.cameraEnabled && state.value.media == CallMedia.VIDEO)
    }

    fun onTransportLost() {
        if (!consented) return
        state.update { it.copy(phase = GroupCallPhase.RECONNECTING) }
        transportDeadline?.cancel()
        transportDeadline = scope.launch { delay(15_000); leaveCall() }
    }

    fun onTransportRestored() {
        transportDeadline?.cancel()
        if (recoveryJob?.isActive == true) return
        val id = state.value.callId ?: return
        api?.let { service -> scope.launch { runCatching { service.get(id) }.onSuccess { onSessionSnapshot(context, it) }.onFailure { leaveCall() } } }
    }

    fun toggleMicrophone() {
        state.update { it.copy(microphoneMuted = !it.microphoneMuted) }
        media?.setMicEnabled(!state.value.microphoneMuted)
    }

    fun toggleCamera() {
        state.update { it.copy(cameraEnabled = !it.cameraEnabled) }
        setAppForeground(foreground)
    }

    fun leaveCall() {
        val current = state.value
        api?.let { service -> current.callId?.let { id -> scope.launch { runCatching { membership.leave(service, id) } } } }
            ?: current.callId?.let { id -> current.conversationId?.let { conv -> signalSender?.invoke(conv, id, CallSignalTypes.GROUP_LEAVE, null, null) } }
        finishLocal(GroupCallPhase.LEFT)
    }

    private fun removePeer(peerId: Long) {
        peerRecoveryJobs.remove(peerId)?.cancel()
        peerEpochs.remove(peerId)
        receivedOffers.removeAll { it.first == peerId }
        receivedAnswers.removeAll { it.first == peerId }
        peerDeadlines.remove(peerId)?.cancel()
        pendingIce.remove(peerId)
        negotiations.remove(peerId)
        peers.remove(peerId)?.close()
        remoteTracks.update { it - peerId }
        state.update { it.copy(connectedParticipantIds = it.connectedParticipantIds - peerId) }
    }

    private fun finishLocal(phase: GroupCallPhase) {
        state.value.callId?.let { dismissedCalls.add(it) }
        generation++
        recoveryJob?.cancel(); recoveryJob = null
        consented = false
        heartbeatJob?.cancel(); heartbeatJob = null
        mediaOrphanJob?.cancel(); mediaOrphanJob = null
        namesJob?.cancel(); invitationDeadline?.cancel(); transportDeadline?.cancel()
        peers.keys.toList().forEach(::removePeer)
        negotiations.clear()
        receivedOffers.clear()
        receivedAnswers.clear()
        pendingIce.clear()
        peerRecoveryJobs.values.forEach { it.cancel() }; peerRecoveryJobs.clear(); peerRecoveryAttempts.clear()
        peerRecovery.clear()
        media?.close(); media = null
        localTrack.value = null
        focus?.abandon(); focus = null
        CallSessionRuntime.release(state.value.callId)
        state.update { it.copy(phase = phase, participantIds = emptySet(), connectedParticipantIds = emptySet(), peerFailures = emptyMap()) }
    }

    override fun onCleared() {
        if (CallSessionRuntime.owns(state.value.callId)) return
        leaveCall()
        scope.cancel()
    }
}
