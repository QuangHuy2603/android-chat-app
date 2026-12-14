package vn.edu.hcmute.androidchat.feature.chat.viewmodel

import vn.edu.hcmute.androidchat.core.ui.UserErrors
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONObject
import vn.edu.hcmute.androidchat.feature.chat.data.ChatApiService
import vn.edu.hcmute.androidchat.feature.chat.data.ChatLocalCache
import vn.edu.hcmute.androidchat.feature.chat.data.ChatRealtimeTransport
import vn.edu.hcmute.androidchat.feature.chat.data.ChatServerEvent
import vn.edu.hcmute.androidchat.feature.chat.data.MessageSendRequestId
import vn.edu.hcmute.androidchat.feature.chat.model.ChatMessageFormatter
import vn.edu.hcmute.androidchat.feature.chat.model.ConversationAppearance
import vn.edu.hcmute.androidchat.feature.chat.model.ChatRoomNotice
import vn.edu.hcmute.androidchat.feature.chat.model.ChatRoomUiState
import vn.edu.hcmute.androidchat.feature.chat.model.MessageDeliveryStatus
import vn.edu.hcmute.androidchat.feature.chat.model.MessageType
import vn.edu.hcmute.androidchat.feature.chat.model.MessageUiModel
import vn.edu.hcmute.androidchat.feature.chat.model.WsConnectionState
import vn.edu.hcmute.androidchat.feature.groups.model.GroupMemberUiModel
import java.util.Locale
import java.util.UUID

/**
 * Holds active conversation state across screen rotation, handles cursor-paginated history,
 * local cache persistence, realtime events, and idempotent retry on WebSocket reconnect.
 */
class ChatRoomViewModel(
    private val transport: ChatRealtimeTransport? = null,
    private val apiService: ChatApiService? = null,
    private val localCache: ChatLocalCache? = null,
    private val tokens: vn.edu.hcmute.androidchat.feature.auth.session.AuthTokenProvider? = null,
    private val calls: vn.edu.hcmute.androidchat.feature.media.call.CallSessionApi? = null
) : ViewModel() {
    private suspend fun currentAccessToken(): String = try {
        tokens?.accessToken().orEmpty()
    } catch (cancelled: kotlinx.coroutines.CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        // The API resolves authorization again and reports failures through Result.
        ""
    }

    private val _uiState = MutableStateFlow(ChatRoomUiState())
    val uiState: StateFlow<ChatRoomUiState> = _uiState.asStateFlow()

    private var refreshingMessageIds: MutableSet<Long>? = null
    private val callSnapshots = mutableMapOf<String, vn.edu.hcmute.androidchat.feature.media.call.CallSessionSnapshot>()
    private var activeCallLoadJob: Job? = null
    private var callEventRevision = 0L
    private var roomGeneration = 0L
    private var roomVisible = false
    private var appearanceLoadJob: Job? = null
    private var appearanceUpdateJob: Job? = null
    private var noticeSequence = 0L
    private var historyJob: Job? = null
    private var olderHistoryJob: Job? = null
    private var navigationJob: Job? = null
    private var searchJob: Job? = null
    private var searchGeneration = 0L
    private val reactionsInFlight = mutableSetOf<Pair<Long, String>>()
    private var activeCurrentUserId: Long = 0L
    private var currentOpenConversationId: Long? = null
    private var typingDebounceJob: Job? = null
    private val typingExpiryJobs = mutableMapOf<Long, Job>()
    private val sentReadReceiptIds = mutableSetOf<Long>()
    private var savedDraftBeforeEdit: String? = null
    private var lastBaseUrl: String? = null
    private val groupMemberNamesByUserId = mutableMapOf<Long, String>()

    init {
        if (transport != null) {
            viewModelScope.launch {
                transport.connectionState.collect { state ->
                    val previous = _uiState.value.connectionState
                    onConnectionStateChanged(state)
                    if (state == WsConnectionState.CONNECTED && previous != WsConnectionState.CONNECTED) {
                        refreshActiveGroupCall()
                        retryPendingMessages()
                        refreshActiveHistory()
                        sendReadReceiptsForUnread(_uiState.value.messages)
                    }
                }
            }
            viewModelScope.launch {
                transport.events.collect { event ->
                    handleServerEvent(event)
                }
            }
        }
    }

    fun openConversation(
        conversationId: Long,
        title: String,
        isGroup: Boolean = false,
        currentUserId: Long = activeCurrentUserId,
        peerUserId: Long? = null,
        initialPeerOnline: Boolean = false,
        initialPeerLastSeenAt: String? = null
    ) {
        if (currentUserId > 0L) {
            activeCurrentUserId = currentUserId
        }
        val isReenteringOrSwitching = currentOpenConversationId != conversationId
        if (isReenteringOrSwitching) {
            invalidateRoomRequests()
            roomVisible = false
            sentReadReceiptIds.clear()
            groupMemberNamesByUserId.clear()
            savedDraftBeforeEdit = null
        }
        currentOpenConversationId = conversationId
        _uiState.update { state ->
            if (state.conversationId == conversationId) {
                state.copy(
                    conversationTitle = title,
                    initialHistoryLoaded = if (isReenteringOrSwitching) false else state.initialHistoryLoaded,
                    isGroup = isGroup,
                    peerUserId = peerUserId ?: state.peerUserId,
                    isPeerOnline = when {
                        isGroup -> false
                        isReenteringOrSwitching -> initialPeerOnline
                        else -> state.isPeerOnline
                    },
                    peerLastSeenAt = when {
                        isGroup -> null
                        isReenteringOrSwitching -> initialPeerLastSeenAt ?: state.peerLastSeenAt
                        else -> state.peerLastSeenAt
                    }
                )
            } else {
                ChatRoomUiState(
                    conversationId = conversationId,
                    conversationTitle = title,
                    isGroup = isGroup,
                    peerUserId = peerUserId,
                    isPeerOnline = if (isGroup) false else initialPeerOnline,
                    peerLastSeenAt = if (isGroup) null else initialPeerLastSeenAt,
                    connectionState = state.connectionState
                )
            }
        }
        refreshActiveGroupCall()
        sendReadReceiptsForUnread(_uiState.value.messages)
    }

    private fun refreshActiveGroupCall() {
        val service = calls ?: return
        val current = _uiState.value
        activeCallLoadJob?.cancel()
        if (!current.isGroup || currentOpenConversationId == null) return
        val epoch = roomGeneration
        val events = callEventRevision
        activeCallLoadJob = viewModelScope.launch {
            try {
                val snapshot = service.active(current.conversationId).firstOrNull { it.mode == "GROUP" && !it.isTerminal() && it.activeParticipantIds.isNotEmpty() }
                if (roomGeneration == epoch && callEventRevision == events && currentOpenConversationId == current.conversationId) {
                    snapshot?.let { callSnapshots[it.callId] = it }
                    _uiState.update { it.copy(activeGroupCall = snapshot) }
                }
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (failure: Exception) { UserErrors.report("ChatRoomViewModel", "Load active group call", failure) }
        }
    }

    private fun applyCallSnapshot(snapshot: vn.edu.hcmute.androidchat.feature.media.call.CallSessionSnapshot) {
        if (snapshot.mode != "GROUP") return
        val previous = callSnapshots[snapshot.callId]
        if (previous != null && (previous.revision > snapshot.revision || previous.isTerminal())) return
        callSnapshots[snapshot.callId] = snapshot
        callEventRevision++
        _uiState.update { room ->
            if (room.conversationId != snapshot.conversationId || !room.isGroup) room
            else if (snapshot.isTerminal() || snapshot.activeParticipantIds.isEmpty()) {
                if (room.activeGroupCall?.callId == snapshot.callId) room.copy(activeGroupCall = null) else room
            } else room.copy(activeGroupCall = snapshot)
        }
    }

    fun clearActiveConversation() {
        val prevConvId = currentOpenConversationId
        currentOpenConversationId = null
        roomVisible = false
        invalidateRoomRequests()
        typingDebounceJob?.cancel()
        typingExpiryJobs.values.forEach { it.cancel() }
        typingExpiryJobs.clear()
        if (prevConvId != null && prevConvId > 0L &&
            transport?.connectionState?.value == WsConnectionState.CONNECTED
        ) {
            transport.sendTyping(prevConvId, false)
        }
    }

    fun setRoomVisible(visible: Boolean) {
        roomVisible = visible && currentOpenConversationId != null
        if (roomVisible) sendReadReceiptsForUnread(_uiState.value.messages)
    }

    private fun invalidateRoomRequests() {
        activeCallLoadJob?.cancel()
        roomGeneration++
        refreshingMessageIds = null
        historyJob?.cancel()
        appearanceLoadJob?.cancel()
        appearanceUpdateJob?.cancel()
        _uiState.update { it.copy(isUpdatingAppearance = false, notice = null) }
        olderHistoryJob?.cancel()
        navigationJob?.cancel()
        searchJob?.cancel()
        searchGeneration++
        typingDebounceJob?.cancel()
        typingExpiryJobs.values.forEach { it.cancel() }
        typingExpiryJobs.clear()
        reactionsInFlight.clear()
    }

    fun updateGroupTitle(conversationId: Long, title: String) {
        _uiState.update { if (it.isGroup && it.conversationId == conversationId) it.copy(conversationTitle = title) else it }
    }

    private fun isCurrentRoom(conversationId: Long, generation: Long): Boolean =
        conversationId == currentOpenConversationId && conversationId == _uiState.value.conversationId && generation == roomGeneration

    private fun refreshActiveHistory() {
        val baseUrl = lastBaseUrl ?: return
        val id = currentOpenConversationId ?: return
        val generation = roomGeneration
        viewModelScope.launch {
            val token = currentAccessToken()
            if (isCurrentRoom(id, generation)) loadInitialHistory(baseUrl, token, activeCurrentUserId)
        }
    }

    fun loadInitialHistory(baseUrl: String, accessToken: String, currentUserId: Long, limit: Int = 30) {
        val conversationId = _uiState.value.conversationId
        if (conversationId <= 0L || currentOpenConversationId != conversationId) return
        val generation = roomGeneration
        activeCurrentUserId = currentUserId
        lastBaseUrl = baseUrl
        loadAppearance(baseUrl, accessToken)
        historyJob?.cancel()
        olderHistoryJob?.cancel()
        historyJob = viewModelScope.launch {
            val cached = runCatching { localCache?.getMessages(conversationId).orEmpty() }.getOrDefault(emptyList())
            currentCoroutineContext().ensureActive()
            if (!isCurrentRoom(conversationId, generation)) return@launch
            if (cached.isNotEmpty() && _uiState.value.messages.isEmpty()) {
                _uiState.update { it.copy(messages = cached.filter { m -> m.conversationId == conversationId }) }
            }
            val service = apiService
            if (service == null) {
                _uiState.update { it.copy(initialHistoryLoaded = true) }
                return@launch
            }
            if (_uiState.value.isGroup) loadGroupMemberNames(baseUrl, accessToken, conversationId, service)
            else if (_uiState.value.peerUserId == null) resolvePeerUserIdIfNeeded(baseUrl, accessToken, conversationId, currentUserId, service)
            loadPinnedMessages(baseUrl, accessToken)
            val oldestLoadedId = _uiState.value.messages.mapNotNull { it.serverId }.minOrNull()
            val changedDuringRefresh = mutableSetOf<Long>()
            refreshingMessageIds = changedDuringRefresh
            val receivedDuringRefresh = mutableListOf<MessageUiModel>()
            val initialServerIds = _uiState.value.messages.mapNotNull { it.serverId }.toSet()
            _uiState.update { it.copy(isLoading = true, isLoadingOlder = false, errorMessage = null) }
            try {
                var cursor: String? = null
                var hasMore: Boolean
                val fetched = mutableListOf<MessageUiModel>()
                do {
                    val page = service.listMessages(baseUrl, accessToken, conversationId, currentUserId, cursor, limit).getOrThrow()
                    currentCoroutineContext().ensureActive()
                    if (!isCurrentRoom(conversationId, generation)) return@launch
                    fetched += page.items.filter { it.conversationId == conversationId }
                    hasMore = page.hasMore
                    val next = page.nextCursor
                    if (next == cursor && hasMore) error("History cursor did not advance")
                    cursor = next
                } while (hasMore && cursor != null && oldestLoadedId != null && (fetched.mapNotNull { it.serverId }.minOrNull() ?: Long.MAX_VALUE) > oldestLoadedId)
                if (!isCurrentRoom(conversationId, generation)) return@launch
                receivedDuringRefresh += _uiState.value.messages.filter { it.serverId != null && (it.serverId !in initialServerIds || it.serverId in changedDuringRefresh) }
                _uiState.update { state ->
                    val pending = state.messages.filter { it.serverId == null }
                    state.copy(isLoading = false, messages = mergeMessages(fetched.filterNot { it.serverId in changedDuringRefresh }, receivedDuringRefresh + pending),
                        hasMoreHistory = hasMore, nextHistoryCursor = cursor, errorMessage = null)
                }
                sendReadReceiptsForUnread(_uiState.value.messages)
                if (refreshingMessageIds === changedDuringRefresh) refreshingMessageIds = null
                localCache?.saveMessages(conversationId, _uiState.value.messages)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                if (isCurrentRoom(conversationId, generation)) _uiState.update { it.copy(isLoading = false, errorMessage = UserErrors.report("ChatRoomViewModel", "Failed to load history", failure)) }
            } finally {
                if (isCurrentRoom(conversationId, generation)) {
                    _uiState.update { it.copy(initialHistoryLoaded = true) }
                }
                if (refreshingMessageIds === changedDuringRefresh) refreshingMessageIds = null
            }
        }
    }

    fun loadOlderHistory(baseUrl: String, accessToken: String, currentUserId: Long, limit: Int = 30) {
        val state = _uiState.value
        val conversationId = state.conversationId
        val cursor = state.nextHistoryCursor
        if (conversationId <= 0L || !state.hasMoreHistory || state.isLoading || state.isLoadingOlder || cursor == null) return
        val service = apiService ?: return
        val generation = roomGeneration
        activeCurrentUserId = currentUserId
        olderHistoryJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoadingOlder = true) }
            val result = service.listMessages(baseUrl, accessToken, conversationId, currentUserId, cursor, limit)
            currentCoroutineContext().ensureActive()
            if (!isCurrentRoom(conversationId, generation)) return@launch
            result.onSuccess { page ->
                _uiState.update { current -> current.copy(isLoadingOlder = false,
                    messages = mergeMessages(current.messages, page.items.filter { it.conversationId == conversationId }),
                    hasMoreHistory = page.hasMore, nextHistoryCursor = page.nextCursor) }
                sendReadReceiptsForUnread(_uiState.value.messages)
                localCache?.saveMessages(conversationId, _uiState.value.messages)
            }.onFailure { failure -> _uiState.update { it.copy(isLoadingOlder = false, errorMessage = UserErrors.report("ChatRoomViewModel", "Failed to load older messages", failure)) } }
        }
    }

    fun loadUntilMessage(baseUrl: String, accessToken: String, currentUserId: Long, messageId: Long) {
        val conversationId = _uiState.value.conversationId
        if (messageId <= 0L || conversationId <= 0L) return
        val generation = roomGeneration
        navigationJob?.cancel()
        navigationJob = viewModelScope.launch {
            if (_uiState.value.messages.isEmpty() && historyJob?.isActive != true) {
                loadInitialHistory(baseUrl, accessToken, currentUserId)
            }
            do { historyJob?.join() } while (historyJob?.isActive == true && isCurrentRoom(conversationId, generation))
            while (isCurrentRoom(conversationId, generation) && _uiState.value.messages.none { it.serverId == messageId }) {
                val state = _uiState.value
                if (!state.hasMoreHistory || state.nextHistoryCursor == null) break
                val previousCursor = state.nextHistoryCursor
                loadOlderHistory(baseUrl, accessToken, currentUserId)
                olderHistoryJob?.join()
                if (_uiState.value.nextHistoryCursor == previousCursor) break
            }
            if (isCurrentRoom(conversationId, generation)) {
                _uiState.update { state -> state.copy(navigationTargetMessageId = messageId.takeIf { id -> state.messages.any { it.serverId == id } },
                    errorMessage = if (state.messages.any { it.serverId == messageId }) state.errorMessage else "error_message_unavailable") }
            }
        }
    }

    fun onDraftChanged(newText: String) {
        _uiState.update { it.copy(draftText = newText) }
        val convId = _uiState.value.conversationId
        val activeTransport = transport
        if (convId > 0L && activeTransport != null &&
            activeTransport.connectionState.value == WsConnectionState.CONNECTED
        ) {
            typingDebounceJob?.cancel()
            typingDebounceJob = viewModelScope.launch {
                delay(300L)
                activeTransport.sendTyping(convId, newText.isNotBlank())
            }
        }
    }

    fun setReplyingTo(message: MessageUiModel?) {
        _uiState.update { it.copy(replyingToMessage = message) }
    }

    fun findReplyTargetIndex(replyToId: Long): Int =
        _uiState.value.messages.indexOfFirst { it.serverId == replyToId }

    fun startEditing(message: MessageUiModel?) {
        if (message != null) {
            if (_uiState.value.editingMessage == null) {
                savedDraftBeforeEdit = _uiState.value.draftText
            }
            _uiState.update {
                it.copy(
                    editingMessage = message,
                    replyingToMessage = null,
                    draftText = message.content
                )
            }
        } else {
            val wasEditing = _uiState.value.editingMessage != null
            val restoredDraft = if (wasEditing) savedDraftBeforeEdit ?: "" else _uiState.value.draftText
            savedDraftBeforeEdit = null
            _uiState.update {
                it.copy(
                    editingMessage = null,
                    draftText = restoredDraft
                )
            }
        }
    }

    fun setGroupMembers(members: List<GroupMemberUiModel>) {
        groupMemberNamesByUserId.clear()
        members.forEach { groupMemberNamesByUserId[it.userId] = it.displayName }
        _uiState.update { it.copy(memberNamesByUserId = groupMemberNamesByUserId.toMap()) }
    }

    fun getCopyableText(message: MessageUiModel): String? {
        if (message.isRecalled || message.content.isBlank()) return null
        return message.content
    }

    fun onConnectionStateChanged(state: WsConnectionState) {
        _uiState.update {
            it.copy(
                connectionState = state,
                errorMessage = if (state == WsConnectionState.CONNECTED) null else it.errorMessage
            )
        }
    }

    /**
     * Enqueues a pending local message with a unique clientMessageId for idempotent send.
     * When [transport] is attached and connected, dispatches `message.send` over WebSocket.
     */
    fun queueOutgoingTextMessage(
        currentUserId: Long,
        createdAtLabel: String,
        isTransportConnected: Boolean = false
    ): MessageUiModel? {
        val trimmed = _uiState.value.draftText.trim()
        if (trimmed.isEmpty()) return null
        return enqueueOutgoingMessage(
            currentUserId = currentUserId,
            content = trimmed,
            type = MessageType.TEXT,
            createdAtLabel = createdAtLabel,
            isTransportConnected = isTransportConnected,
            clearDraft = true
        )
    }

    /**
     * Enqueues and dispatches an uploaded voice message (`MessageType.VOICE`) over WebSocket.
     */
    fun queueOutgoingVoiceMessage(
        currentUserId: Long,
        mediaId: Long,
        durationMs: Long,
        createdAtLabel: String,
        isTransportConnected: Boolean = false
    ): MessageUiModel? {
        val durationLabel = ChatMessageFormatter.formatDurationShort(durationMs.coerceAtLeast(1_000L))
        val metaJson = JSONObject().put("durationMs", durationMs).toString()
        return enqueueOutgoingMessage(
            currentUserId = currentUserId,
            content = "Tin nhắn thoại ($durationLabel)",
            type = MessageType.VOICE,
            createdAtLabel = createdAtLabel,
            isTransportConnected = isTransportConnected,
            clearDraft = false,
            mediaRef = mediaId,
            metadataJson = metaJson
        )
    }

    /**
     * Enqueues and dispatches an uploaded media attachment (`IMAGE`, `VIDEO`, `AUDIO`, or `FILE`).
     */
    fun queueOutgoingMediaMessage(
        currentUserId: Long,
        mediaId: Long,
        fileName: String,
        mimeType: String,
        byteSize: Long? = null,
        createdAtLabel: String,
        isTransportConnected: Boolean = false,
        imageCount: Int = 1,
        batchId: String? = null,
        durationMs: Long? = null
    ): MessageUiModel? {
        val normalized = mimeType.trim().lowercase(Locale.US)
        val messageType = when {
            normalized.startsWith("image/") -> MessageType.IMAGE
            normalized.startsWith("video/") -> MessageType.VIDEO
            normalized.startsWith("audio/") -> MessageType.AUDIO
            else -> MessageType.FILE
        }
        val safeName = fileName.ifBlank { messageType.name }
        val meta = JSONObject()
            .put("fileName", safeName)
            .put("mimeType", mimeType)
        if (byteSize != null) {
            meta.put("byteSize", byteSize)
        }
        if (messageType == MessageType.IMAGE && imageCount > 1 && batchId != null) {
            meta.put("imageCount", imageCount).put("batchId", batchId)
        }
        durationMs?.takeIf { it > 0 }?.let { meta.put("durationMs", it) }
        return enqueueOutgoingMessage(
            currentUserId = currentUserId,
            content = safeName,
            type = messageType,
            createdAtLabel = createdAtLabel,
            isTransportConnected = isTransportConnected,
            clearDraft = false,
            mediaRef = mediaId,
            metadataJson = meta.toString()
        )
    }

    /**
     * Enqueues and dispatches a shared location message (`MessageType.LOCATION`).
     */
    fun queueOutgoingLocationMessage(
        currentUserId: Long,
        latitude: Double,
        longitude: Double,
        label: String? = null,
        createdAtLabel: String,
        isTransportConnected: Boolean = false
    ): MessageUiModel? {
        val cleanLabel = label?.trim()?.takeIf { it.isNotEmpty() }
        val content = cleanLabel ?: String.format(Locale.US, "%.5f, %.5f", latitude, longitude)
        val meta = JSONObject()
            .put("latitude", latitude)
            .put("longitude", longitude)
        if (cleanLabel != null) {
            meta.put("label", cleanLabel)
        }
        return enqueueOutgoingMessage(
            currentUserId = currentUserId,
            content = content,
            type = MessageType.LOCATION,
            createdAtLabel = createdAtLabel,
            isTransportConnected = isTransportConnected,
            clearDraft = false,
            metadataJson = meta.toString()
        )
    }

    /**
     * Enqueues and dispatches a sticker message (`MessageType.STICKER`).
     */
    fun queueOutgoingStickerMessage(
        currentUserId: Long,
        stickerId: String,
        unicode: String,
        label: String = "",
        createdAtLabel: String,
        isTransportConnected: Boolean = false
    ): MessageUiModel? {
        val content = unicode.ifBlank { label.ifBlank { stickerId } }
        val meta = JSONObject()
            .put("stickerId", stickerId)
            .put("unicode", unicode)
        if (label.isNotBlank()) {
            meta.put("label", label)
        }
        return enqueueOutgoingMessage(
            currentUserId = currentUserId,
            content = content,
            type = MessageType.STICKER,
            createdAtLabel = createdAtLabel,
            isTransportConnected = isTransportConnected,
            clearDraft = false,
            metadataJson = meta.toString()
        )
    }

    fun sendCallSignal(
        callId: String,
        signalType: String,
        targetUserId: Long? = null,
        sdpOrCandidate: String? = null
    ): Boolean {
        val activeTransport = transport ?: return false
        val conversationId = _uiState.value.conversationId
        if (conversationId <= 0L || callId.isBlank() || signalType.isBlank()) return false
        return activeTransport.sendCallSignal(
            conversationId = conversationId,
            callId = callId,
            signalType = signalType,
            targetUserId = targetUserId,
            sdpOrCandidate = sdpOrCandidate
        )
    }

    private fun enqueueOutgoingMessage(
        currentUserId: Long,
        content: String,
        type: MessageType,
        createdAtLabel: String,
        isTransportConnected: Boolean,
        clearDraft: Boolean,
        mediaRef: Long? = null,
        metadataJson: String? = null
    ): MessageUiModel? {
        val currentState = _uiState.value
        if (content.isBlank() || currentState.conversationId <= 0L) return null

        activeCurrentUserId = currentUserId
        val clientMsgId = UUID.randomUUID().toString()
        val transportConnected = isTransportConnected ||
            (transport?.connectionState?.value == WsConnectionState.CONNECTED)

        val replyId = currentState.replyingToMessage?.serverId
        typingDebounceJob?.cancel()
        val dispatched = if (transport != null && transportConnected) {
            transport.sendTyping(currentState.conversationId, false)
            transport.sendMessage(
                clientMessageId = clientMsgId,
                conversationId = currentState.conversationId,
                content = content,
                type = type,
                replyToId = replyId,
                mediaRef = mediaRef,
                metadataJson = metadataJson
            )
        } else {
            transport == null && transportConnected
        }

        val pendingMessage = MessageUiModel(
            localId = clientMsgId,
            clientMessageId = clientMsgId,
            conversationId = currentState.conversationId,
            senderId = currentUserId,
            isFromCurrentUser = true,
            type = type,
            content = content,
            createdAt = createdAtLabel,
            replyToId = replyId,
            mediaRef = mediaRef,
            metadataJson = metadataJson,
            deliveryStatus = if (dispatched) {
                MessageDeliveryStatus.SENDING
            } else {
                MessageDeliveryStatus.FAILED
            }
        )

        _uiState.update { state ->
            state.copy(
                messages = state.messages + pendingMessage,
                draftText = if (clearDraft) "" else state.draftText,
                replyingToMessage = null
            )
        }
        persistCurrentMessages()
        return pendingMessage
    }

    fun retryMessage(localId: String): Boolean {
        val activeTransport = transport ?: return false
        if (activeTransport.connectionState.value != WsConnectionState.CONNECTED) return false
        val target = _uiState.value.messages.firstOrNull { it.localId == localId } ?: return false
        val sent = activeTransport.sendMessage(
            clientMessageId = target.clientMessageId,
            conversationId = target.conversationId,
            content = target.content,
            type = target.type,
            replyToId = target.replyToId,
            mediaRef = target.mediaRef,
            metadataJson = target.metadataJson
        )
        if (sent) {
            _uiState.update { state ->
                state.copy(
                    messages = state.messages.map { msg ->
                        if (msg.localId == localId) msg.copy(deliveryStatus = MessageDeliveryStatus.SENDING, sendFailureCode = null) else msg
                    }
                )
            }
        }
        persistCurrentMessages()
        return sent
    }

    fun retryPendingMessages() {
        val activeTransport = transport ?: return
        if (activeTransport.connectionState.value != WsConnectionState.CONNECTED) return
        val currentConversationId = _uiState.value.conversationId
        if (currentConversationId <= 0L) return

        val pending = _uiState.value.messages.filter {
            it.conversationId == currentConversationId &&
                it.isFromCurrentUser &&
                it.sendFailureCode == null &&
                (it.deliveryStatus == MessageDeliveryStatus.FAILED || it.deliveryStatus == MessageDeliveryStatus.SENDING)
        }
        if (pending.isEmpty()) return

        val resentIds = mutableSetOf<String>()
        for (msg in pending) {
            val ok = activeTransport.sendMessage(
                clientMessageId = msg.clientMessageId,
                conversationId = msg.conversationId,
                content = msg.content,
                type = msg.type,
                replyToId = msg.replyToId,
                mediaRef = msg.mediaRef,
                metadataJson = msg.metadataJson
            )
            if (ok) {
                resentIds += msg.clientMessageId
            }
        }
        if (resentIds.isNotEmpty()) {
            _uiState.update { state ->
                state.copy(
                    messages = state.messages.map { msg ->
                        if (msg.clientMessageId in resentIds) {
                            msg.copy(deliveryStatus = MessageDeliveryStatus.SENDING)
                        } else {
                            msg
                        }
                    }
                )
            }
        }
    }

    fun applyServerAck(clientMessageId: String, serverMessageId: Long, serverCreatedAt: String) {
        _uiState.update { state ->
            state.copy(
                messages = state.messages.map { msg ->
                    if (msg.clientMessageId == clientMessageId) {
                        msg.copy(
                            serverId = serverMessageId,
                            createdAt = serverCreatedAt,
                            deliveryStatus = nextMonotonicStatus(msg.deliveryStatus, MessageDeliveryStatus.ACCEPTED),
                            sendFailureCode = null
                        )
                    } else {
                        msg
                    }
                }
            )
        }
        persistCurrentMessages()
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun updateScrollPosition(firstVisibleIndex: Int, firstVisibleOffset: Int) {
        _uiState.update {
            it.copy(
                firstVisibleMessageIndex = firstVisibleIndex.coerceAtLeast(0),
                firstVisibleMessageOffset = firstVisibleOffset.coerceAtLeast(0)
            )
        }
    }

    fun cancelFailedMessage(localId: String) {
        _uiState.update { state ->
            state.copy(
                messages = state.messages.filterNot {
                    it.localId == localId && it.deliveryStatus == MessageDeliveryStatus.FAILED
                }
            )
        }
        persistCurrentMessages()
    }

    fun markMessageRead(messageId: Long): Boolean {
        val activeTransport = transport ?: return false
        val conversationId = _uiState.value.conversationId
        if (!roomVisible || conversationId <= 0L || messageId <= 0L) return false
        return activeTransport.sendReceipt(
            conversationId = conversationId,
            messageId = messageId,
            status = MessageDeliveryStatus.READ
        )
    }

    fun submitEdit(baseUrl: String, accessToken: String) {
        val editing = _uiState.value.editingMessage ?: return
        val serverId = editing.serverId ?: return
        val newContent = _uiState.value.draftText.trim()
        val service = apiService ?: return
        if (newContent.isEmpty()) return

        val conversationId = _uiState.value.conversationId
        val generation = roomGeneration
        viewModelScope.launch {
            service.editMessage(baseUrl, accessToken, serverId, activeCurrentUserId, newContent)
                .onSuccess { updated ->
                    if (!isCurrentRoom(conversationId, generation)) return@onSuccess

                    savedDraftBeforeEdit = null
                    _uiState.update { state ->
                        state.copy(
                            editingMessage = null,
                            draftText = "",
                            messages = state.messages.map {
                                if (it.serverId == serverId) it.copy(content = updated.content, isEdited = true) else it
                            }
                        )
                    }
                    persistCurrentMessages()
                }
                .onFailure { err ->
                    if (!isCurrentRoom(conversationId, generation)) return@onFailure

                    _uiState.update { it.copy(errorMessage = UserErrors.report("ChatRoomViewModel", "Failed to edit message", err)) }
                }
        }
    }

    fun deleteMessage(messageId: Long) {
        val baseUrl = lastBaseUrl
        if (apiService != null && !baseUrl.isNullOrBlank()) {
            viewModelScope.launch { deleteMessage(baseUrl, currentAccessToken(), messageId) }
        } else {
            removeMessageLocally(messageId)
        }
    }

    fun deleteMessage(baseUrl: String, accessToken: String, messageId: Long) {
        if (messageId <= 0L) return
        val service = apiService ?: run {
            removeMessageLocally(messageId)
            return
        }
        val conversationId = _uiState.value.conversationId
        val generation = roomGeneration
        viewModelScope.launch {
            service.deleteMessage(baseUrl, accessToken, messageId)
                .onSuccess {
                    if (!isCurrentRoom(conversationId, generation)) return@onSuccess

                    removeMessageLocally(messageId)
                }
                .onFailure { err ->
                    if (!isCurrentRoom(conversationId, generation)) return@onFailure

                    _uiState.update { it.copy(errorMessage = UserErrors.report("ChatRoomViewModel", "Failed to delete message", err)) }
                }
        }
    }

    private fun removeMessageLocally(messageId: Long) {
        _uiState.update { state ->
            state.copy(
                messages = state.messages.filterNot { it.serverId == messageId },
                pinnedMessageIds = state.pinnedMessageIds.filterNot { it == messageId }
            )
        }
        persistCurrentMessages()
    }

    fun recallMessage(baseUrl: String, accessToken: String, messageId: Long) {
        val service = apiService ?: return
        val conversationId = _uiState.value.conversationId
        val generation = roomGeneration
        viewModelScope.launch {
            service.recallMessage(baseUrl, accessToken, messageId, activeCurrentUserId)
                .onSuccess {
                    if (!isCurrentRoom(conversationId, generation)) return@onSuccess

                    _uiState.update { state ->
                        state.copy(
                            messages = state.messages.map {
                                if (it.serverId == messageId) it.copy(content = "", isRecalled = true) else it
                            }
                        )
                    }
                    persistCurrentMessages()
                }
                .onFailure { err ->
                    if (!isCurrentRoom(conversationId, generation)) return@onFailure

                    _uiState.update { it.copy(errorMessage = UserErrors.report("ChatRoomViewModel", "Failed to recall message", err)) }
                }
        }
    }

    fun forwardMessage(
        baseUrl: String,
        accessToken: String,
        sourceMessageId: Long,
        targetConversationId: Long,
        onForwarded: (MessageUiModel) -> Unit = {}
    ) {
        val service = apiService ?: return
        val clientMsgId = UUID.randomUUID().toString()
        val conversationId = _uiState.value.conversationId
        val generation = roomGeneration
        viewModelScope.launch {
            service.forwardMessage(
                baseUrl = baseUrl,
                accessToken = accessToken,
                sourceMessageId = sourceMessageId,
                targetConversationId = targetConversationId,
                clientMessageId = clientMsgId,
                currentUserId = activeCurrentUserId
            ).onSuccess { forwarded ->
                    if (!isCurrentRoom(conversationId, generation)) return@onSuccess

                onForwarded(forwarded)
            }.onFailure { err ->
                    if (!isCurrentRoom(conversationId, generation)) return@onFailure

                _uiState.update { it.copy(errorMessage = UserErrors.report("ChatRoomViewModel", "Failed to forward message", err)) }
            }
        }
    }

    fun toggleReaction(baseUrl: String, accessToken: String, messageId: Long, emoji: String) {
        val service = apiService ?: return
        val conversationId = _uiState.value.conversationId
        val generation = roomGeneration
        val key = messageId to emoji
        if (!reactionsInFlight.add(key)) return
        val intendedAdded = emoji !in (_uiState.value.messages.firstOrNull { it.serverId == messageId }?.myReactions ?: emptySet())
        viewModelScope.launch {
            try {
                service.toggleReactionState(baseUrl, accessToken, messageId, emoji, intendedAdded)
                    .onSuccess { result ->
                        if (!isCurrentRoom(conversationId, generation)) return@onSuccess
                        _uiState.update { state -> state.copy(messages = state.messages.map { msg ->
                            if (msg.serverId != messageId) msg else msg.copy(reactionCounts = result.counts,
                                myReactions = if (result.added) msg.myReactions + emoji else msg.myReactions - emoji)
                        }) }
                        persistCurrentMessages()
                    }.onFailure { failure ->
                        if (isCurrentRoom(conversationId, generation)) _uiState.update { it.copy(errorMessage = UserErrors.report("ChatRoomViewModel", "Failed to react", failure)) }
                    }
            } finally {
                if (generation == roomGeneration) reactionsInFlight.remove(key)
            }
        }
    }

    fun searchInConversation(baseUrl: String, accessToken: String, query: String) {
        searchJob?.cancel()
        searchGeneration++
        val conversationId = _uiState.value.conversationId
        val trimmed = query.trim()
        _uiState.update { it.copy(searchQuery = query, searchResults = emptyList(), searchNextCursor = null, hasMoreSearch = false, isSearching = false) }
        if (conversationId <= 0L || trimmed.isEmpty()) return
        loadSearchPage(baseUrl, accessToken, conversationId, query, null)
    }

    fun loadMoreSearch(baseUrl: String, accessToken: String) {
        val state = _uiState.value
        if (!state.hasMoreSearch || state.isSearching || state.searchNextCursor == null) return
        loadSearchPage(baseUrl, accessToken, state.conversationId, state.searchQuery, state.searchNextCursor)
    }

    private fun loadSearchPage(baseUrl: String, accessToken: String, conversationId: Long, query: String, cursor: String?) {
        val service = apiService ?: return
        val generation = roomGeneration
        val searchRevision = searchGeneration
        searchJob = viewModelScope.launch {
            _uiState.update { it.copy(isSearching = true) }
            val result = service.searchMessages(baseUrl, accessToken, conversationId, query.trim(), activeCurrentUserId, cursor)
            currentCoroutineContext().ensureActive()
            if (!isCurrentRoom(conversationId, generation) || searchRevision != searchGeneration || _uiState.value.searchQuery != query) return@launch
            result.onSuccess { page ->
                _uiState.update { state -> state.copy(isSearching = false,
                    searchResults = ((if (cursor == null) emptyList() else state.searchResults) + page.items.filter { it.conversationId == conversationId }).distinctBy { it.serverId },
                    searchNextCursor = page.nextCursor, hasMoreSearch = page.hasMore) }
            }.onFailure { failure -> _uiState.update { it.copy(isSearching = false, errorMessage = UserErrors.report("ChatRoomViewModel", "Search failed", failure)) } }
        }
    }

    fun clearSearch() {
        searchJob?.cancel()
        searchGeneration++
        _uiState.update { it.copy(searchQuery = "", searchResults = emptyList(), searchNextCursor = null, hasMoreSearch = false, isSearching = false) }
    }

    fun loadPinnedMessages(baseUrl: String, accessToken: String) {
        val conversationId = _uiState.value.conversationId
        if (conversationId <= 0L) return
        val service = apiService ?: return
        val generation = roomGeneration
        viewModelScope.launch {
            service.listPinnedMessageIds(baseUrl, accessToken, conversationId)
                .onSuccess { ids ->
                    if (!isCurrentRoom(conversationId, generation)) return@onSuccess
                    _uiState.update { it.copy(pinnedMessageIds = ids) } }
        }
    }

    fun pinMessage(baseUrl: String, accessToken: String, messageId: Long) {
        val conversationId = _uiState.value.conversationId
        if (conversationId <= 0L || messageId <= 0L) return
        val service = apiService ?: return
        val generation = roomGeneration
        viewModelScope.launch {
            service.pinMessage(baseUrl, accessToken, conversationId, messageId)
                .onSuccess {
                    if (!isCurrentRoom(conversationId, generation)) return@onSuccess
                    _uiState.update { state ->
                        if (messageId in state.pinnedMessageIds) state
                        else state.copy(pinnedMessageIds = listOf(messageId) + state.pinnedMessageIds)
                    }
                    showNotice(ChatRoomNotice.PINNED)
                }
                .onFailure { err ->
                    if (!isCurrentRoom(conversationId, generation)) return@onFailure
                    _uiState.update { it.copy(errorMessage = UserErrors.report("ChatRoomViewModel", "Failed to pin message", err)) }
                }
        }
    }

    fun unpinMessage(baseUrl: String, accessToken: String, messageId: Long) {
        val conversationId = _uiState.value.conversationId
        if (conversationId <= 0L || messageId <= 0L) return
        val service = apiService ?: return
        val generation = roomGeneration
        viewModelScope.launch {
            service.unpinMessage(baseUrl, accessToken, conversationId, messageId)
                .onSuccess {
                    if (!isCurrentRoom(conversationId, generation)) return@onSuccess
                    _uiState.update { state ->
                        state.copy(pinnedMessageIds = state.pinnedMessageIds.filterNot { it == messageId })
                    }
                    showNotice(ChatRoomNotice.UNPINNED)
                }
                .onFailure { err ->
                    if (isCurrentRoom(conversationId, generation)) _uiState.update { it.copy(errorMessage = UserErrors.report("ChatRoomViewModel", "Failed to unpin message", err)) }
                }
        }
    }

    fun consumeNotice(sequence: Long) {
        _uiState.update { if (it.noticeSequence == sequence) it.copy(notice = null) else it }
    }

    private fun showNotice(notice: ChatRoomNotice) {
        val sequence = ++noticeSequence
        _uiState.update { it.copy(notice = notice, noticeSequence = sequence) }
    }

    private fun applyAppearance(value: ConversationAppearance) {
        _uiState.update { state ->
            if (state.conversationId != value.conversationId || value.revision < state.appearanceRevision) state
            else state.copy(wallpaper = value.wallpaper, appearanceRevision = value.revision)
        }
    }

    private fun loadAppearance(baseUrl: String, accessToken: String) {
        val id = currentOpenConversationId ?: return
        val generation = roomGeneration
        appearanceLoadJob?.cancel()
        appearanceLoadJob = viewModelScope.launch {
            val value = apiService?.getAppearance(baseUrl, accessToken, id)?.getOrNull() ?: return@launch
            currentCoroutineContext().ensureActive()
            if (isCurrentRoom(id, generation)) applyAppearance(value)
        }
    }

    fun updateWallpaper(baseUrl: String, token: suspend () -> String?, wallpaper: String) {
        val id = currentOpenConversationId ?: return
        val generation = roomGeneration
        val service = apiService ?: return
        if (_uiState.value.isUpdatingAppearance) return
        _uiState.update { it.copy(isUpdatingAppearance = true) }
        appearanceUpdateJob = viewModelScope.launch {
            try {
                val access = token() ?: error("No active session")
                val value = service.updateAppearance(baseUrl, access, id, wallpaper).getOrThrow()
                currentCoroutineContext().ensureActive()
                if (isCurrentRoom(id, generation)) applyAppearance(value)
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: Exception) {
                if (isCurrentRoom(id, generation)) showNotice(ChatRoomNotice.WALLPAPER_FAILED)
            } finally {
                if (isCurrentRoom(id, generation)) _uiState.update { it.copy(isUpdatingAppearance = false) }
            }
        }
    }

    private val clearedThrough = mutableMapOf<Long,Long>()
    fun onHistoryCleared(conversationId: Long, beforeId: Long) {
        if ((clearedThrough[conversationId] ?: -1) >= beforeId) return
        clearedThrough[conversationId] = maxOf(clearedThrough[conversationId] ?: 0, beforeId)
        if (_uiState.value.conversationId == conversationId) {
            invalidateRoomRequests()
            _uiState.update { it.copy(messages=it.messages.filter { m->(m.serverId ?: 0)>beforeId },
                pinnedMessageIds=emptyList(), searchResults=emptyList(), replyingToMessage=null, editingMessage=null,
                isLoading=false, isLoadingOlder=false, hasMoreHistory=false, nextHistoryCursor=null) }
        }
        viewModelScope.launch { localCache?.clearConversation(conversationId,beforeId) }
    }

    private fun handleServerEvent(event: ChatServerEvent) {
        if (event is ChatServerEvent.ProfileUpdated) {
            if (event.userId in groupMemberNamesByUserId) groupMemberNamesByUserId[event.userId] = event.displayName
            _uiState.update { room ->
                room.copy(
                    conversationTitle = if (!room.isGroup && room.peerUserId == event.userId) event.displayName else room.conversationTitle,
                    avatarUrl = if (!room.isGroup && room.peerUserId == event.userId) event.avatarUrl else room.avatarUrl,
                    memberNamesByUserId = if (event.userId in room.memberNamesByUserId) room.memberNamesByUserId + (event.userId to event.displayName) else room.memberNamesByUserId
                )
            }
            return
        }
        if (event is ChatServerEvent.CallSessionChanged) {
            runCatching { vn.edu.hcmute.androidchat.feature.media.call.CallSessionSnapshot.parse(event.snapshotJson) }.getOrNull()?.let(::applyCallSnapshot)
            return
        }
        if (event is ChatServerEvent.HistoryCleared) {
            onHistoryCleared(event.conversationId,event.clearedBeforeMessageId); return
        }
        if (event is ChatServerEvent.MessageCreated && event.id <= (clearedThrough[event.conversationId] ?: -1)) return
        if (event is ChatServerEvent.AppearanceChanged) {
            if (currentOpenConversationId == event.appearance.conversationId) applyAppearance(event.appearance)
            return
        }
        val currentConversationId = _uiState.value.conversationId
        val changedId = when (event) {
            is ChatServerEvent.MessageCreated -> event.id.takeIf { event.conversationId == currentConversationId }
            is ChatServerEvent.MessageUpdated -> event.messageId.takeIf { event.conversationId == currentConversationId }
            is ChatServerEvent.MessageRecalled -> event.messageId.takeIf { event.conversationId == currentConversationId }
            is ChatServerEvent.MessageDeleted -> event.messageId.takeIf { event.conversationId == currentConversationId }
            is ChatServerEvent.ReactionUpdated -> event.messageId.takeIf { event.conversationId == currentConversationId }
            else -> null
        }
        if (changedId != null) refreshingMessageIds?.add(changedId)
        when (event) {
            is ChatServerEvent.MessageAck -> {
                if (event.conversationId == currentConversationId) {
                    applyServerAck(
                        clientMessageId = event.clientMessageId,
                        serverMessageId = event.messageId,
                        serverCreatedAt = event.serverCreatedAt
                    )
                }
            }

            is ChatServerEvent.MessageCreated -> {
                if (event.conversationId != currentConversationId) return
                val isFromCurrentUser = activeCurrentUserId > 0L && event.senderId == activeCurrentUserId
                _uiState.update { state ->
                    val existingIndex = state.messages.indexOfFirst { msg ->
                        msg.clientMessageId == event.clientMessageId ||
                            (msg.serverId != null && msg.serverId == event.id)
                    }
                    if (existingIndex >= 0) {
                        val updated = state.messages.toMutableList()
                        val existing = updated[existingIndex]
                        updated[existingIndex] = existing.copy(
                            serverId = event.id,
                            createdAt = event.createdAt,
                            deliveryStatus = if (existing.deliveryStatus == MessageDeliveryStatus.SENDING ||
                                existing.deliveryStatus == MessageDeliveryStatus.FAILED
                            ) {
                                MessageDeliveryStatus.ACCEPTED
                            } else {
                                existing.deliveryStatus
                            }
                        )
                        state.copy(messages = updated)
                    } else {
                        val incoming = MessageUiModel(
                            localId = event.clientMessageId,
                            serverId = event.id,
                            clientMessageId = event.clientMessageId,
                            conversationId = event.conversationId,
                            senderId = event.senderId,
                            isFromCurrentUser = isFromCurrentUser,
                            type = event.type,
                            content = event.content,
                            createdAt = event.createdAt,
                            deliveryStatus = MessageDeliveryStatus.DELIVERED,
                            replyToId = event.replyToId,
                            forwardedFromId = event.forwardedFromId,
                            mediaRef = event.mediaRef,
                            metadataJson = event.metadataJson
                        )
                        state.copy(messages = state.messages + incoming)
                    }
                }
                persistCurrentMessages()
                if (!isFromCurrentUser) {
                    sendReadReceiptsForUnread(_uiState.value.messages)
                }
            }

            is ChatServerEvent.Receipt -> {
                if (event.conversationId != currentConversationId) return
                if (activeCurrentUserId > 0L && event.userId == activeCurrentUserId) return
                _uiState.update { state ->
                    state.copy(
                        messages = state.messages.map { msg ->
                            if (msg.serverId == event.messageId) {
                                msg.copy(deliveryStatus = nextMonotonicStatus(msg.deliveryStatus, event.status),
                                    readBy = if (event.status == MessageDeliveryStatus.READ && event.userId != msg.senderId)
                                        (msg.readBy.filterNot { it.userId == event.userId } + vn.edu.hcmute.androidchat.feature.chat.model.MessageReadReceipt(event.userId, event.at, state.memberNamesByUserId[event.userId])).sortedBy { it.readAt }
                                        else msg.readBy)
                            } else {
                                msg
                            }
                        }
                    )
                }
                persistCurrentMessages()
            }

            is ChatServerEvent.Presence -> {
                val state = _uiState.value
                if (currentOpenConversationId != null &&
                    !state.isGroup &&
                    event.userId != activeCurrentUserId &&
                    (state.peerUserId == null || event.userId == state.peerUserId)
                ) {
                    _uiState.update {
                        it.copy(
                            isPeerOnline = event.status.equals("ONLINE", ignoreCase = true),
                            peerLastSeenAt = event.lastSeenAt.takeIf { ts -> ts.isNotBlank() } ?: it.peerLastSeenAt
                        )
                    }
                }
            }

            is ChatServerEvent.Typing -> {
                if (event.conversationId != currentConversationId || event.userId == activeCurrentUserId) return
                val label = groupMemberNamesByUserId[event.userId] ?: if (!_uiState.value.isGroup) _uiState.value.conversationTitle else "User #${event.userId}"
                typingExpiryJobs.remove(event.userId)?.cancel()
                if (event.isTyping) {
                    _uiState.update { state ->
                        if (label in state.typingUserNames) state
                        else state.copy(typingUserNames = state.typingUserNames + label)
                    }
                    typingExpiryJobs[event.userId] = viewModelScope.launch {
                        delay(event.expiresInMs.coerceAtLeast(1_000L))
                        _uiState.update { state ->
                            state.copy(typingUserNames = state.typingUserNames - label)
                        }
                    }
                } else {
                    _uiState.update { state ->
                        state.copy(typingUserNames = state.typingUserNames - label)
                    }
                }
            }

            is ChatServerEvent.MessageUpdated -> {
                if (event.conversationId != currentConversationId) return
                _uiState.update { state ->
                    state.copy(
                        messages = state.messages.map {
                            if (it.serverId == event.messageId) it.copy(content = event.content, isEdited = true) else it
                        }
                    )
                }
                persistCurrentMessages()
            }

            is ChatServerEvent.MessageRecalled -> {
                if (event.conversationId != currentConversationId) return
                _uiState.update { state ->
                    state.copy(
                        messages = state.messages.map {
                            if (it.serverId == event.messageId) it.copy(content = "", isRecalled = true) else it
                        }
                    )
                }
                persistCurrentMessages()
            }

            is ChatServerEvent.ReactionUpdated -> {
                if (event.conversationId != currentConversationId) return
                _uiState.update { state ->
                    state.copy(
                        messages = state.messages.map { msg ->
                            if (msg.serverId == event.messageId) {
                                val nextMine = if (activeCurrentUserId > 0L && event.userId == activeCurrentUserId) {
                                    if (event.added) msg.myReactions + event.emoji else msg.myReactions - event.emoji
                                } else {
                                    msg.myReactions
                                }
                                msg.copy(reactionCounts = event.counts, myReactions = nextMine)
                            } else {
                                msg
                            }
                        }
                    )
                }
                persistCurrentMessages()
            }

            is ChatServerEvent.MessagePinned -> {
                if (event.conversationId != currentConversationId) return
                _uiState.update { state ->
                    val updatedIds = if (event.pinnedMessageIds.isNotEmpty() || !event.pinned) {
                        event.pinnedMessageIds
                    } else if (event.messageId > 0L && event.messageId !in state.pinnedMessageIds) {
                        listOf(event.messageId) + state.pinnedMessageIds
                    } else {
                        state.pinnedMessageIds
                    }
                    state.copy(pinnedMessageIds = updatedIds)
                }
            }

            is ChatServerEvent.MessageDeleted -> {
                if (event.conversationId != currentConversationId) return
                removeMessageLocally(event.messageId)
            }

            is ChatServerEvent.GroupMembersChanged -> {
                if (event.conversationId != currentConversationId) return
                val baseUrl = lastBaseUrl
                event.conversationName?.let { title -> _uiState.update { it.copy(conversationTitle = title) } }
                val service = apiService
                if (!baseUrl.isNullOrBlank() && service != null) {
                    viewModelScope.launch { loadGroupMemberNames(baseUrl, currentAccessToken(), event.conversationId, service) }
                }
            }

            is ChatServerEvent.Error -> {
                val rejected = MessageSendRequestId.decode(event.requestId)
                if (rejected != null) {
                    val (conversationId, clientMessageId) = rejected
                    if (conversationId == currentConversationId) {
                        var changed = false
                        _uiState.update { room -> room.copy(messages = room.messages.map { msg ->
                            if (msg.clientMessageId == clientMessageId && msg.isFromCurrentUser && msg.serverId == null &&
                                msg.deliveryStatus in setOf(MessageDeliveryStatus.SENDING, MessageDeliveryStatus.FAILED)) {
                                changed = true
                                msg.copy(deliveryStatus = MessageDeliveryStatus.FAILED, sendFailureCode = event.code)
                            } else msg
                        }) }
                        if (changed) {
                            if (roomVisible) _uiState.update { it.copy(errorMessage = "error_message_send_denied") }
                            persistCurrentMessages()
                        }
                    } else {
                        viewModelScope.launch { localCache?.markSendFailed(conversationId, clientMessageId, event.code) }
                    }
                    return
                }
                if (event.requestId.isNullOrBlank() && event.code != "WS_CONNECTION_FAILED") {
                    _uiState.update { it.copy(errorMessage = UserErrors.event("ChatRoomViewModel", event.code)) }
                }
            }

            else -> Unit
        }
    }

    private fun mergeMessages(
        existing: List<MessageUiModel>,
        incoming: List<MessageUiModel>
    ): List<MessageUiModel> {
        val byKey = LinkedHashMap<String, MessageUiModel>()
        for (msg in existing) {
            byKey[msg.clientMessageId] = msg
        }
        for (msg in incoming) {
            val duplicateByServerId = msg.serverId != null &&
                byKey.values.any { it.serverId == msg.serverId }
            if (!duplicateByServerId && !byKey.containsKey(msg.clientMessageId)) {
                byKey[msg.clientMessageId] = msg
            }
        }
        val (confirmed, pending) = byKey.values.partition { it.serverId != null }
        return confirmed.sortedBy { it.serverId } + pending
    }

    private fun nextMonotonicStatus(
        current: MessageDeliveryStatus,
        incoming: MessageDeliveryStatus
    ): MessageDeliveryStatus {
        val currentRank = statusRank(current)
        val incomingRank = statusRank(incoming)
        return if (incomingRank >= currentRank) incoming else current
    }

    private fun statusRank(status: MessageDeliveryStatus): Int = when (status) {
        MessageDeliveryStatus.FAILED -> 0
        MessageDeliveryStatus.SENDING -> 1
        MessageDeliveryStatus.ACCEPTED -> 2
        MessageDeliveryStatus.DELIVERED -> 3
        MessageDeliveryStatus.READ -> 4
    }

    private fun sendReadReceiptsForUnread(messages: List<MessageUiModel>) {
        val activeTransport = transport ?: return
        if (!roomVisible || activeTransport.connectionState.value != WsConnectionState.CONNECTED) return
        val conversationId = currentOpenConversationId ?: return
        if (conversationId <= 0L || conversationId != _uiState.value.conversationId) return

        for (msg in messages) {
            val serverId = msg.serverId ?: continue
            if (!msg.isFromCurrentUser &&
                msg.conversationId == conversationId &&
                serverId > 0L &&
                msg.deliveryStatus != MessageDeliveryStatus.READ &&
                serverId !in sentReadReceiptIds
            ) {
                if (markMessageRead(serverId)) {
                    sentReadReceiptIds += serverId
                }
            }
        }
    }

    private fun loadGroupMemberNames(
        baseUrl: String,
        accessToken: String,
        conversationId: Long,
        service: ChatApiService
    ) {
        val generation = roomGeneration
        viewModelScope.launch {
            service.listGroupMembers(baseUrl, accessToken, conversationId)
                .onSuccess { members ->
                    if (!isCurrentRoom(conversationId, generation)) return@onSuccess
                    if (_uiState.value.conversationId == conversationId) {
                        setGroupMembers(members)
                    }
                }
        }
    }

    private fun resolvePeerUserIdIfNeeded(
        baseUrl: String,
        accessToken: String,
        conversationId: Long,
        currentUserId: Long,
        service: ChatApiService
    ) {
        val generation = roomGeneration
        viewModelScope.launch {
            service.listGroupMembers(baseUrl, accessToken, conversationId)
                .onSuccess { members ->
                    if (!isCurrentRoom(conversationId, generation)) return@onSuccess
                    val resolvedPeerId = members.firstOrNull { it.userId != currentUserId }?.userId
                    if (resolvedPeerId != null) {
                        _uiState.update { state ->
                            if (state.conversationId == conversationId && !state.isGroup && state.peerUserId == null) {
                                state.copy(peerUserId = resolvedPeerId)
                            } else {
                                state
                            }
                        }
                    }
                }
        }
    }

    private fun persistCurrentMessages() {
        val cache = localCache ?: return
        val convId = _uiState.value.conversationId
        if (convId <= 0L) return
        val snapshot = _uiState.value.messages
        viewModelScope.launch {
            runCatching { cache.saveMessages(convId, snapshot) }
        }
    }
}
