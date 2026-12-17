package vn.edu.hcmute.androidchat.backend.auth

import com.auth0.jwt.JWT
import com.auth0.jwt.algorithms.Algorithm
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.mindrot.jbcrypt.BCrypt
import vn.edu.hcmute.androidchat.backend.common.AppConfig
import java.security.MessageDigest
import java.security.SecureRandom
import java.sql.SQLException
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.util.Base64
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlinx.serialization.json.jsonObject

internal class AuthService(
    private val repository: AuthRepository,
    private val config: AppConfig,
    private val clock: Clock = Clock.systemUTC(),
    private val secureRandom: SecureRandom = SecureRandom(),
    private val recoveryMailer: PasswordRecoveryMailer = ResendPasswordRecoveryMailer(config)
) {
    val privacy = UserPrivacyService(repository,config,clock)
    private val phoneLookupRequests = mutableMapOf<Long, ArrayDeque<Instant>>()
    private val recoveryRequests = mutableMapOf<String, ArrayDeque<Instant>>()

    fun changePassword(userId: Long, request: ChangePasswordRequest) {
        validateNewPassword(request.newPassword)
        val user = currentUser(userId)
        if (!verifyPassword(userId, request.currentPassword)) throw WrongCurrentPasswordException()
        if (!repository.replacePassword(userId, user.passwordHash,
                BCrypt.hashpw(request.newPassword, BCrypt.gensalt(BCRYPT_COST)), clock.instant())) {
            throw WrongCurrentPasswordException()
        }
    }

    fun forgotPassword(request: ForgotPasswordRequest, clientKey: String): PasswordRecoveryResponse {
        val email = request.email.trim().lowercase(Locale.ROOT)
        if (!AuthValidation.isValidEmail(email)) throw AuthValidationException("Email address is invalid")
        recoveryMailer.requireConfigured()
        val now = clock.instant()
        synchronized(recoveryRequests) {
            recoveryRequests.entries.removeIf { (_, q) -> q.isEmpty() || q.last() <= now.minusSeconds(900) }
            for ((key, limit) in listOf("email:$email" to 3, "client:$clientKey" to 20)) {
                val q = recoveryRequests.getOrPut(key) { ArrayDeque() }
                while(q.isNotEmpty() && q.first() <= now.minusSeconds(900)) q.removeFirst()
                if(q.size >= limit) throw AuthRateLimitException()
            }
            recoveryRequests.getValue("email:$email").addLast(now)
            recoveryRequests.getValue("client:$clientKey").addLast(now)
        }
        val id = UUID.randomUUID()
        val user = repository.findUserByEmail(email)
        if (user != null) {
            val code = secureRandom.nextInt(1_000_000).toString().padStart(6, '0')
            repository.savePasswordRecovery(id,user.id,recoveryHash(id,code),now.plusSeconds(600),now)
            recoveryMailer.send(user.email, code)
        }
        // Same successful response for unknown addresses; codes never leave through the API.
        return PasswordRecoveryResponse(id.toString())
    }

    fun resetPassword(request: ResetPasswordRequest, clientKey: String = "internal"): Long {
        validateNewPassword(request.newPassword)
        val id = runCatching { UUID.fromString(request.recoveryId) }.getOrNull() ?: throw InvalidRecoveryCodeException()
        if (request.code.length != 6 || request.code.any { it !in '0'..'9' }) throw InvalidRecoveryCodeException()
        val now = clock.instant()
        synchronized(recoveryRequests) {
            recoveryRequests.entries.removeIf { (_, q) -> q.isEmpty() || q.last() <= now.minusSeconds(900) }
            val attempts = recoveryRequests.getOrPut("reset:$clientKey") { ArrayDeque() }
            while (attempts.isNotEmpty() && attempts.first() <= now.minusSeconds(900)) attempts.removeFirst()
            if (attempts.size >= 20) throw AuthRateLimitException()
            attempts.addLast(now)
        }
        return repository.resetPassword(id, recoveryHash(id,request.code),
                BCrypt.hashpw(request.newPassword, BCrypt.gensalt(BCRYPT_COST)),now) ?: throw InvalidRecoveryCodeException()
    }

    private fun recoveryHash(id: UUID, code: String): String {
        val mac = javax.crypto.Mac.getInstance("HmacSHA256")
        mac.init(javax.crypto.spec.SecretKeySpec(config.jwtSecret.toByteArray(Charsets.UTF_8), "HmacSHA256"))
        return mac.doFinal("password-recovery:$id:$code".toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
    }

    private fun validateNewPassword(password: String) {
        if (!AuthValidation.isValidPassword(password)) throw AuthValidationException("Password must be 10–72 UTF-8 bytes")
    }

    fun register(request: RegisterRequest): AuthTokenResponse {
        val email = request.email.trim().lowercase(Locale.ROOT)
        val displayName = request.displayName.trim()
        val username = (request.username ?: email.substringBefore('@'))
            .trim()
            .lowercase(Locale.ROOT)

        validateRegistration(email, request.password, displayName, username)

        val now = clock.instant()
        val user = try {
            repository.createUser(
                email = email,
                username = username,
                displayName = displayName,
                passwordHash = BCrypt.hashpw(request.password, BCrypt.gensalt(BCRYPT_COST)),
                now = now
            )
        } catch (_: DuplicateUserException) {
            throw AuthConflictException("An account already exists for this email or username")
        } catch (exception: SQLException) {
            if (exception.sqlState == "23505") {
                throw AuthConflictException("An account already exists for this email or username")
            }
            throw exception
        }

        return createSession(user, request.deviceName, request.clientPlatform, now)
    }

    fun login(request: LoginRequest): AuthTokenResponse {
        val email = request.email.trim().lowercase(Locale.ROOT)
        if (!AuthValidation.isValidEmail(email) || request.password.isBlank()) {
            throw InvalidCredentialsException()
        }

        val user = repository.findUserByEmail(email) ?: throw InvalidCredentialsException()
        if (!runCatching { BCrypt.checkpw(request.password, user.passwordHash) }.getOrDefault(false)) {
            throw InvalidCredentialsException()
        }
        return createSession(user, request.deviceName, request.clientPlatform, clock.instant())
    }

    private val passwordChecks = mutableMapOf<Long, ArrayDeque<Instant>>()

    /** Re-authenticate the active owner without creating a session or changing profile data. */
    fun verifyPassword(userId:Long,password:String):Boolean {
        val now=clock.instant()
        synchronized(passwordChecks) {
            passwordChecks.entries.removeAll { (_,q) -> q.isEmpty() || q.last() <= now.minusSeconds(300) }
            val q=passwordChecks.getOrPut(userId){ArrayDeque()}
            while(q.isNotEmpty() && q.first()<=now.minusSeconds(300))q.removeFirst()
            if(q.size>=5)throw AuthRateLimitException()
            q.addLast(now)
        }
        val user=currentUser(userId)
        if(password.isBlank() || password.length>256)return false
        return runCatching {BCrypt.checkpw(password,user.passwordHash)}.getOrDefault(false)
    }

    fun refresh(refreshToken: String): AuthTokenResponse {
        if (refreshToken.length !in 32..256) throw InvalidRefreshTokenException()
        val now = clock.instant()
        val newRefreshToken = newOpaqueToken()
        val accessExpiresAt = now.plus(ACCESS_TOKEN_LIFETIME)
        val refreshExpiresAt = now.plus(REFRESH_TOKEN_LIFETIME)
        val session = repository.rotateSession(
            oldHash = sha256(refreshToken),
            newHash = sha256(newRefreshToken),
            accessExpiresAt = accessExpiresAt,
            refreshExpiresAt = refreshExpiresAt,
            now = now
        ) ?: throw InvalidRefreshTokenException()

        val user = repository.findUserById(session.userId) ?: throw InvalidRefreshTokenException()
        return tokenResponse(user, session.id, newRefreshToken, accessExpiresAt, refreshExpiresAt, now)
    }

    fun logout(refreshToken: String, userId: Long, sessionId: UUID): Boolean {
        if (refreshToken.length !in 32..256) return false
        return repository.revokeSession(sessionId, sha256(refreshToken), userId, clock.instant())
    }

    fun otherUserProfile(ownerId: Long, viewerId: Long): OtherUserProfile {
        val fields = personalInformation(ownerId,viewerId)
        val allowMessage = ownerId == viewerId || privacy.canMessage(viewerId, ownerId)
        return OtherUserProfile(currentUser(ownerId).toPublicUser(), fields, canMessage = allowMessage)
    }
    fun personalInformation(ownerId: Long, viewerId: Long): PersonalInformation {
        currentUser(ownerId)
        if (ownerId != viewerId && repository.isBlockedBetween(ownerId,viewerId)) throw UserNotFoundException()
        return repository.readPersonalInformation(ownerId).visibleTo(ownerId==viewerId,
            ownerId != viewerId && repository.areFriends(ownerId,viewerId))
    }
    fun patchPersonalField(ownerId:Long,key:String,field:PersonalField):PersonalInformation {
        currentUser(ownerId)
        val json=personalJson.encodeToJsonElement(PersonalInformation.serializer(),PersonalInformation()).jsonObject
        if(key !in json.keys)throw AuthValidationException("Unknown profile field")
        val checked=personalJson.decodeFromJsonElement(PersonalInformation.serializer(),kotlinx.serialization.json.JsonObject(json+(key to personalJson.encodeToJsonElement(PersonalField.serializer(),field)))).validated()
        val validated=personalJson.encodeToJsonElement(PersonalInformation.serializer(),checked).jsonObject.getValue(key)
        return repository.patchPersonalField(ownerId,key,personalJson.decodeFromJsonElement(PersonalField.serializer(),validated))
    }
    fun avatarHistory(owner:Long)=AvatarHistory(repository.avatarHistory(owner))
    fun savePersonalInformation(ownerId: Long, request: PersonalInformation): PersonalInformation {
        currentUser(ownerId)
        val validated = request.validated()
        repository.writePersonalInformation(ownerId,validated)
        return validated
    }

    fun currentUser(userId: Long): AuthUser =
        repository.findUserById(userId) ?: throw UserNotFoundException()

    fun updateProfile(userId: Long, request: UpdateProfileRequest): AuthUser {
        val displayName = request.displayName?.trim()
        val bio = request.bio
        val avatarUrl = request.avatarUrl?.trim()
        if (displayName != null && displayName.length !in 1..80) {
            throw AuthValidationException("Display name must contain between 1 and 80 characters")
        }
        if (bio != null && bio.length > 160) {
            throw AuthValidationException("Bio must not exceed 160 characters")
        }
        if (avatarUrl != null && avatarUrl.length > 512) {
            throw AuthValidationException("Avatar URL must not exceed 512 characters")
        }
        if (request.displayName == null && request.bio == null && request.avatarUrl == null) {
            throw AuthValidationException("At least one profile field must be provided")
        }
        if(avatarUrl!=null && avatarUrl.isNotBlank()) {
            val owned=avatarUrl.startsWith("/users/avatars/avatar-$userId-") && java.nio.file.Files.isRegularFile(avatarStorageDirectory().resolve(avatarUrl.substringAfterLast('/')))
            if(!owned && avatarUrl !in repository.avatarHistory(userId))throw AuthValidationException("Avatar does not belong to this account")
        }
        return repository.updateProfile(userId, displayName, bio, avatarUrl, clock.instant())
            ?: throw UserNotFoundException()
    }

    fun searchUsers(query: String, cursor: String?, limit: Int, currentUserId: Long) = run {
        val normalizedQuery = query.trim()
        if (normalizedQuery.length !in 2..80) {
            throw AuthValidationException("Search query must contain between 2 and 80 characters")
        }
        if (limit !in 1..100) throw AuthValidationException("Limit must be between 1 and 100")
        val afterId = cursor?.let(::decodeCursor)
        val users = repository.searchUsers(normalizedQuery, afterId, currentUserId, limit)
        val page=users.toSearchPage(limit)
        page.copy(items=page.items.map {it.copy(discoveryToken=privacy.issueDiscovery(currentUserId,it.id,DiscoverySource.SEARCH))})
    }

    fun findByPhone(rawPhone: String, requesterUserId: Long): AuthUser {
        enforcePhoneLookupRateLimit(requesterUserId)
        val normalizedPhone = AuthValidation.normalizeE164(rawPhone)
            ?: throw AuthValidationException("Phone number must use E.164 format")
        return repository.findDiscoverableUserByPhone(normalizedPhone, requesterUserId)
            ?: throw UserNotFoundException()
    }

    fun normalizePhone(rawPhone: String): String = AuthValidation.normalizeE164(rawPhone)
        ?: throw AuthValidationException("Phone number must use E.164 format")

    fun updateVerifiedPhone(userId: Long, rawPhone: String): PhoneDiscoverySettings {
        val phone = normalizePhone(rawPhone)
        if (repository.findUserById(userId) == null) throw UserNotFoundException()
        val updated = try {
            repository.updateVerifiedPhone(userId, phone, clock.instant())
        } catch (exception: SQLException) {
            if (exception.sqlState == "23505") throw AuthConflictException("This phone number is already in use")
            throw exception
        } ?: throw UserNotFoundException()
        return PhoneDiscoverySettings(phoneVerified = updated.phoneVerifiedAt != null, discoverable = updated.phoneDiscoverable)
    }

    fun checkPhoneAvailable(userId: Long, phone: String) {
        if (repository.isPhoneUsedByAnother(userId, normalizePhone(phone)))
            throw AuthConflictException("This phone number is already in use")
    }

    private fun enforcePhoneLookupRateLimit(userId: Long) {
        synchronized(phoneLookupRequests) {
            val now = clock.instant()
            val requests = phoneLookupRequests.getOrPut(userId) { ArrayDeque() }
            while (requests.isNotEmpty() && requests.first() <= now.minus(Duration.ofMinutes(1))) requests.removeFirst()
            if (requests.size >= PHONE_LOOKUP_REQUESTS_PER_MINUTE) throw AuthRateLimitException()
            requests.addLast(now)
        }
    }

    fun phoneDiscoverySettings(userId: Long): PhoneDiscoverySettings {
        val user = repository.findUserById(userId) ?: throw UserNotFoundException()
        return PhoneDiscoverySettings(
            phoneVerified = user.phoneVerifiedAt != null,
            discoverable = user.phoneDiscoverable
        )
    }

    fun isBlockedBetween(firstUserId: Long, secondUserId: Long): Boolean =
        repository.isBlockedBetween(firstUserId, secondUserId)

    fun updatePhoneDiscovery(userId: Long, request: UpdatePhoneDiscoveryRequest): PhoneDiscoverySettings {
        val discoverable = request.discoverable
            ?: throw AuthValidationException("discoverable must be provided")
        val current = repository.findUserById(userId) ?: throw UserNotFoundException()
        if (discoverable && (current.normalizedPhone == null || current.phoneVerifiedAt == null)) {
            throw AuthConflictException("A verified phone number is required to enable discovery")
        }
        val updated = repository.updatePhoneDiscovery(userId, discoverable, clock.instant())
            ?: throw AuthConflictException("A verified phone number is required to enable discovery")
        return PhoneDiscoverySettings(
            phoneVerified = updated.phoneVerifiedAt != null,
            discoverable = updated.phoneDiscoverable
        )
    }

    fun createFriendRequest(senderUserId: Long, request: CreateFriendRequestRequest): FriendRequestView {
        val recipientUserId = request.targetUserId
            ?: throw AuthValidationException("targetUserId must be provided")
        if (recipientUserId <= 0L) throw AuthValidationException("targetUserId must be positive")
        if (recipientUserId == senderUserId) throw AuthValidationException("Users cannot send friend requests to themselves")
        val recipient = repository.findUserById(recipientUserId) ?: throw UserNotFoundException()
        if (repository.isBlockedBetween(senderUserId, recipient.id)) throw UserBlockedException()
        privacy.verifyFriendSource(senderUserId,recipient.id,request.source,request.discoveryToken)

        val created = try {
            repository.createFriendRequest(senderUserId, recipient.id, clock.instant())
        } catch (_: AlreadyFriendsException) {
            throw AuthConflictException("Users are already friends")
        } catch (_: PendingFriendRequestExistsException) {
            throw AuthConflictException("A friend request is already pending between these users")
        } catch (exception: SQLException) {
            if (exception.sqlState == "23505") {
                throw AuthConflictException("A friend request is already pending between these users")
            }
            throw exception
        }
        return friendRequestView(created)
    }

    fun listFriendRequests(userId: Long, direction: String): FriendRequestsResponse {
        val incoming = when (direction) {
            "incoming" -> true
            "outgoing" -> false
            else -> throw AuthValidationException("direction must be incoming or outgoing")
        }
        return FriendRequestsResponse(
            items = repository.listFriendRequests(userId, incoming).map(::friendRequestView)
        )
    }

    fun acceptFriendRequest(requestId: Long, recipientUserId: Long): FriendRequestView =
        transitionFriendRequest(requestId, recipientUserId, FriendRequestAction.ACCEPT)

    fun rejectFriendRequest(requestId: Long, recipientUserId: Long): FriendRequestView =
        transitionFriendRequest(requestId, recipientUserId, FriendRequestAction.REJECT)

    fun cancelFriendRequest(requestId: Long, senderUserId: Long): FriendRequestView =
        transitionFriendRequest(requestId, senderUserId, FriendRequestAction.CANCEL)

    fun listFriends(userId: Long): FriendsResponse = FriendsResponse(
        items = repository.listFriends(userId).map { it.toPublicUser() }
    )

    fun removeFriend(userId: Long, peerUserId: Long) {
        validateUserPair(userId, peerUserId)
        if (!repository.removeFriend(userId, peerUserId)) throw UserNotFoundException()
    }

    fun blockUser(blockerUserId: Long, blockedUserId: Long) {
        validateUserPair(blockerUserId, blockedUserId)
        repository.findUserById(blockedUserId) ?: throw UserNotFoundException()
        repository.blockUser(blockerUserId, blockedUserId, clock.instant())
    }

    fun unblockUser(blockerUserId: Long, blockedUserId: Long) {
        validateUserPair(blockerUserId, blockedUserId)
        repository.findUserById(blockedUserId) ?: throw UserNotFoundException()
        repository.unblockUser(blockerUserId, blockedUserId)
    }

    fun listBlockedUsers(blockerUserId: Long): BlockedUsersResponse = BlockedUsersResponse(
        items = repository.listBlockedUsers(blockerUserId).map { it.toPublicUser() }
    )

    private fun validateUserPair(ownerUserId: Long, targetUserId: Long) {
        if (ownerUserId <= 0L || targetUserId <= 0L) {
            throw AuthValidationException("User IDs must be positive")
        }
        if (ownerUserId == targetUserId) {
            throw AuthValidationException("Users cannot block themselves")
        }
    }

    private fun transitionFriendRequest(
        requestId: Long,
        actorUserId: Long,
        action: FriendRequestAction
    ): FriendRequestView {
        if (requestId <= 0L) throw AuthValidationException("Friend request id must be positive")
        val updated = repository.transitionFriendRequest(requestId, actorUserId, action, clock.instant())
            ?: throw FriendRequestNotFoundException()
        return friendRequestView(updated)
    }

    private fun friendRequestView(request: FriendRequestRecord): FriendRequestView {
        val sender = repository.findUserById(request.senderUserId) ?: throw FriendRequestNotFoundException()
        val recipient = repository.findUserById(request.recipientUserId) ?: throw FriendRequestNotFoundException()
        return FriendRequestView(
            id = request.id.toString(),
            sender = sender.toPublicUser(),
            recipient = recipient.toPublicUser(),
            status = request.status,
            createdAt = request.createdAt.toString(),
            respondedAt = request.respondedAt?.toString()
        )
    }

    suspend fun isSessionActive(sessionId: UUID, userId: Long): Boolean = withContext(Dispatchers.IO) {
        repository.findActiveSession(sessionId, userId, clock.instant()) != null
    }

    private fun createSession(
        user: AuthUser,
        deviceName: String?,
        clientPlatform: String?,
        now: Instant
    ): AuthTokenResponse {
        val sessionId = UUID.randomUUID()
        val refreshToken = newOpaqueToken()
        val accessExpiresAt = now.plus(ACCESS_TOKEN_LIFETIME)
        val refreshExpiresAt = now.plus(REFRESH_TOKEN_LIFETIME)
        repository.createSession(
            AuthSession(
                id = sessionId,
                userId = user.id,
                refreshTokenHash = sha256(refreshToken),
                createdAt = now,
                accessTokenExpiresAt = accessExpiresAt,
                refreshTokenExpiresAt = refreshExpiresAt,
                deviceName = deviceName?.trim()?.takeIf(String::isNotEmpty)?.take(120),
                clientPlatform = clientPlatform?.trim()?.takeIf(String::isNotEmpty)?.take(32),
                lastUsedAt = now
            )
        )
        return tokenResponse(user, sessionId, refreshToken, accessExpiresAt, refreshExpiresAt, now)
    }

    private fun tokenResponse(
        user: AuthUser,
        sessionId: UUID,
        refreshToken: String,
        accessExpiresAt: Instant,
        refreshExpiresAt: Instant,
        now: Instant
    ) = AuthTokenResponse(
        user = user.toPublicUser(includeEmail = true, includePhone = true),
        sessionId = sessionId.toString(),
        accessToken = JWT.create()
            .withIssuer(config.jwtIssuer)
            .withAudience(config.jwtAudience)
            .withSubject(user.id.toString())
            .withClaim(SESSION_ID_CLAIM, sessionId.toString())
            .withIssuedAt(Date.from(now))
            .withExpiresAt(Date.from(accessExpiresAt))
            .sign(Algorithm.HMAC256(config.jwtSecret)),
        accessTokenExpiresAt = accessExpiresAt.toString(),
        refreshToken = refreshToken,
        refreshTokenExpiresAt = refreshExpiresAt.toString()
    )

    private fun newOpaqueToken(): String = ByteArray(REFRESH_TOKEN_BYTES).also(secureRandom::nextBytes)
        .let(Base64.getUrlEncoder().withoutPadding()::encodeToString)

    private fun decodeCursor(cursor: String): Long {
        val decoded = runCatching {
            Base64.getUrlDecoder().decode(cursor).toString(Charsets.UTF_8).toLong()
        }.getOrNull()
        if (decoded == null || decoded <= 0L) throw AuthValidationException("Cursor is invalid")
        return decoded
    }

    private fun validateRegistration(email: String, password: String, displayName: String, username: String) {
        if (!AuthValidation.isValidEmail(email)) throw AuthValidationException("Email address is invalid")
        if (!AuthValidation.isValidPassword(password)) {
            throw AuthValidationException("Password must be 10–72 UTF-8 bytes")
        }
        if (displayName.length !in 1..80) {
            throw AuthValidationException("Display name must contain between 1 and 80 characters")
        }
        if (!AuthValidation.isValidUsername(username)) {
            throw AuthValidationException("Username must be 3–24 letters, numbers, or underscores")
        }
    }

    private fun sha256(value: String): String = MessageDigest.getInstance("SHA-256")
        .digest(value.toByteArray(Charsets.UTF_8))
        .joinToString("") { byte -> "%02x".format(Locale.ROOT, byte) }

    private companion object {
        const val BCRYPT_COST = 12
        const val REFRESH_TOKEN_BYTES = 48
        const val SESSION_ID_CLAIM = "sid"
        const val PHONE_LOOKUP_REQUESTS_PER_MINUTE = 60
        val ACCESS_TOKEN_LIFETIME: Duration = Duration.ofMinutes(15)
        val REFRESH_TOKEN_LIFETIME: Duration = Duration.ofDays(30)
    }
}

internal object AuthValidation {
    private val emailPattern = Regex("^[^\\s@]{1,64}@[^\\s@.]+(?:\\.[^\\s@.]+)+$")
    private val usernamePattern = Regex("^[a-z0-9_]{3,24}$")
    private val e164Pattern = Regex("^\\+[1-9][0-9]{7,14}$")

    fun isValidEmail(email: String): Boolean = email.length <= 254 && emailPattern.matches(email)
    fun isValidPassword(password: String): Boolean =
        password.toByteArray(Charsets.UTF_8).size in 10..72
    fun isValidUsername(username: String): Boolean = usernamePattern.matches(username)

    fun normalizeE164(phone: String): String? {
        val normalized = phone.trim().replace(Regex("[\\s().-]"), "")
        return normalized.takeIf(e164Pattern::matches)
    }
}

internal open class AuthServiceException(message: String) : IllegalArgumentException(message)
internal class AuthValidationException(message: String) : AuthServiceException(message)
internal class AuthConflictException(message: String) : AuthServiceException(message)
internal class AuthRateLimitException : AuthServiceException("Too many phone lookup requests")
internal class InvalidCredentialsException : AuthServiceException("Email or password is incorrect")
internal class InvalidRefreshTokenException : AuthServiceException("Refresh token is invalid, expired, or revoked")
internal class UserNotFoundException : AuthServiceException("User was not found")
