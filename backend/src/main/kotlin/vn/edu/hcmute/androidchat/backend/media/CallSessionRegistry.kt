package vn.edu.hcmute.androidchat.backend.media

import java.sql.Connection
import java.sql.SQLException
import java.sql.Timestamp
import java.sql.Types
import java.time.Clock
import java.time.Instant
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import javax.sql.DataSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.encodeToJsonElement
import vn.edu.hcmute.androidchat.backend.chat.CallSignalPayload
import vn.edu.hcmute.androidchat.backend.common.AppJson

internal class CallNotFriendsException : RuntimeException("Direct calls require friendship")

internal class CallBusyException : IllegalStateException("Account already has an active call")

class CallSessionRegistry(
    private val dataSource: DataSource? = null,
    private val isBlockedBetween: suspend (Long, Long) -> Boolean = { _, _ -> false },
    private val isConversationMember: (suspend (Long, Long) -> Boolean)? = null,
    private val onCallEvent: suspend (Set<Long>, String, kotlinx.serialization.json.JsonElement) -> Unit = { _, _, _ -> },
    private val clock: Clock = Clock.systemUTC(),
    private val onTerminalCall: suspend (CallSessionResponse) -> Unit = {},
    private val onGroupParticipation: suspend (CallSessionResponse, Long, String) -> Unit = { _, _, _ -> },
    private val callerName: suspend (Long) -> String? = { null },
    private val areFriends: suspend (Long, Long) -> Boolean = { _, _ -> false }
) {
    private val sessions = ConcurrentHashMap<String, CallSessionResponse>()
    private val bindings = ConcurrentHashMap<String, MutableMap<Long, String>>()
    private val departed = ConcurrentHashMap<String, MutableSet<Long>>()
    private val heartbeats = ConcurrentHashMap<Pair<String, Long>, Instant>()
    private val mutex = Mutex()

    suspend fun invite(callerId: Long, request: CallInviteRequest, sessionId: String? = null): CallSessionResponse {
        require(request.calleeId > 0 && request.calleeId != callerId)
        require(request.media in setOf("audio", "video"))
        checkDirectAllowed(callerId, request.calleeId)
        request.conversationId?.let { require(it > 0); requireMember(it, callerId); requireMember(it, request.calleeId) }
        val result = mutex.withLock {
            expireLocked()
            ensureNotBusy(callerId)
            ensureNotBusy(request.calleeId)
            val value = CallSessionResponse(
                callId = UUID.randomUUID().toString(), callerId = callerId, calleeId = request.calleeId,
                conversationId = request.conversationId, media = request.media, state = "RINGING",
                participantIds = listOf(callerId, request.calleeId), activeParticipantIds = listOf(callerId),
                expiresAt = clock.instant().plusSeconds(30).toString(), createdAt = clock.instant().toString(),
                callerName = callerName(callerId)
            )
            bind(value.callId, callerId, sessionId)
            persist(value)
        }
        emit(setOf(request.calleeId), "call.invite", result)
        return result
    }

    suspend fun answer(userId: Long, callId: String, accepted: Boolean, sessionId: String? = null): CallSessionResponse {
        val value = mutex.withLock {
            expireLocked()
            val old = load(callId) ?: throw NoSuchElementException()
            if (old.mode != "DIRECT" || old.calleeId != userId) throw CallForbiddenException("Only the callee may answer")
            requireLive(old)
            if (accepted) {
                checkDirectAllowed(old.callerId, userId)
                old.conversationId?.let { requireMember(it, userId); requireMember(it, old.callerId) }
                ensureNotBusy(userId, callId)
                requireBinding(callId, userId, sessionId)
                bind(callId, userId, sessionId)
            }
            if (old.state in setOf("ACCEPTED", "ACTIVE") && accepted) {
                requireBinding(callId, userId, sessionId)
                return@withLock old
            }
            check(old.state == "RINGING") { "Call was already answered" }
            old.copy(
                state = if (accepted) "ACCEPTED" else "DECLINED",
                activeParticipantIds = if (accepted) listOf(old.callerId, userId) else emptyList(),
                revision = old.revision + 1, expiresAt = null,
                declinedParticipantIds = if (accepted) old.declinedParticipantIds else listOf(userId)
            ).let { persist(it) }
        }
        emit(setOf(value.callerId), if (accepted) "call.accepted" else "call.declined", value)
        return value
    }

    suspend fun end(userId: Long, callId: String, sessionId: String? = null, reason: String = "HANGUP"): CallSessionResponse {
        require(reason in setOf("HANGUP", "TIMEOUT", "FAILED"))
        val value = mutex.withLock {
            val old = load(callId) ?: throw NoSuchElementException()
            if (!isParticipant(old, userId)) throw CallForbiddenException("Not a participant")
            requireBinding(callId, userId, sessionId)
            if (old.mode == "GROUP") throw IllegalStateException("Use group leave")
            if (terminal(old)) return@withLock old
            old.copy(state = if (old.state == "RINGING" && reason == "TIMEOUT") "EXPIRED" else "ENDED",
                outcome = when { reason == "FAILED" -> "FAILED"; old.connectedAt != null -> "COMPLETED"; reason == "TIMEOUT" -> "MISSED"; else -> "CANCELED" },
                activeParticipantIds = emptyList(), revision = old.revision + 1, expiresAt = null)
                .let { persist(it) }
        }
        emit(targets(value) - userId, "call.ended", value)
        return value
    }

    suspend fun connected(userId: Long, callId: String, sessionId: String? = null): CallSessionResponse {
        val value = mutex.withLock {
            val old = load(callId) ?: throw NoSuchElementException()
            if (userId !in old.activeParticipantIds) throw CallForbiddenException("Not an active participant")
            requireBinding(callId, userId, sessionId)
            requireLive(old)
            check(old.state in setOf("ACCEPTED", "ACTIVE"))
            if (old.connectedAt != null) return@withLock old
            old.copy(state = "ACTIVE", connectedAt = clock.instant().toString(), revision = old.revision + 1)
                .let { persist(it) }
        }
        emit(targets(value), "call.connected", value)
        return value
    }

    suspend fun groupInvite(callerId: Long, request: GroupCallInviteRequest, sessionId: String? = null): CallSessionResponse {
        require(request.conversationId > 0 && request.media in setOf("audio", "video"))
        require(request.participantIds.all { it > 0 })
        val invitees = request.participantIds.filter { it != callerId }.distinct()
        require(invitees.isNotEmpty())
        if (!isRealGroup(request.conversationId)) throw CallForbiddenException("A group conversation is required")
        requireMember(request.conversationId, callerId)
        for (peer in invitees) { requireMember(request.conversationId, peer); checkAllowed(callerId, peer) }
        var reused = false
        var joinedNow = true
        val result = mutex.withLock {
            expireLocked()
            val existing = allSessions().firstOrNull {
                it.mode == "GROUP" && it.conversationId == request.conversationId && !terminal(it)
            }
            if (existing != null) {
                ensureNotBusy(callerId, existing.callId)
                requireBinding(existing.callId, callerId, sessionId)
                bind(existing.callId, callerId, sessionId)
                reused = true
                joinedNow = callerId !in existing.activeParticipantIds
                val joined = existing.copy(
                    state = if ((existing.activeParticipantIds + callerId).distinct().size > 1) "ACTIVE" else existing.state,
                    participantIds = (existing.participantIds + callerId + invitees).distinct(),
                    activeParticipantIds = (existing.activeParticipantIds + callerId).distinct(),
                    expiresAt = if ((existing.activeParticipantIds + callerId).distinct().size > 1) null else existing.expiresAt,
                    declinedParticipantIds = existing.declinedParticipantIds - callerId,
                    revision = existing.revision + 1
                )
                persist(joined)
            } else {
                ensureNotBusy(callerId)
                val value = CallSessionResponse(
                    callId = UUID.randomUUID().toString(), callerId = callerId, conversationId = request.conversationId,
                    media = request.media, mode = "GROUP", state = "RINGING",
                    participantIds = listOf(callerId) + invitees, activeParticipantIds = listOf(callerId),
                    expiresAt = clock.instant().plusSeconds(30).toString(), createdAt = clock.instant().toString()
                )
                bind(value.callId, callerId, sessionId)
                persist(value)
            }
        }
        if (joinedNow) onGroupParticipation(result, callerId, "JOINED")
        emit(targets(result) - callerId, if (reused) "call.group.joined" else "call.group.invite", result)
        return result
    }

    suspend fun groupJoin(userId: Long, callId: String, sessionId: String? = null): CallSessionResponse {
        var joinedNow = false
        val result = mutex.withLock {
            expireLocked()
            val old = load(callId) ?: throw NoSuchElementException()
            require(old.mode == "GROUP")
            requireLive(old)
            val conversationId = old.conversationId ?: throw IllegalStateException("Missing conversation")
            requireMember(conversationId, userId, old)
            for (peer in old.activeParticipantIds) if (peer != userId) checkAllowed(userId, peer)
            ensureNotBusy(userId, callId)
            requireBinding(callId, userId, sessionId)
            if (userId in old.activeParticipantIds) return@withLock old
            joinedNow = true
            bind(callId, userId, sessionId)
            departed[callId]?.remove(userId)
            old.copy(
                state = "ACTIVE", participantIds = (old.participantIds + userId).distinct(),
                activeParticipantIds = (old.activeParticipantIds + userId).distinct(),
                declinedParticipantIds = old.declinedParticipantIds - userId, revision = old.revision + 1, expiresAt = null
            ).let { persist(it) }
        }
        if (joinedNow) onGroupParticipation(result, userId, "JOINED")
        emit(targets(result) - userId, "call.group.joined", result)
        return result
    }

    suspend fun heartbeat(userId: Long, callId: String, sessionId: String? = null): CallSessionResponse = mutex.withLock {
        expireLocked()
        val value = load(callId) ?: throw NoSuchElementException()
        requireLive(value)
        if (value.mode != "GROUP" || userId !in value.activeParticipantIds) throw CallForbiddenException("Not an active group participant")
        requireBinding(callId, userId, sessionId)
        value.conversationId?.let { requireMember(it, userId) }
        heartbeats[callId to userId] = clock.instant()
        value
    }

    suspend fun groupLeave(userId: Long, callId: String, sessionId: String? = null): CallSessionResponse =
        removeParticipant(userId, callId, sessionId, declined = false)

    suspend fun groupDecline(userId: Long, callId: String, sessionId: String? = null): CallSessionResponse =
        removeParticipant(userId, callId, sessionId, declined = true)

    private suspend fun removeParticipant(userId: Long, callId: String, sessionId: String?, declined: Boolean): CallSessionResponse {
        var leftNow = false
        val value = mutex.withLock {
            val old = load(callId) ?: throw NoSuchElementException()
            require(old.mode == "GROUP")
            if (!isParticipant(old, userId)) throw CallForbiddenException("Not a participant")
            requireBinding(callId, userId, sessionId)
            if (terminal(old)) return@withLock old
            if (declined && userId in old.declinedParticipantIds) return@withLock old
            if (!declined && userId !in old.activeParticipantIds && !invitedOrJoined(old, userId)) return@withLock old
            leftNow = !declined && userId in old.activeParticipantIds
            heartbeats.remove(callId to userId)
            val remaining = old.activeParticipantIds - userId
            departed.computeIfAbsent(callId) { ConcurrentHashMap.newKeySet() }.add(userId)
            old.copy(
                state = if (remaining.isEmpty()) "ENDED" else old.state,
                activeParticipantIds = remaining, revision = old.revision + 1,
                expiresAt = when {
                    remaining.isEmpty() -> null
                    remaining.size == 1 && old.participantIds.all { it in remaining || it in old.declinedParticipantIds || it in departed[callId].orEmpty() } ->
                        minOf(old.expiresAt?.let(Instant::parse) ?: Instant.MAX, clock.instant().plusSeconds(20)).toString()
                    else -> old.expiresAt
                },
                declinedParticipantIds = if (declined) (old.declinedParticipantIds + userId).distinct() else old.declinedParticipantIds
            ).let { persist(it, publishTerminal = false) }
        }
        if (leftNow) onGroupParticipation(value, userId, "LEFT")
        if (terminal(value)) {
            publishCallCard(value)
            emit(targets(value), "call.ended", value)
        }
        emit(targets(value) - userId, if (declined) "call.group.declined" else "call.group.left", value)
        return value
    }

    suspend fun getSession(userId: Long, callId: String): CallSessionResponse = mutex.withLock {
        expireLocked()
        val value = load(callId) ?: throw NoSuchElementException()
        val member = value.conversationId?.let { isConversationMember?.invoke(it, userId) } ?: isParticipant(value, userId)
        if (!member || (value.mode == "DIRECT" && !isParticipant(value, userId))) throw CallForbiddenException("Not a member")
        value.copy(callerName = callerName(value.callerId))
    }

    suspend fun activeSessions(userId: Long, conversationId: Long? = null): List<CallSessionResponse> = mutex.withLock {
        expireLocked()
        allSessions().filter { value ->
            !terminal(value) && (conversationId == null || value.conversationId == conversationId) &&
                (conversationId != null || userId !in value.declinedParticipantIds) &&
                (conversationId != null || value.mode != "GROUP" || invitedOrJoined(value, userId)) &&
                (isParticipant(value, userId) || (value.mode == "GROUP" && value.conversationId?.let { isConversationMember?.invoke(it, userId) } == true)) &&
                (value.conversationId == null || isConversationMember?.invoke(value.conversationId, userId) != false)
        }.map { it.copy(callerName = callerName(it.callerId)) }
    }

    suspend fun authorizeSignal(actor: Long, signal: CallSignalPayload, sessionId: String? = null): Boolean = mutex.withLock {
        expireLocked()
        val value = load(signal.callId) ?: return@withLock false
        if (terminal(value) || value.conversationId != signal.conversationId || actor !in value.activeParticipantIds) return@withLock false
        val kind = signal.signalType.uppercase()
        if (kind !in setOf("OFFER", "ANSWER", "ICE_CANDIDATE", "RENEGOTIATE")) return@withLock false
        val target = signal.targetUserId ?: return@withLock false
        if (target == actor || target !in value.activeParticipantIds) return@withLock false
        if (kind == "RENEGOTIATE" && (value.mode != "GROUP" || actor < target || signal.negotiationId.isNullOrBlank())) return@withLock false
        if (signal.negotiationId?.let { runCatching { UUID.fromString(it) }.isFailure } == true) return@withLock false
        try {
            requireMember(signal.conversationId, actor); requireMember(signal.conversationId, target)
            requireBinding(signal.callId, actor, sessionId);
            if(value.mode=="DIRECT") checkDirectAllowed(actor,target) else checkAllowed(actor,target)
            true
        } catch (_: CallNotFriendsException) { false } catch (_: CallForbiddenException) { false } catch (_: CallBusyException) { false }
    }

    suspend fun expireInvitations() = mutex.withLock { expireLocked() }

    suspend fun closeStaleSessionsOnStartup() = mutex.withLock {
        for (old in allSessions().filterNot(::terminal)) {
            persist(old.copy(state = "ENDED", activeParticipantIds = emptyList(), expiresAt = null, revision = old.revision + 1))
        }
    }

    suspend fun disconnected(userId: Long, stillOffline: () -> Boolean) {
        kotlinx.coroutines.delay(15_000)
        if (!stillOffline()) return
        val active = mutex.withLock { allSessions().filter { !terminal(it) && userId in it.activeParticipantIds } }
        for (value in active) {
            if (value.mode == "GROUP") groupLeave(userId, value.callId)
            else end(userId, value.callId)
        }
    }

    private suspend fun expireLocked() {
        val now = clock.instant()
        for (original in allSessions()) {
            var old = original
            if (!terminal(old) && old.mode == "GROUP") {
                val stale = old.activeParticipantIds.filter { user -> heartbeats[old.callId to user]?.plusSeconds(20)?.isAfter(now) == false }
                if (stale.isNotEmpty()) {
                    stale.forEach { heartbeats.remove(old.callId to it) }
                    departed.computeIfAbsent(old.callId) { ConcurrentHashMap.newKeySet() }.addAll(stale)
                    val remaining = old.activeParticipantIds - stale.toSet()
                    old = persist(old.copy(activeParticipantIds = remaining, revision = old.revision + 1,
                        state = if (remaining.isEmpty()) "ENDED" else old.state,
                        expiresAt = if (remaining.isEmpty()) null else if (remaining.size == 1) old.expiresAt ?: now.plusSeconds(20).toString() else old.expiresAt), publishTerminal = false)
                    stale.forEach { onGroupParticipation(old, it, "LEFT") }
                    if (terminal(old)) publishCallCard(old)
                    emit(targets(old), if (terminal(old)) "call.ended" else "call.group.left", old)
                }
            }
            val expired = old.expiresAt?.let { !Instant.parse(it).isAfter(now) } == true
            val emptyGroup = old.mode == "GROUP" && old.activeParticipantIds.isEmpty()
            val loneGroup = old.mode == "GROUP" && old.activeParticipantIds.size <= 1 && expired
            if (!terminal(old) && (emptyGroup || loneGroup || old.state == "RINGING" && expired)) {
                val next = old.copy(state = if (emptyGroup || old.state != "RINGING") "ENDED" else "EXPIRED",
                    activeParticipantIds = emptyList(), expiresAt = null, revision = old.revision + 1)
                persist(next)
                emit(targets(next), "call.ended", next)
            }
        }
    }

    private suspend fun ensureNotBusy(userId: Long, exceptCallId: String? = null) {
        if (allSessions().any { it.callId != exceptCallId && !terminal(it) && userId in it.activeParticipantIds }) throw CallBusyException()
    }

    private suspend fun requireMember(conversationId: Long, userId: Long, session: CallSessionResponse? = null) {
        val allowed = isConversationMember?.invoke(conversationId, userId) ?: (session == null || userId in session.participantIds)
        if (!allowed) throw CallForbiddenException("Not an active conversation member")
    }

    private suspend fun checkDirectAllowed(first: Long, second: Long) {
        if(!areFriends(first, second)) throw CallNotFriendsException()
        checkAllowed(first, second)
    }

    private suspend fun checkAllowed(first: Long, second: Long) {
        if (isBlockedBetween(first, second)) throw CallForbiddenException("Interaction is blocked")
    }

    private suspend fun isRealGroup(conversationId: Long): Boolean = withContext(Dispatchers.IO) {
        val source = dataSource ?: return@withContext true
        source.connection.use { c -> c.prepareStatement("SELECT 1 FROM conversations WHERE id=? AND type='GROUP'").use { q ->
            q.setLong(1, conversationId); q.executeQuery().use { it.next() }
        } }
    }

    private fun bind(callId: String, userId: Long, sessionId: String?) {
        if (sessionId != null) bindings.computeIfAbsent(callId) { ConcurrentHashMap() }[userId] = sessionId
    }

    private fun requireBinding(callId: String, userId: Long, sessionId: String?) {
        if (dataSource != null && sessionId != null && userId in sessions[callId]?.activeParticipantIds.orEmpty() && bindings[callId]?.get(userId)?.let { it != sessionId } == true) throw CallBusyException()
    }

    private fun terminal(value: CallSessionResponse) = value.state in setOf("ENDED", "DECLINED", "EXPIRED")
    private fun requireLive(value: CallSessionResponse) {
        check(!terminal(value)) { "Call is no longer active" }
    }
    private fun isParticipant(value: CallSessionResponse, userId: Long) = userId in targets(value)
    private fun targets(value: CallSessionResponse) = (value.participantIds + value.activeParticipantIds + listOfNotNull(value.callerId, value.calleeId)).toSet()

    private suspend fun emit(users: Set<Long>, type: String, value: CallSessionResponse) {
        if (users.isNotEmpty()) {
            try { onCallEvent(users, type, AppJson.encodeToJsonElement(sessions[value.callId] ?: value)) }
            catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
            catch (_: Exception) { /* Persisted state is recovered through GET after transport failure. */ }
        }
    }

    private suspend fun invitedOrJoined(value: CallSessionResponse, userId: Long): Boolean = withContext(Dispatchers.IO) {
        val source = dataSource ?: return@withContext userId in value.participantIds && userId !in departed[value.callId].orEmpty()
        source.connection.use { c -> c.prepareStatement("SELECT state FROM call_participants WHERE call_id=? AND user_id=?").use { q ->
            q.setString(1, value.callId); q.setLong(2, userId)
            q.executeQuery().use { r -> r.next() && r.getString(1) in setOf("INVITED", "JOINED") }
        } }
    }

    private suspend fun persist(raw: CallSessionResponse, publishTerminal: Boolean = true): CallSessionResponse {
        val value = if (terminal(raw)) raw.copy(
            endedAt = raw.endedAt ?: clock.instant().toString(),
            outcome = raw.outcome ?: when {
                raw.state == "EXPIRED" -> "MISSED"
                raw.state == "DECLINED" -> "DECLINED"
                raw.connectedAt != null -> "COMPLETED"
                else -> "FAILED"
            }
        ) else raw
        withContext(Dispatchers.IO) {
            dataSource?.connection?.use { connection ->
                connection.autoCommit = false
                try {
                    val previous = connection.prepareStatement("SELECT user_id,state FROM call_participants WHERE call_id=?").use { q ->
                        q.setString(1, value.callId)
                        q.executeQuery().use { r -> buildMap { while (r.next()) put(r.getLong(1), r.getString(2)) } }
                    }
                    writeSession(connection, value)
                    connection.prepareStatement("DELETE FROM call_participants WHERE call_id=?").use { q -> q.setString(1, value.callId); q.executeUpdate() }
                    connection.prepareStatement("INSERT INTO call_participants(call_id,user_id,session_id,state) VALUES(?,?,?,?)").use { q ->
                        for (userId in targets(value)) {
                            q.setString(1, value.callId); q.setLong(2, userId); q.setString(3, bindings[value.callId]?.get(userId))
                            q.setString(4, when {
                                terminal(value) -> "LEFT"
                                userId in value.activeParticipantIds -> "JOINED"
                                userId in value.declinedParticipantIds -> "DECLINED"
                                previous[userId] in setOf("JOINED", "LEFT") || userId in departed[value.callId].orEmpty() -> "LEFT"
                                else -> "INVITED"
                            })
                            q.addBatch()
                        }
                        q.executeBatch()
                    }
                    connection.commit()
                } catch (failure: SQLException) {
                    connection.rollback()
                    if (failure.sqlState == "23505") throw CallBusyException()
                    throw failure
                } catch (failure: Throwable) { connection.rollback(); throw failure }
            }
        }
        sessions[value.callId] = value
        if (terminal(value)) heartbeats.keys.removeAll { it.first == value.callId }
        if (publishTerminal && terminal(value)) publishCallCard(value)
        return value
    }

    private val publishedCards = ConcurrentHashMap.newKeySet<String>()
    private suspend fun publishCallCard(value: CallSessionResponse) {
        if (value.callId in publishedCards || value.conversationId == null) return
        try {
            onTerminalCall(value)
            withContext(Dispatchers.IO) {
                dataSource?.connection?.use { c ->
                    c.prepareStatement("UPDATE call_sessions SET chat_event_published=TRUE WHERE call_id=?").use {
                        it.setString(1, value.callId); it.executeUpdate()
                    }
                }
            }
            publishedCards.add(value.callId)
        } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
        catch (_: Exception) { /* Durable pending flag is retried after restart or transport failure. */ }
    }

    suspend fun retryCallCards() = mutex.withLock {
        val pending = withContext(Dispatchers.IO) {
            val source = dataSource ?: return@withContext sessions.values.filter { terminal(it) && it.conversationId != null && it.callId !in publishedCards }
            source.connection.use { c ->
                c.prepareStatement("SELECT * FROM call_sessions WHERE chat_event_published=FALSE AND conversation_id IS NOT NULL AND state IN ('ENDED','DECLINED','EXPIRED') ORDER BY updated_at LIMIT 100").use { q ->
                    q.executeQuery().use { r -> buildList { while (r.next()) add(readSession(r)) } }
                }
            }
        }
        pending.forEach { publishCallCard(it) }
    }

    private fun writeSession(c: Connection, value: CallSessionResponse) {
        c.prepareStatement("""
            INSERT INTO call_sessions(call_id,conversation_id,caller_id,callee_id,media,mode,state,participant_ids,active_participant_ids,revision,expires_at,declined_participant_ids,created_at,connected_at,ended_at,outcome,chat_event_published)
            VALUES(?,?,?,?,?,?,?,?::jsonb,?::jsonb,?,?,?::jsonb,?,?,?,?,FALSE)
            ON CONFLICT(call_id) DO UPDATE SET state=EXCLUDED.state,participant_ids=EXCLUDED.participant_ids,
            active_participant_ids=EXCLUDED.active_participant_ids,revision=EXCLUDED.revision,expires_at=EXCLUDED.expires_at,
            declined_participant_ids=EXCLUDED.declined_participant_ids,connected_at=EXCLUDED.connected_at,
            ended_at=EXCLUDED.ended_at,outcome=EXCLUDED.outcome,
            chat_event_published=CASE WHEN call_sessions.state NOT IN ('ENDED','DECLINED','EXPIRED')
                AND EXCLUDED.state IN ('ENDED','DECLINED','EXPIRED') THEN FALSE ELSE call_sessions.chat_event_published END,
            updated_at=NOW()
        """.trimIndent()).use { q ->
            q.setString(1, value.callId)
            if (value.conversationId == null) q.setNull(2, Types.BIGINT) else q.setLong(2, value.conversationId)
            q.setLong(3, value.callerId)
            if (value.calleeId == null) q.setNull(4, Types.BIGINT) else q.setLong(4, value.calleeId)
            q.setString(5, value.media); q.setString(6, value.mode); q.setString(7, value.state)
            q.setString(8, AppJson.encodeToString(value.participantIds)); q.setString(9, AppJson.encodeToString(value.activeParticipantIds))
            q.setLong(10, value.revision); q.setTimestamp(11, value.expiresAt?.let { Timestamp.from(Instant.parse(it)) })
            q.setString(12, AppJson.encodeToString(value.declinedParticipantIds))
            q.setTimestamp(13, Timestamp.from(Instant.parse(value.createdAt)))
            q.setTimestamp(14, value.connectedAt?.let { Timestamp.from(Instant.parse(it)) })
            q.setTimestamp(15, value.endedAt?.let { Timestamp.from(Instant.parse(it)) })
            q.setString(16, value.outcome)
            q.executeUpdate()
        }
    }

    private suspend fun allSessions(): List<CallSessionResponse> = withContext(Dispatchers.IO) {
        val source = dataSource ?: return@withContext sessions.values.toList()
        source.connection.use { c -> c.prepareStatement("SELECT * FROM call_sessions WHERE state IN ('RINGING','ACCEPTED','ACTIVE')").use { q ->
            q.executeQuery().use { r -> buildList { while (r.next()) add(readSession(r)) } }
        } }
    }

    private suspend fun load(callId: String): CallSessionResponse? = withContext(Dispatchers.IO) {
        val source = dataSource ?: return@withContext sessions[callId]
        source.connection.use { c ->
            val value = c.prepareStatement("SELECT * FROM call_sessions WHERE call_id=?").use { q ->
                q.setString(1, callId); q.executeQuery().use { r -> if (r.next()) readSession(r) else null }
            }
            if (value != null) c.prepareStatement("SELECT user_id,session_id FROM call_participants WHERE call_id=? AND session_id IS NOT NULL").use { q ->
                q.setString(1, callId); q.executeQuery().use { r -> while (r.next()) bind(callId, r.getLong(1), r.getString(2)) }
            }
            if (value != null) sessions[callId] = value
            value
        }
    }

    private fun readSession(r: java.sql.ResultSet) = CallSessionResponse(
        callId = r.getString("call_id"), callerId = r.getLong("caller_id"),
        calleeId = r.getLong("callee_id").takeUnless { r.wasNull() },
        conversationId = r.getLong("conversation_id").takeUnless { r.wasNull() },
        media = r.getString("media"), mode = r.getString("mode"), state = r.getString("state"),
        participantIds = AppJson.decodeFromString(r.getString("participant_ids")),
        activeParticipantIds = AppJson.decodeFromString(r.getString("active_participant_ids")),
        revision = r.getLong("revision"), expiresAt = r.getTimestamp("expires_at")?.toInstant()?.toString(),
        declinedParticipantIds = AppJson.decodeFromString(r.getString("declined_participant_ids")),
        createdAt = r.getTimestamp("created_at").toInstant().toString(),
        connectedAt = r.getTimestamp("connected_at")?.toInstant()?.toString(),
        endedAt = r.getTimestamp("ended_at")?.toInstant()?.toString(), outcome = r.getString("outcome")
    )
}
