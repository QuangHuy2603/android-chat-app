package vn.edu.hcmute.androidchat.backend.chat

import io.ktor.server.auth.authenticate
import io.ktor.server.auth.jwt.JWTPrincipal
import io.ktor.server.auth.principal
import io.ktor.server.routing.Route
import io.ktor.server.websocket.DefaultWebSocketServerSession
import io.ktor.server.websocket.webSocket
import io.ktor.websocket.CloseReason
import io.ktor.websocket.Frame
import io.ktor.websocket.close
import io.ktor.websocket.readText
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.JsonElement
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.encodeToJsonElement
import org.slf4j.LoggerFactory
import vn.edu.hcmute.androidchat.backend.common.AUTH_JWT_NAME
import vn.edu.hcmute.androidchat.backend.common.AppJson
import vn.edu.hcmute.androidchat.backend.common.WsEnvelope
import vn.edu.hcmute.androidchat.backend.common.WsErrorPayload
import vn.edu.hcmute.androidchat.backend.common.authenticatedUserId
import java.time.Instant
import java.util.concurrent.ConcurrentHashMap

private val wsLogger = LoggerFactory.getLogger("ChatWebSocket")

/**
 * Tracks active WebSocket sessions per authenticated user ID for realtime delivery.
 */
class ChatSessionRegistry(
    private val onOfflineBroadcast: suspend (offlineUserIds: Set<Long>, type: String, payload: JsonElement) -> Unit = { _, _, _ -> },
    private val onBroadcast: suspend (userIds: Set<Long>, type: String, payload: JsonElement) -> Unit = { _, _, _ -> },
    private val decoratePayload: suspend (type: String, payload: JsonElement) -> JsonElement = { _, payload -> payload }
) {
    private val sessionsByUser = ConcurrentHashMap<Long, MutableSet<DefaultWebSocketServerSession>>()
    suspend fun disconnectUser(userId: Long) {
        for (session in sessionsByUser[userId].orEmpty().toList()) {
            runCatching { session.close(CloseReason(CloseReason.Codes.VIOLATED_POLICY, "Session revoked")) }
        }
    }

    fun register(userId: Long, session: DefaultWebSocketServerSession): Boolean {
        val set = sessionsByUser.computeIfAbsent(userId) { ConcurrentHashMap.newKeySet() }
        val wasEmpty = set.isEmpty()
        set.add(session)
        return wasEmpty
    }

    fun unregister(userId: Long, session: DefaultWebSocketServerSession): Boolean {
        val set = sessionsByUser[userId] ?: return false
        set.remove(session)
        if (set.isEmpty()) {
            sessionsByUser.remove(userId, set)
            return true
        }
        return false
    }

    fun isUserOnline(userId: Long): Boolean =
        sessionsByUser[userId]?.isNotEmpty() == true

    fun onlinePeerIds(peerIds: Collection<Long>): Set<Long> =
        peerIds.filterTo(mutableSetOf()) { isUserOnline(it) }

    suspend inline fun <reified T> broadcastToUsers(
        userIds: Set<Long>,
        type: String,
        requestId: String?,
        payload: T
    ) {
        sendEventToUsers(
            userIds = userIds,
            type = type,
            requestId = requestId,
            payloadJson = AppJson.encodeToJsonElement(payload)
        )
    }

    suspend fun sendEventToUsers(
        userIds: Set<Long>,
        type: String,
        requestId: String?,
        payloadJson: JsonElement
    ) {
        val eventPayload = try {
            decoratePayload(type, payloadJson)
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            wsLogger.warn("Could not resolve notification sender for {}", type)
            payloadJson
        }
        val frameText = AppJson.encodeToString(
            WsEnvelope(
                type = type,
                requestId = requestId,
                timestamp = Instant.now().toString(),
                payload = eventPayload
            )
        )
        sendFrameToUsers(userIds, frameText)
        runCatching { onBroadcast(userIds, type, eventPayload) }
        val offlineUserIds = userIds.filterTo(mutableSetOf()) { !isUserOnline(it) }
        if (offlineUserIds.isNotEmpty()) {
            runCatching { onOfflineBroadcast(offlineUserIds, type, eventPayload) }
        }
    }

    suspend fun sendFrameToUsers(userIds: Set<Long>, frameText: String) {
        for (targetUserId in userIds) {
            val sessions = sessionsByUser[targetUserId].orEmpty()
            for (session in sessions) {
                runCatching { session.send(Frame.Text(frameText)) }
            }
        }
    }
}

/**
 * Registers authenticated `/ws/chat` WebSocket routes supporting
 * `message.send`, `message.ack`, `message.created`, `typing`, `presence`, and `receipt`.
 */
fun Route.registerChatWebSocketRoutes(
    repository: ChatRepository,
    sessions: ChatSessionRegistry = ChatSessionRegistry(),
    isBlockedBetween: suspend (Long, Long) -> Boolean = { _, _ -> false },
    canMessage: suspend (Long, Long) -> Boolean = { _, _ -> true },
    canCall: suspend (Long, Long) -> Boolean = { _, _ -> true },
    sharesReadReceipts: suspend (Long) -> Boolean = { true },
    authorizeSignal: (suspend (Long,CallSignalPayload,String?)->Boolean)? = null,
    onDisconnected: (Long) -> Unit = {},
    presencePeers: suspend (Long) -> Set<Long> = { emptySet() }
) {
    authenticate(AUTH_JWT_NAME) {
        webSocket("/ws/chat") {
            val userId = call.principal<JWTPrincipal>()?.authenticatedUserId()
            if (userId == null) {
                close(CloseReason(CloseReason.Codes.VIOLATED_POLICY, "Invalid JWT subject"))
                return@webSocket
            }

            val isFirstSession = sessions.register(userId, this)
            wsLogger.info("WebSocket connected for userId={}", userId)

            try {
                val connectedAt = Instant.now().toString()
                repository.updateLastSeen(userId, connectedAt)
                val onlinePresence = PresencePayload(
                    userId = userId,
                    status = "ONLINE",
                    lastSeenAt = connectedAt
                )
                sendEvent(type = "presence", requestId = null, payload = onlinePresence)
                val peers = (repository.peerUserIdsFor(userId) + presencePeers(userId)).filterTo(mutableSetOf()) { !isBlockedBetween(userId, it) }
                if (isFirstSession && peers.isNotEmpty()) {
                    sessions.broadcastToUsers(
                        userIds = peers,
                        type = "presence",
                        requestId = null,
                        payload = onlinePresence
                    )
                }
                if (peers.isNotEmpty()) {
                    val lastSeenByPeer = repository.getLastSeenMap(peers)
                    for (peerId in peers) {
                        val storedLastSeen = lastSeenByPeer[peerId]
                        if (sessions.isUserOnline(peerId)) {
                            sendEvent(
                                type = "presence",
                                requestId = null,
                                payload = PresencePayload(
                                    userId = peerId,
                                    status = "ONLINE",
                                    lastSeenAt = storedLastSeen ?: connectedAt
                                )
                            )
                        } else if (storedLastSeen != null) {
                            sendEvent(
                                type = "presence",
                                requestId = null,
                                payload = PresencePayload(
                                    userId = peerId,
                                    status = "OFFLINE",
                                    lastSeenAt = storedLastSeen
                                )
                            )
                        }
                    }
                }

                for (frame in incoming) {
                    if (frame !is Frame.Text) continue
                    handleIncomingTextFrame(
                        rawText = frame.readText(),
                        userId = userId,
                        repository = repository,
                        sessions = sessions,
                        isBlockedBetween = isBlockedBetween, canMessage=canMessage, canCall=canCall, sharesReadReceipts=sharesReadReceipts, authorizeSignal=authorizeSignal, presencePeers=presencePeers
                    )
                }
            } finally {
                val isLastSession = sessions.unregister(userId, this)
                if (isLastSession) {
                    onDisconnected(userId)
                    val disconnectedAt = Instant.now().toString()
                    runCatching { repository.updateLastSeen(userId, disconnectedAt) }
                    val peers = runCatching { (repository.peerUserIdsFor(userId) + presencePeers(userId)).filterTo(mutableSetOf()) { !isBlockedBetween(userId, it) } }.getOrDefault(emptySet())
                    if (peers.isNotEmpty()) {
                        sessions.broadcastToUsers(
                            userIds = peers,
                            type = "presence",
                            requestId = null,
                            payload = PresencePayload(
                                userId = userId,
                                status = "OFFLINE",
                                lastSeenAt = disconnectedAt
                            )
                        )
                    }
                }
                wsLogger.info("WebSocket disconnected for userId={}", userId)
            }
        }
    }
}

private suspend fun DefaultWebSocketServerSession.handleIncomingTextFrame(
    rawText: String,
    userId: Long,
    repository: ChatRepository,
    sessions: ChatSessionRegistry,
    isBlockedBetween: suspend (Long, Long) -> Boolean,
    canMessage:suspend(Long,Long)->Boolean, canCall:suspend(Long,Long)->Boolean, sharesReadReceipts:suspend(Long)->Boolean,
    authorizeSignal:(suspend(Long,CallSignalPayload,String?)->Boolean)?,
    presencePeers: suspend (Long) -> Set<Long>
) {
    val envelope = try {
        AppJson.decodeFromString<WsEnvelope>(rawText)
    } catch (_: Exception) {
        sendError(requestId = null, code = "VALIDATION_ERROR", message = "Malformed WebSocket JSON envelope")
        return
    }

    val nowIso = Instant.now().toString()
    when (envelope.type) {
        "presence.sync" -> {
            val peers = (repository.peerUserIdsFor(userId) + presencePeers(userId)).filterTo(mutableSetOf()) { !isBlockedBetween(userId, it) }
            val lastSeen = repository.getLastSeenMap(peers)
            for (peerId in peers) {
                sendEvent("presence", envelope.requestId, PresencePayload(peerId, if (sessions.isUserOnline(peerId)) "ONLINE" else "OFFLINE", lastSeen[peerId].orEmpty()))
            }
        }
        "message.send" -> handleMessageSend(envelope, userId, nowIso, repository, sessions) { a,b -> isBlockedBetween(a,b) || !canMessage(a,b) }
        "typing" -> handleTyping(envelope, userId, repository, sessions)
        "receipt" -> handleReceipt(envelope, userId, nowIso, repository, sessions, sharesReadReceipts)
        "call.signal" -> handleCallSignal(envelope, userId, repository, sessions, {a,b -> !canCall(a,b)}, authorizeSignal)
        else -> sendError(
            requestId = envelope.requestId,
            code = "UNSUPPORTED_EVENT",
            message = "Unsupported WebSocket event type: ${envelope.type}"
        )
    }
}

private suspend fun DefaultWebSocketServerSession.handleMessageSend(
    envelope: WsEnvelope,
    userId: Long,
    nowIso: String,
    repository: ChatRepository,
    sessions: ChatSessionRegistry,
    isBlockedBetween: suspend (Long, Long) -> Boolean
) {
    val payload = runCatching {
        AppJson.decodeFromJsonElement<MessageSendPayload>(envelope.payload)
    }.getOrNull() ?: return sendError(envelope.requestId, "VALIDATION_ERROR", "Invalid message.send payload")
    if (payload.type.uppercase() == "SYSTEM" || "event" in payload.metadata) {
        return sendError(envelope.requestId, "VALIDATION_ERROR", "System events are server generated")
    }
    if (runCatching { java.util.UUID.fromString(payload.clientMessageId).version() }.getOrNull() == 3) {
        return sendError(envelope.requestId, "VALIDATION_ERROR", "UUID v3 identifiers are reserved for server events")
    }

    if (payload.clientMessageId.isBlank() || payload.conversationId <= 0L) {
        sendError(envelope.requestId, "VALIDATION_ERROR", "clientMessageId and positive conversationId are required")
        return
    }

    val directPeerId = repository.directPeerUserId(payload.conversationId, userId)
    if (directPeerId != null && isBlockedBetween(userId, directPeerId)) {
        sendError(envelope.requestId, "BLOCKED", "Interaction is blocked between these users")
        return
    }

    val result = repository.saveMessage(userId, payload, nowIso)
    if (!result.isMember) {
        sendError(envelope.requestId, "FORBIDDEN", "User is not an active member of this conversation")
        return
    }
    if (result.errorCode != null) {
        sendError(envelope.requestId, result.errorCode, result.errorMessage ?: "Invalid message payload")
        return
    }

    sendEvent(type = "message.ack", requestId = envelope.requestId, payload = result.ack)

    val created = result.created ?: return
    val recipients = repository.activeMemberIds(payload.conversationId).ifEmpty { setOf(userId) }
    sessions.broadcastToUsers(
        userIds = recipients,
        type = "message.created",
        requestId = null,
        payload = created
    )
}

private suspend fun DefaultWebSocketServerSession.handleTyping(
    envelope: WsEnvelope,
    userId: Long,
    repository: ChatRepository,
    sessions: ChatSessionRegistry
) {
    val payload = runCatching {
        AppJson.decodeFromJsonElement<TypingPayload>(envelope.payload)
    }.getOrNull() ?: return sendError(envelope.requestId, "VALIDATION_ERROR", "Invalid typing payload")

    if (payload.conversationId <= 0L) {
        sendError(envelope.requestId, "VALIDATION_ERROR", "Positive conversationId is required")
        return
    }

    val members = repository.activeMemberIds(payload.conversationId)
    if (members.isNotEmpty() && userId !in members) {
        sendError(envelope.requestId, "FORBIDDEN", "User is not an active member of this conversation")
        return
    }

    val recipients = members.ifEmpty { setOf(userId) }
    sessions.broadcastToUsers(
        userIds = recipients,
        type = "typing",
        requestId = envelope.requestId,
        payload = payload.copy(userId = userId)
    )
}

private suspend fun DefaultWebSocketServerSession.handleReceipt(
    envelope: WsEnvelope,
    userId: Long,
    nowIso: String,
    repository: ChatRepository,
    sessions: ChatSessionRegistry,
    sharesReadReceipts:suspend(Long)->Boolean
) {
    val payload = runCatching {
        AppJson.decodeFromJsonElement<ReceiptPayload>(envelope.payload)
    }.getOrNull() ?: return sendError(envelope.requestId, "VALIDATION_ERROR", "Invalid receipt payload")

    if (payload.conversationId <= 0L || payload.messageId <= 0L || payload.status !in setOf("DELIVERED", "READ")) {
        sendError(envelope.requestId, "VALIDATION_ERROR", "Invalid receipt fields or status")
        return
    }

    val members = repository.activeMemberIds(payload.conversationId)
    if (members.isNotEmpty() && userId !in members) {
        sendError(envelope.requestId, "FORBIDDEN", "User is not an active member of this conversation")
        return
    }

    val saved = when (val res = repository.saveReceipt(userId, payload.conversationId, payload.messageId, payload.status, nowIso)) {
        is GroupOpResult.Ok -> res.value
        is GroupOpResult.Err -> {
            sendError(envelope.requestId, res.code, res.message)
            return
        }
    }

    val recipients = if(saved.status=="READ" && !sharesReadReceipts(userId)) setOf(userId) else members.ifEmpty { setOf(userId) }
    sessions.broadcastToUsers(
        userIds = recipients,
        type = "receipt",
        requestId = envelope.requestId,
        payload = saved
    )
}

private suspend fun DefaultWebSocketServerSession.handleCallSignal(
    envelope: WsEnvelope,
    userId: Long,
    repository: ChatRepository,
    sessions: ChatSessionRegistry,
    isBlockedBetween: suspend (Long, Long) -> Boolean,
    authorizeSignal:(suspend(Long,CallSignalPayload,String?)->Boolean)?
) {
    val payload = runCatching {
        AppJson.decodeFromJsonElement<CallSignalPayload>(envelope.payload)
    }.getOrNull() ?: return sendError(envelope.requestId, "VALIDATION_ERROR", "Invalid call.signal payload")

    if (payload.conversationId <= 0L || payload.callId.isBlank() || payload.signalType.isBlank()) {
        sendError(envelope.requestId, "VALIDATION_ERROR", "conversationId, callId, and signalType are required")
        return
    }

    val members = repository.activeMemberIds(payload.conversationId)
    if (userId !in members) {
        sendError(envelope.requestId, "FORBIDDEN", "User is not an active member of this conversation")
        return
    }

    val targets = when {
        payload.targetUserId != null -> {
            if (payload.targetUserId !in members || payload.targetUserId == userId) {
                sendError(envelope.requestId, "FORBIDDEN", "Target user is not in this conversation")
                return
            }
            setOf(payload.targetUserId)
        }
        else -> (members - userId)
    }

    val directPeer = repository.directPeerUserId(payload.conversationId, userId)
    if (authorizeSignal?.invoke(userId,payload,call.principal<JWTPrincipal>()?.payload?.getClaim("sid")?.asString())==false || (authorizeSignal==null && directPeer != null && isBlockedBetween(userId, directPeer))) {
        sendError(envelope.requestId, "BLOCKED", "Interaction is blocked between these users")
        return
    }
    sessions.broadcastToUsers(
        userIds = targets,
        type = "call.signal",
        requestId = envelope.requestId,
        payload = payload.copy(fromUserId = userId,signalType=payload.signalType.uppercase(),sdpOrCandidate=when(payload.signalType.uppercase()) {
            "INVITE","GROUP_JOIN" -> payload.sdpOrCandidate?.uppercase()?.takeIf {it in setOf("AUDIO","VIDEO")}
            "OFFER","ANSWER","ICE_CANDIDATE" -> payload.sdpOrCandidate
            else -> null
        })
    )
}

private suspend inline fun <reified T> DefaultWebSocketServerSession.sendEvent(
    type: String,
    requestId: String?,
    payload: T
) {
    val frame = WsEnvelope(
        type = type,
        requestId = requestId,
        timestamp = Instant.now().toString(),
        payload = AppJson.encodeToJsonElement(payload)
    )
    send(Frame.Text(AppJson.encodeToString(frame)))
}

private suspend fun DefaultWebSocketServerSession.sendError(
    requestId: String?,
    code: String,
    message: String
) {
    sendEvent(
        type = "error",
        requestId = requestId,
        payload = WsErrorPayload(code = code, message = message)
    )
}
