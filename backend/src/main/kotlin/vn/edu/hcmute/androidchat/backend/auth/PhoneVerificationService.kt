package vn.edu.hcmute.androidchat.backend.auth

import vn.edu.hcmute.androidchat.backend.common.AppConfig
import java.security.SecureRandom
import java.time.Clock
import java.time.Duration
import java.time.Instant

/** In-memory OTP adapter for development and automated tests only. Production requires an SMS provider. */
internal class PhoneVerificationService(
    private val authService: AuthService,
    private val config: AppConfig,
    private val clock: Clock = Clock.systemUTC(),
    private val random: SecureRandom = SecureRandom()
) {
    private data class Challenge(val phone: String, val code: String, val expiresAt: Instant, var attempts: Int = 0)

    private val challenges = mutableMapOf<Long, Challenge>()
    private val requestTimes = mutableMapOf<Long, ArrayDeque<Instant>>()

    @Synchronized
    fun request(userId: Long, rawPhone: String): PhoneVerificationRequestResponse {
        ensureEnabled()
        val phone = authService.normalizePhone(rawPhone)
        authService.currentUser(userId)
        authService.checkPhoneAvailable(userId, phone)
        val now = clock.instant()
        challenges.entries.removeIf { it.value.expiresAt <= now }
        requestTimes.entries.removeIf { (_, times) ->
            while (times.isNotEmpty() && times.first() <= now.minus(REQUEST_WINDOW)) times.removeFirst()
            times.isEmpty()
        }
        val requests = requestTimes.getOrPut(userId) { ArrayDeque() }
        while (requests.isNotEmpty() && requests.first() <= now.minus(REQUEST_WINDOW)) requests.removeFirst()
        if (requests.size >= MAX_REQUESTS_PER_WINDOW) throw PhoneVerificationRateLimitException()
        requests.addLast(now)

        val code = random.nextInt(1_000_000).toString().padStart(6, '0')
        challenges[userId] = Challenge(phone, code, now.plus(CHALLENGE_LIFETIME))
        return PhoneVerificationRequestResponse(
            verificationSent = !config.phoneVerificationDemoEnabled,
            developmentCode = code.takeIf { config.phoneVerificationDevEnabled && !config.phoneVerificationDemoEnabled },
            demoMode = config.phoneVerificationDemoEnabled
        )
    }

    @Synchronized
    fun verify(userId: Long, rawPhone: String, code: String): PhoneDiscoverySettings {
        ensureEnabled()
        val phone = authService.normalizePhone(rawPhone)
        val challenge = challenges[userId] ?: throw InvalidPhoneVerificationCodeException()
        val now = clock.instant()
        if (challenge.phone != phone || challenge.expiresAt <= now || challenge.attempts >= MAX_ATTEMPTS) {
            challenges.remove(userId)
            throw InvalidPhoneVerificationCodeException()
        }
        challenge.attempts += 1
        if (code.length != 6 || code.any { it !in '0'..'9' } ||
            (!config.phoneVerificationDemoEnabled && code != challenge.code)) {
            if (challenge.attempts >= MAX_ATTEMPTS) challenges.remove(userId)
            throw InvalidPhoneVerificationCodeException()
        }
        authService.checkPhoneAvailable(userId, phone)
        val result = authService.updateVerifiedPhone(userId, phone)
        challenges.remove(userId)
        return result
    }

    private fun ensureEnabled() {
        if (!config.phoneVerificationDevEnabled && !config.phoneVerificationDemoEnabled) throw PhoneVerificationUnavailableException()
    }

    private companion object {
        val CHALLENGE_LIFETIME: Duration = Duration.ofMinutes(5)
        val REQUEST_WINDOW: Duration = Duration.ofMinutes(15)
        const val MAX_REQUESTS_PER_WINDOW = 3
        const val MAX_ATTEMPTS = 5
    }
}

internal class PhoneVerificationUnavailableException : RuntimeException()
internal class PhoneVerificationRateLimitException : RuntimeException()
internal class InvalidPhoneVerificationCodeException : RuntimeException()
