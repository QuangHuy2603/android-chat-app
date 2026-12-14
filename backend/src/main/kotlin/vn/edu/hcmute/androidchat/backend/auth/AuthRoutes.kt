package vn.edu.hcmute.androidchat.backend.auth

import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationCall
import io.ktor.server.auth.authenticate
import io.ktor.server.auth.jwt.JWTPrincipal
import io.ktor.server.auth.principal
import io.ktor.server.request.receive
import io.ktor.server.request.receiveChannel
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.response.respondBytes
import io.ktor.server.routing.Routing
import io.ktor.server.routing.get
import io.ktor.server.routing.patch
import io.ktor.server.routing.post
import io.ktor.server.routing.delete
import io.ktor.server.routing.routing
import io.ktor.utils.io.ByteReadChannel
import io.ktor.utils.io.readAvailable
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import vn.edu.hcmute.androidchat.backend.common.AUTH_JWT_NAME
import vn.edu.hcmute.androidchat.backend.common.ApiErrorDetail
import vn.edu.hcmute.androidchat.backend.common.ApiErrorResponse
import vn.edu.hcmute.androidchat.backend.common.DatabaseUnavailableException
import java.io.ByteArrayOutputStream
import java.nio.file.Files
import java.nio.file.Path
import java.sql.SQLException
import java.util.UUID
import vn.edu.hcmute.androidchat.backend.chat.ChatSessionRegistry

@Serializable
private data class VerifyPasswordRequest(val password:String)
@Serializable
private data class VerifyPasswordResponse(val verified:Boolean)

@Serializable
private data class LogoutResponse(val revoked: Boolean)

@Serializable
private data class MessageResponse(val message: String)

internal fun Application.registerAuthAndUserRoutes(authService: AuthService, phoneVerificationService: PhoneVerificationService, sessions: ChatSessionRegistry = ChatSessionRegistry(), onProfileUpdated: suspend (PublicUser) -> Unit = {}) {
    routing {
        registerAuthRoutes(authService, sessions)
        registerUserRoutes(authService, phoneVerificationService, sessions, onProfileUpdated)
    }
}

private fun Routing.registerAuthRoutes(authService: AuthService, sessions: ChatSessionRegistry) {
    post("/auth/forgot-password") {
        val request = call.receiveBodyOrRespondError<ForgotPasswordRequest>() ?: return@post
        call.response.header(HttpHeaders.CacheControl,"no-store")
        call.respondAuthResult(HttpStatusCode.OK) { authService.forgotPassword(request, call.request.local.remoteHost) }
    }
    post("/auth/reset-password") {
        val request = call.receiveBodyOrRespondError<ResetPasswordRequest>() ?: return@post
        call.respondAuthResult(HttpStatusCode.OK) {
            val userId = authService.resetPassword(request, call.request.local.remoteHost)
            sessions.disconnectUser(userId)
            MessageResponse("Password reset; sign in again")
        }
    }
    post("/auth/register") {
        val request = call.receiveBodyOrRespondError<RegisterRequest>() ?: return@post
        call.respondAuthResult(HttpStatusCode.Created) { authService.register(request) }
    }

    post("/auth/login") {
        val request = call.receiveBodyOrRespondError<LoginRequest>() ?: return@post
        call.respondAuthResult(HttpStatusCode.OK) { authService.login(request) }
    }

    post("/auth/refresh") {
        val request = call.receiveBodyOrRespondError<RefreshRequest>() ?: return@post
        call.respondAuthResult(HttpStatusCode.OK) { authService.refresh(request.refreshToken) }
    }

    authenticate(AUTH_JWT_NAME) {
        post("/auth/change-password") {
            val identity = call.authenticatedIdentityOrRespond() ?: return@post
            val request = call.receiveBodyOrRespondError<ChangePasswordRequest>() ?: return@post
            call.respondAuthResult(HttpStatusCode.OK) {
                authService.changePassword(identity.userId,request)
                sessions.disconnectUser(identity.userId)
                MessageResponse("Password changed; sign in again")
            }
        }
        post("/auth/verify-password") {
            val identity=call.authenticatedIdentityOrRespond() ?: return@post
            val request=call.receiveBodyOrRespondError<VerifyPasswordRequest>() ?: return@post
            call.response.header(HttpHeaders.CacheControl,"no-store")
            call.respondAuthResult(HttpStatusCode.OK) { VerifyPasswordResponse(authService.verifyPassword(identity.userId,request.password)) }
        }
        post("/auth/logout") {
            val request = call.receiveBodyOrRespondError<LogoutRequest>() ?: return@post
            val identity = call.authenticatedIdentityOrRespond() ?: return@post
            call.respondAuthResult(HttpStatusCode.OK) {
                LogoutResponse(authService.logout(request.refreshToken, identity.userId, identity.sessionId))
            }
        }
    }
}

private fun Routing.registerUserRoutes(authService: AuthService, phoneVerificationService: PhoneVerificationService, sessions: ChatSessionRegistry = ChatSessionRegistry(), onProfileUpdated: suspend (PublicUser) -> Unit = {}) {
    suspend fun publishProfile(user: PublicUser) {
        try { onProfileUpdated(user) }
        catch (cancelled: CancellationException) { throw cancelled }
        catch (failure: Exception) { org.slf4j.LoggerFactory.getLogger("ProfileEvents").warn("Profile event delivery failed: {}", failure.javaClass.simpleName) }
    }
    get("/users/avatars/{fileName}") {
        val fileName = call.parameters["fileName"].orEmpty()
        if (!AVATAR_FILE_PATTERN.matches(fileName)) {
            call.respondError(HttpStatusCode.NotFound, "NOT_FOUND", "Avatar was not found")
            return@get
        }
        val path = avatarStorageDirectory().resolve(fileName)
        val bytes = withContext(Dispatchers.IO) {
            if (Files.isRegularFile(path)) Files.readAllBytes(path) else null
        }
        if (bytes == null) {
            call.respondError(HttpStatusCode.NotFound, "NOT_FOUND", "Avatar was not found")
            return@get
        }
        val contentType = when {
            fileName.endsWith(".png") -> ContentType.Image.PNG
            fileName.endsWith(".webp") -> ContentType("image", "webp")
            else -> ContentType.Image.JPEG
        }
        call.response.header(HttpHeaders.CacheControl, "public, max-age=86400")
        call.respondBytes(bytes, contentType)
    }

    authenticate(AUTH_JWT_NAME) {
        get("/users/me/privacy") {
            val who=call.authenticatedIdentityOrRespond() ?: return@get
            call.response.header(HttpHeaders.CacheControl,"no-store")
            call.respondAuthResult(HttpStatusCode.OK) { authService.privacy.settings(who.userId) }
        }
        patch("/users/me/privacy") {
            val who=call.authenticatedIdentityOrRespond() ?: return@patch
            val body=call.receiveBodyOrRespondError<PrivacyPatch>() ?: return@patch
            call.respondAuthResult(HttpStatusCode.OK) { authService.privacy.patch(who.userId,body) }
        }
        get("/users/me/avatar-history") {
            val who=call.authenticatedIdentityOrRespond() ?: return@get
            call.response.header(HttpHeaders.CacheControl,"no-store")
            call.respondAuthResult(HttpStatusCode.OK) { authService.avatarHistory(who.userId) }
        }
        patch("/users/me/personal-information/{field}") {
            val who=call.authenticatedIdentityOrRespond() ?: return@patch
            val body=call.receiveBodyOrRespondError<PersonalField>() ?: return@patch
            call.respondAuthResult(HttpStatusCode.OK) { authService.patchPersonalField(who.userId,call.parameters["field"].orEmpty(),body) }
        }
        get("/users/me/blocks/{channel}") {
            call.response.header(HttpHeaders.CacheControl,"no-store")
            val who=call.authenticatedIdentityOrRespond() ?: return@get
            call.respondAuthResult(HttpStatusCode.OK) {
                val channel=runCatching {BlockChannel.valueOf(call.parameters["channel"].orEmpty().uppercase())}.getOrElse {throw AuthValidationException("Invalid block channel")}
                authService.privacy.blocks(who.userId,channel)
            }
        }
        post("/users/{targetUserId}/block/{channel}") {
            val who=call.authenticatedIdentityOrRespond() ?: return@post
            val target=call.targetUserIdOrRespond() ?: return@post
            call.respondAuthNoContent {
                val channel=runCatching {BlockChannel.valueOf(call.parameters["channel"].orEmpty().uppercase())}.getOrElse {throw AuthValidationException("Invalid block channel")}
                authService.privacy.changeBlock(who.userId,target,channel,true)
            }
        }
        delete("/users/{targetUserId}/block/{channel}") {
            val who=call.authenticatedIdentityOrRespond() ?: return@delete
            val target=call.targetUserIdOrRespond() ?: return@delete
            call.respondAuthNoContent {
                val channel=runCatching {BlockChannel.valueOf(call.parameters["channel"].orEmpty().uppercase())}.getOrElse {throw AuthValidationException("Invalid block channel")}
                authService.privacy.changeBlock(who.userId,target,channel,false)
            }
        }
        post("/users/resolve-profile") {
            call.response.header(HttpHeaders.CacheControl,"no-store")
            val who=call.authenticatedIdentityOrRespond() ?: return@post
            val body=call.receiveBodyOrRespondError<ResolveProfileRequest>() ?: return@post
            call.respondAuthResult(HttpStatusCode.OK) {authService.privacy.resolve(who.userId,body.payload)}
        }
        post("/users/me/contact-card") {
            val who=call.authenticatedIdentityOrRespond() ?: return@post
            call.respondAuthResult(HttpStatusCode.OK) {authService.privacy.card(who.userId)}
        }
        get("/users/{targetUserId}/common-group-proof") {
            val who=call.authenticatedIdentityOrRespond() ?: return@get
            val target=call.targetUserIdOrRespond() ?: return@get
            call.respondAuthResult(HttpStatusCode.OK) {authService.privacy.commonGroupProof(who.userId,target)}
        }
        get("/users/{userId}/profile") {
            val identity = call.authenticatedIdentityOrRespond() ?: return@get
            val owner = call.parameters["userId"]?.toLongOrNull()
            if (owner == null || owner <= 0) { call.respondError(HttpStatusCode.BadRequest,"VALIDATION_ERROR","Invalid user ID"); return@get }
            call.response.header(HttpHeaders.CacheControl,"no-store")
            call.respondAuthResult(HttpStatusCode.OK) { authService.otherUserProfile(owner,identity.userId) }
        }
        get("/users/me/personal-information") {
            val identity = call.authenticatedIdentityOrRespond() ?: return@get
            call.response.header(HttpHeaders.CacheControl, "no-store")
            call.respondAuthResult(HttpStatusCode.OK) { authService.personalInformation(identity.userId,identity.userId) }
        }
        patch("/users/me/personal-information") {
            val identity = call.authenticatedIdentityOrRespond() ?: return@patch
            val request = call.receiveBodyOrRespondError<PersonalInformation>() ?: return@patch
            call.response.header(HttpHeaders.CacheControl, "no-store")
            call.respondAuthResult(HttpStatusCode.OK) { authService.savePersonalInformation(identity.userId,request) }
        }
        get("/users/{userId}/personal-information") {
            val identity = call.authenticatedIdentityOrRespond() ?: return@get
            val owner = call.parameters["userId"]?.toLongOrNull()
            if (owner == null) { call.respondError(HttpStatusCode.BadRequest,"VALIDATION_ERROR","Invalid user ID"); return@get }
            call.response.header(HttpHeaders.CacheControl, "no-store")
            call.respondAuthResult(HttpStatusCode.OK) { authService.personalInformation(owner,identity.userId) }
        }
        get("/users/me") {
            val identity = call.authenticatedIdentityOrRespond() ?: return@get
            call.respondAuthResult(HttpStatusCode.OK) {
                authService.currentUser(identity.userId).toPublicUser(includeEmail = true, includePhone = true)
            }
        }

        patch("/users/me") {
            val request = call.receiveBodyOrRespondError<UpdateProfileRequest>() ?: return@patch
            val identity = call.authenticatedIdentityOrRespond() ?: return@patch
            call.respondAuthResult(HttpStatusCode.OK) {
                authService.updateProfile(identity.userId, request)
                    .toPublicUser(includeEmail = true, includePhone = true)
                    .also { publishProfile(it) }
            }
        }

        post("/users/me/avatar") {
            val identity = call.authenticatedIdentityOrRespond() ?: return@post
            val bytes = readBoundedBytes(call.receiveChannel(), MAX_AVATAR_BYTES)
            if (bytes == null) {
                call.respondError(HttpStatusCode.PayloadTooLarge, "PAYLOAD_TOO_LARGE", "Avatar image must not exceed 5 MB")
                return@post
            }
            val ext = detectAvatarExtension(bytes)
            if (ext == null) {
                call.respondError(HttpStatusCode.BadRequest, "VALIDATION_ERROR", "Avatar must be a PNG, JPEG, or WebP image")
                return@post
            }
            val fileName = "avatar-${identity.userId}-${System.currentTimeMillis()}.$ext"
            call.respondAuthResult(HttpStatusCode.OK) {
                val dir = avatarStorageDirectory()
                Files.createDirectories(dir)
                try {
                    Files.write(dir.resolve(fileName), bytes)
                    authService.updateProfile(identity.userId, UpdateProfileRequest(avatarUrl = "/users/avatars/$fileName"))
                        .toPublicUser(includeEmail = true, includePhone = true)
                        .also { publishProfile(it) }
                } catch (failure: Exception) {
                    Files.deleteIfExists(dir.resolve(fileName))
                    throw failure
                }
            }
        }

        get("/users/search") {
            val identity = call.authenticatedIdentityOrRespond() ?: return@get
            val query = call.request.queryParameters["q"].orEmpty()
            val cursor = call.request.queryParameters["cursor"]
            val limit = call.request.queryParameters["limit"]?.toIntOrNull() ?: 30
            call.respondAuthResult(HttpStatusCode.OK) {
                authService.searchUsers(query, cursor, limit, identity.userId)
            }
        }

        get("/users/by-phone") {
            val identity = call.authenticatedIdentityOrRespond() ?: return@get
            val phone = call.request.queryParameters["phone"]
            if (phone.isNullOrBlank()) {
                call.respondError(HttpStatusCode.BadRequest, "VALIDATION_ERROR", "Phone number is required")
                return@get
            }
            call.respondAuthResult(HttpStatusCode.OK) {
                authService.findByPhone(phone, identity.userId).let { it.toPublicUser().copy(discoveryToken=authService.privacy.issueDiscovery(identity.userId,it.id,DiscoverySource.PHONE)) }
            }
        }

        get("/users/me/phone-discovery") {
            val identity = call.authenticatedIdentityOrRespond() ?: return@get
            call.respondAuthResult(HttpStatusCode.OK) {
                authService.phoneDiscoverySettings(identity.userId)
            }
        }

        post("/users/me/phone-verification") {
            val request = call.receiveBodyOrRespondError<PhoneVerificationRequest>() ?: return@post
            val identity = call.authenticatedIdentityOrRespond() ?: return@post
            call.respondAuthResult(HttpStatusCode.OK) { phoneVerificationService.request(identity.userId, request.phone) }
        }

        post("/users/me/phone-verification/verify") {
            val request = call.receiveBodyOrRespondError<PhoneVerificationCodeRequest>() ?: return@post
            val identity = call.authenticatedIdentityOrRespond() ?: return@post
            call.respondAuthResult(HttpStatusCode.OK) {
                phoneVerificationService.verify(identity.userId, request.phone, request.code)
            }
        }

        patch("/users/me/phone-discovery") {
            val request = call.receiveBodyOrRespondError<UpdatePhoneDiscoveryRequest>() ?: return@patch
            val identity = call.authenticatedIdentityOrRespond() ?: return@patch
            call.respondAuthResult(HttpStatusCode.OK) {
                authService.updatePhoneDiscovery(identity.userId, request)
            }
        }

        post("/friend-requests") {
            val request = call.receiveBodyOrRespondError<CreateFriendRequestRequest>() ?: return@post
            val identity = call.authenticatedIdentityOrRespond() ?: return@post
            call.respondAuthResult(HttpStatusCode.Created) {
                authService.createFriendRequest(identity.userId, request).also { sessions.publishFriendRequest(it, identity.userId) }
            }
        }

        get("/friend-requests") {
            val identity = call.authenticatedIdentityOrRespond() ?: return@get
            val direction = call.request.queryParameters["direction"].orEmpty()
            call.respondAuthResult(HttpStatusCode.OK) {
                authService.listFriendRequests(identity.userId, direction)
            }
        }

        post("/friend-requests/{id}/accept") {
            val identity = call.authenticatedIdentityOrRespond() ?: return@post
            val requestId = call.friendRequestIdOrRespond() ?: return@post
            call.respondAuthResult(HttpStatusCode.OK) {
                authService.acceptFriendRequest(requestId, identity.userId).also { sessions.publishFriendRequest(it, identity.userId) }
            }
        }

        post("/friend-requests/{id}/reject") {
            val identity = call.authenticatedIdentityOrRespond() ?: return@post
            val requestId = call.friendRequestIdOrRespond() ?: return@post
            call.respondAuthResult(HttpStatusCode.OK) {
                authService.rejectFriendRequest(requestId, identity.userId).also { sessions.publishFriendRequest(it, identity.userId) }
            }
        }

        delete("/friend-requests/{id}") {
            val identity = call.authenticatedIdentityOrRespond() ?: return@delete
            val requestId = call.friendRequestIdOrRespond() ?: return@delete
            call.respondAuthNoContent {
                authService.cancelFriendRequest(requestId, identity.userId).also { sessions.publishFriendRequest(it, identity.userId) }
            }
        }

        delete("/friends/{targetUserId}") {
            val identity = call.authenticatedIdentityOrRespond() ?: return@delete
            val target = call.targetUserIdOrRespond() ?: return@delete
            call.respondAuthNoContent { authService.removeFriend(identity.userId, target) }
        }

        get("/friends") {
            val identity = call.authenticatedIdentityOrRespond() ?: return@get
            call.respondAuthResult(HttpStatusCode.OK) {
                authService.listFriends(identity.userId)
            }
        }

        get("/users/blocked") {
            val identity = call.authenticatedIdentityOrRespond() ?: return@get
            call.respondAuthResult(HttpStatusCode.OK) {
                authService.listBlockedUsers(identity.userId)
            }
        }

        post("/users/{targetUserId}/block") {
            val identity = call.authenticatedIdentityOrRespond() ?: return@post
            val targetUserId = call.targetUserIdOrRespond() ?: return@post
            call.respondAuthNoContent {
                authService.blockUser(identity.userId, targetUserId)
            }
        }

        delete("/users/{targetUserId}/block") {
            val identity = call.authenticatedIdentityOrRespond() ?: return@delete
            val targetUserId = call.targetUserIdOrRespond() ?: return@delete
            call.respondAuthNoContent {
                authService.unblockUser(identity.userId, targetUserId)
            }
        }
    }
}

private data class AuthenticatedIdentity(val userId: Long, val sessionId: UUID)

private suspend fun ApplicationCall.authenticatedIdentityOrRespond(): AuthenticatedIdentity? {
    val principal = principal<JWTPrincipal>()
    val userId = principal?.payload?.subject?.toLongOrNull()
    val sessionId = principal?.payload?.getClaim("sid")?.asString()
        ?.let { runCatching { UUID.fromString(it) }.getOrNull() }
    if (userId == null || userId <= 0 || sessionId == null) {
        respondError(HttpStatusCode.Unauthorized, "UNAUTHORIZED", "A valid authenticated session is required")
        return null
    }
    return AuthenticatedIdentity(userId, sessionId)
}

private suspend inline fun <reified T : Any> ApplicationCall.receiveBodyOrRespondError(): T? = try {
    receive<T>()
} catch (exception: CancellationException) {
    throw exception
} catch (_: Exception) {
    respondError(HttpStatusCode.BadRequest, "VALIDATION_ERROR", "Request body is invalid")
    null
}

private suspend fun ApplicationCall.friendRequestIdOrRespond(): Long? =
    parameters["id"]?.toLongOrNull()?.takeIf { it > 0L } ?: run {
        respondError(HttpStatusCode.BadRequest, "VALIDATION_ERROR", "Friend request id must be a positive integer")
        null
    }

private suspend fun ApplicationCall.targetUserIdOrRespond(): Long? =
    parameters["targetUserId"]?.toLongOrNull()?.takeIf { it > 0L } ?: run {
        respondError(HttpStatusCode.BadRequest, "VALIDATION_ERROR", "Target user ID must be a positive integer")
        null
    }

private suspend inline fun <reified T : Any> ApplicationCall.respondAuthResult(
    successStatus: HttpStatusCode,
    crossinline action: suspend () -> T
) {
    try {
        respond(successStatus, withContext(Dispatchers.IO) { action() })
    } catch (exception: AuthValidationException) {
        respondError(HttpStatusCode.BadRequest, "VALIDATION_ERROR", exception.message ?: "Request is invalid")
    } catch (exception: AuthConflictException) {
        respondError(HttpStatusCode.Conflict, "CONFLICT", exception.message ?: "Request conflicts with existing data")
    } catch (_: AuthRateLimitException) {
        response.headers.append("Retry-After", "60")
        respondError(HttpStatusCode.TooManyRequests, "RATE_LIMITED", "Too many requests; try again later")
    } catch (_: PhoneVerificationRateLimitException) {
        respondError(HttpStatusCode.TooManyRequests, "RATE_LIMITED", "Too many verification requests; try again later")
    } catch (_: InvalidPhoneVerificationCodeException) {
        respondError(HttpStatusCode.BadRequest, "INVALID_VERIFICATION_CODE", "Verification code is invalid or expired")
    } catch (_: PhoneVerificationUnavailableException) {
        respondError(HttpStatusCode.ServiceUnavailable, "PHONE_VERIFICATION_UNAVAILABLE", "Phone verification provider is not configured")
    } catch (_: RecoveryDeliveryException) {
        respondError(HttpStatusCode.ServiceUnavailable, "EMAIL_DELIVERY_UNAVAILABLE", "Recovery email is temporarily unavailable")
    } catch (_: InvalidRecoveryCodeException) {
        respondError(HttpStatusCode.BadRequest, "INVALID_RECOVERY_CODE", "Recovery code is invalid or expired")
    } catch (_: WrongCurrentPasswordException) {
        respondError(HttpStatusCode.BadRequest, "WRONG_CURRENT_PASSWORD", "Current password is incorrect")
    } catch (_: UserBlockedException) {
        respondError(HttpStatusCode.Forbidden, "BLOCKED", "Interaction is blocked between these users")
    } catch (exception: InvalidCredentialsException) {
        respondError(HttpStatusCode.Unauthorized, "UNAUTHORIZED", exception.message ?: "Credentials are invalid")
    } catch (exception: InvalidRefreshTokenException) {
        respondError(HttpStatusCode.Unauthorized, "UNAUTHORIZED", exception.message ?: "Refresh token is invalid")
    } catch (_: UserNotFoundException) {
        respondError(HttpStatusCode.NotFound, "NOT_FOUND", "User was not found")
    } catch (_: FriendRequestNotFoundException) {
        respondError(HttpStatusCode.NotFound, "NOT_FOUND", "Friend request was not found")
    } catch (_: AlreadyFriendsException) {
        respondError(HttpStatusCode.Conflict, "CONFLICT", "Users are already friends")
    } catch (_: PendingFriendRequestExistsException) {
        respondError(HttpStatusCode.Conflict, "CONFLICT", "A friend request is already pending between these users")
    } catch (_: DatabaseUnavailableException) {
        respondError(HttpStatusCode.ServiceUnavailable, "SERVICE_UNAVAILABLE", "Authentication storage is unavailable")
    } catch (_: SQLException) {
        respondError(HttpStatusCode.ServiceUnavailable, "SERVICE_UNAVAILABLE", "Authentication storage is unavailable")
    }
}

private suspend inline fun ApplicationCall.respondAuthNoContent(crossinline action: suspend () -> Unit) {
    try {
        withContext(Dispatchers.IO) { action() }
        respond(HttpStatusCode.NoContent)
    } catch (exception: AuthValidationException) {
        respondError(HttpStatusCode.BadRequest, "VALIDATION_ERROR", exception.message ?: "Request is invalid")
    } catch (exception: AuthConflictException) {
        respondError(HttpStatusCode.Conflict, "CONFLICT", exception.message ?: "Request conflicts with existing data")
    } catch (_: UserNotFoundException) {
        respondError(HttpStatusCode.NotFound, "NOT_FOUND", "User was not found")
    } catch (_: FriendRequestNotFoundException) {
        respondError(HttpStatusCode.NotFound, "NOT_FOUND", "Friend request was not found")
    } catch (_: DatabaseUnavailableException) {
        respondError(HttpStatusCode.ServiceUnavailable, "SERVICE_UNAVAILABLE", "Authentication storage is unavailable")
    } catch (_: SQLException) {
        respondError(HttpStatusCode.ServiceUnavailable, "SERVICE_UNAVAILABLE", "Authentication storage is unavailable")
    }
}

private suspend fun ApplicationCall.respondError(status: HttpStatusCode, code: String, message: String) {
    respond(status, ApiErrorResponse(ApiErrorDetail(code = code, message = message)))
}

private const val MAX_AVATAR_BYTES = 5 * 1024 * 1024
private val AVATAR_FILE_PATTERN = Regex("""^avatar-\d+-\d+\.(jpg|png|webp)$""")

internal fun avatarStorageDirectory(): Path {
    val configured = System.getenv("AVATAR_STORAGE_DIR")?.takeIf { it.isNotBlank() }
    return Path.of(configured ?: "storage/avatars")
}

private fun detectAvatarExtension(bytes: ByteArray): String? {
    if (bytes.size >= 8 &&
        bytes[0] == 0x89.toByte() &&
        bytes[1] == 0x50.toByte() &&
        bytes[2] == 0x4E.toByte() &&
        bytes[3] == 0x47.toByte() &&
        bytes[4] == 0x0D.toByte() &&
        bytes[5] == 0x0A.toByte() &&
        bytes[6] == 0x1A.toByte() &&
        bytes[7] == 0x0A.toByte()
    ) {
        return "png"
    }
    if (bytes.size >= 3 &&
        bytes[0] == 0xFF.toByte() &&
        bytes[1] == 0xD8.toByte() &&
        bytes[2] == 0xFF.toByte()
    ) {
        return "jpg"
    }
    if (bytes.size >= 12 &&
        String(bytes, 0, 4, Charsets.US_ASCII) == "RIFF" &&
        String(bytes, 8, 4, Charsets.US_ASCII) == "WEBP"
    ) {
        return "webp"
    }
    return null
}

private suspend fun readBoundedBytes(channel: ByteReadChannel, maxBytes: Int): ByteArray? {
    val buffer = ByteArray(8192)
    val output = ByteArrayOutputStream()
    var total = 0
    while (true) {
        val read = channel.readAvailable(buffer, 0, buffer.size)
        if (read == -1) break
        total += read
        if (total > maxBytes) return null
        output.write(buffer, 0, read)
    }
    return output.toByteArray()
}

@Serializable
internal data class FriendRequestEvent(
    val requestId: String,
    val senderId: Long,
    val recipientId: Long,
    val actorUserId: Long,
    val status: FriendRequestStatus,
    val createdAt: String,
    val eventId: String
)

private suspend fun ChatSessionRegistry.publishFriendRequest(request: FriendRequestView, actor: Long) {
    val event = FriendRequestEvent(request.id, request.sender.id, request.recipient.id, actor,
        request.status, request.createdAt, "friend-request:${request.id}:${request.status}")
    try {
        broadcastToUsers(setOf(request.sender.id, request.recipient.id),
            if (request.status == FriendRequestStatus.PENDING) "friend_request.created" else "friend_request.updated",
            null, event)
    } catch (exception: CancellationException) {
        throw exception
    } catch (exception: Exception) {
        org.slf4j.LoggerFactory.getLogger("FriendRequests").warn("Friend request event delivery failed", exception)
    }
}
