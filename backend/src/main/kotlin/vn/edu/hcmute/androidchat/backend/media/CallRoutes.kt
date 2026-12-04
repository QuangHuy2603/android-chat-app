package vn.edu.hcmute.androidchat.backend.media

import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.auth.authenticate
import io.ktor.server.auth.jwt.JWTPrincipal
import io.ktor.server.auth.principal
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.encodeToJsonElement
import java.sql.Types
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import javax.sql.DataSource
import vn.edu.hcmute.androidchat.backend.common.AUTH_JWT_NAME
import vn.edu.hcmute.androidchat.backend.common.ApiErrorDetail
import vn.edu.hcmute.androidchat.backend.common.ApiErrorResponse
import vn.edu.hcmute.androidchat.backend.common.AppJson
import vn.edu.hcmute.androidchat.backend.common.authenticatedUserId

@Serializable
data class CallInviteRequest(
    val calleeId: Long,
    val media: String = "audio",
    val conversationId: Long? = null
)

@Serializable
data class GroupCallInviteRequest(
    val conversationId: Long,
    val participantIds: List<Long>,
    val media: String = "audio"
)

@Serializable
data class CallActionRequest(val callId: String, val reason: String = "HANGUP")

@Serializable
data class CallSessionResponse(
    val callId: String,
    val callerId: Long,
    val calleeId: Long? = null,
    val conversationId: Long? = null,
    val media: String,
    val mode: String = "DIRECT",
    val state: String,
    val participantIds: List<Long> = emptyList(),
    val activeParticipantIds: List<Long> = emptyList(),
    val revision: Long = 1,
    val expiresAt: String? = null,
    val declinedParticipantIds: List<Long> = emptyList(),
    val createdAt: String = java.time.Instant.now().toString(),
    val connectedAt: String? = null,
    val endedAt: String? = null,
    val outcome: String? = null,
    val callerName: String? = null
)

internal class CallForbiddenException(message: String) : RuntimeException(message)

fun Route.registerCallRoutes(registry: CallSessionRegistry) {
    authenticate(AUTH_JWT_NAME) {
        get("/calls/history") {
            val userId = call.authenticatedUser() ?: return@get
            call.handleCallAction {
                val limit = call.request.queryParameters["limit"]?.let { it.toIntOrNull() ?: throw IllegalArgumentException() } ?: 30
                val missed = call.request.queryParameters["missed"]?.let { it.toBooleanStrictOrNull() ?: throw IllegalArgumentException() } ?: false
                call.respond(registry.history.page(userId, limit, call.request.queryParameters["cursor"], missed))
            }
        }
        get("/calls/history/{callId}") {
            val userId = call.authenticatedUser() ?: return@get
            call.handleCallAction {
                call.respond(registry.history.detail(userId, call.parameters["callId"].orEmpty()) ?: throw NoSuchElementException())
            }
        }
        post("/calls/invite") {
            val userId = call.authenticatedUser() ?: return@post
            call.handleCallAction {
                call.respond(HttpStatusCode.Created, registry.invite(userId, call.receive(), call.sessionId()))
            }
        }
        post("/calls/answer") {
            val userId = call.authenticatedUser() ?: return@post
            call.handleCallAction {
                val request = call.receive<CallActionRequest>()
                call.respond(HttpStatusCode.OK, registry.answer(userId, request.callId, accepted = true, sessionId = call.sessionId()))
            }
        }
        post("/calls/decline") {
            val userId = call.authenticatedUser() ?: return@post
            call.handleCallAction {
                val request = call.receive<CallActionRequest>()
                call.respond(HttpStatusCode.OK, registry.answer(userId, request.callId, accepted = false, sessionId = call.sessionId()))
            }
        }
        post("/calls/end") {
            val userId = call.authenticatedUser() ?: return@post
            call.handleCallAction {
                val request = call.receive<CallActionRequest>()
                call.respond(HttpStatusCode.OK, registry.end(userId, request.callId, call.sessionId(), request.reason))
            }
        }
        post("/calls/connected") {
            val userId = call.authenticatedUser() ?: return@post
            call.handleCallAction {
                val request = call.receive<CallActionRequest>()
                call.respond(registry.connected(userId, request.callId, call.sessionId()))
            }
        }
        post("/calls/group/invite") {
            val userId = call.authenticatedUser() ?: return@post
            call.handleCallAction {
                call.respond(HttpStatusCode.Created, registry.groupInvite(userId, call.receive(), call.sessionId()))
            }
        }
        post("/calls/group/{callId}/join") {
            val userId = call.authenticatedUser() ?: return@post
            val callId = call.parameters["callId"].orEmpty()
            call.handleCallAction {
                call.respond(HttpStatusCode.OK, registry.groupJoin(userId, callId, call.sessionId()))
            }
        }
        post("/calls/group/{callId}/leave") {
            val userId = call.authenticatedUser() ?: return@post
            val callId = call.parameters["callId"].orEmpty()
            call.handleCallAction {
                call.respond(HttpStatusCode.OK, registry.groupLeave(userId, callId, call.sessionId()))
            }
        }
        get("/calls/active") {
            val userId = call.authenticatedUser() ?: return@get
            call.handleCallAction {
                val raw = call.request.queryParameters["conversationId"]
                val conversationId = raw?.toLongOrNull()?.takeIf { it > 0L }
                require(raw == null || conversationId != null)
                call.respond(registry.activeSessions(userId, conversationId))
            }
        }
        post("/calls/group/{callId}/decline") {
            val userId = call.authenticatedUser() ?: return@post
            call.handleCallAction {
                call.respond(registry.groupDecline(userId, call.parameters["callId"].orEmpty(), call.sessionId()))
            }
        }
        get("/calls/{callId}") {
            val userId = call.authenticatedUser() ?: return@get
            val callId = call.parameters["callId"].orEmpty()
            call.handleCallAction {
                call.respond(HttpStatusCode.OK, registry.getSession(userId, callId))
            }
        }
    }
}

private suspend fun ApplicationCall.authenticatedUser(): Long? {
    val userId = principal<JWTPrincipal>()?.authenticatedUserId()
    if (userId == null) {
        respond(HttpStatusCode.Unauthorized, callError("UNAUTHORIZED"))
    }
    return userId
}

private suspend fun ApplicationCall.handleCallAction(block: suspend () -> Unit) {
    try {
        block()
    } catch (_: NoSuchElementException) {
        respond(HttpStatusCode.NotFound, callError("NOT_FOUND"))
    } catch (_: CallForbiddenException) {
        respond(HttpStatusCode.Forbidden, callError("CALL_NOT_ALLOWED"))
    } catch (_: CallBusyException) {
        respond(HttpStatusCode.Conflict, callError("CALL_BUSY"))
    } catch (_: IllegalStateException) {
        respond(HttpStatusCode.Conflict, callError("INVALID_CALL_STATE"))
    } catch (_: IllegalArgumentException) {
        respond(HttpStatusCode.BadRequest, callError("VALIDATION_ERROR"))
    }
}

private fun callError(code: String) =
    ApiErrorResponse(ApiErrorDetail(code, "Call operation failed"))

private fun ApplicationCall.sessionId(): String? = principal<JWTPrincipal>()?.payload?.getClaim("sid")?.asString()
