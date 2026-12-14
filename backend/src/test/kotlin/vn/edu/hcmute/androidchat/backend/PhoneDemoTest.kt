package vn.edu.hcmute.androidchat.backend

import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlin.test.*
import vn.edu.hcmute.androidchat.backend.auth.*
import vn.edu.hcmute.androidchat.backend.common.AppConfig

class PhoneDemoTest {
    private val config = AppConfig("test", 8080, null, null, null, "phone-demo-tests", "issuer", "audience",
        phoneVerificationDemoEnabled = true)
    private val instant = Instant.parse("2026-12-12T10:00:00Z")

    private fun repository() = InMemoryAuthRepository().apply {
        createUser("a@test.invalid", "demo_a", "A", "unused", instant)
        createUser("b@test.invalid", "demo_b", "B", "unused", instant)
    }

    @Test fun demoCannotBeEnabledInProductionFromConstructorOrEnvironment() {
        assertFailsWith<IllegalArgumentException> { config.copy(env = "prod") }
        assertFailsWith<IllegalArgumentException> {
            AppConfig.fromEnv(mapOf("APP_ENV" to "production", "JWT_SECRET" to "unit-test-only",
                "PHONE_VERIFICATION_DEMO_ENABLED" to "true")::get)
        }
        assertTrue(config.copy(env = "dev").phoneVerificationDemoEnabled)
        assertFalse(config.copy(env = "production", phoneVerificationDemoEnabled = false).phoneVerificationDemoEnabled)
    }

    @Test fun demoAcceptsAnySixDigitsAndNeverEnablesDiscoveryAutomatically() {
        val repo = repository()
        val auth = AuthService(repo, config)
        val service = PhoneVerificationService(auth, config)
        listOf("000000", "123456", "999999").forEach { code ->
            val challenge = service.request(1, "+84912345678")
            assertTrue(challenge.demoMode)
            assertFalse(challenge.verificationSent)
            assertNull(challenge.developmentCode)
            val result = service.verify(1, "+84912345678", code)
            assertTrue(result.phoneVerified)
            assertFalse(result.discoverable)
        }
    }

    @Test fun challengeAndFormatAreStillRequiredAndAChallengeCannotBeReplayed() {
        val service = PhoneVerificationService(AuthService(repository(), config), config)
        assertFailsWith<InvalidPhoneVerificationCodeException> { service.verify(1, "+84912345678", "123456") }
        service.request(1, "+84912345678")
        assertFailsWith<InvalidPhoneVerificationCodeException> { service.verify(1, "+84912345678", "abcdef") }
        assertFailsWith<InvalidPhoneVerificationCodeException> { service.verify(1, "+84912345678", "12345") }
        assertFailsWith<InvalidPhoneVerificationCodeException> { service.verify(2, "+84912345678", "123456") }
        service.verify(1, "+84912345678", "123456")
        assertFailsWith<InvalidPhoneVerificationCodeException> { service.verify(1, "+84912345678", "654321") }
    }

    @Test fun duplicatePhoneIsRejectedAtRequestAndAgainAtConfirmation() {
        val repo = repository()
        val service = PhoneVerificationService(AuthService(repo, config), config)
        service.request(1, "+84912345678")
        service.request(2, "+84912345678")
        service.verify(1, "+84912345678", "000000")
        assertFailsWith<AuthConflictException> { service.verify(2, "+84912345678", "999999") }
        assertFailsWith<AuthConflictException> { service.request(2, "+84912345678") }
        assertNull(repo.findUserById(2)!!.normalizedPhone)
    }

    @Test fun demoMustBeExplicitAndChangingPhoneOrExpiredChallengeIsRejected() {
        val repo = repository()
        val off = config.copy(phoneVerificationDemoEnabled = false)
        assertFailsWith<PhoneVerificationUnavailableException> {
            PhoneVerificationService(AuthService(repo, off), off).request(1, "+84912345678")
        }
        var now = instant
        val clock = object : Clock() {
            override fun getZone() = ZoneOffset.UTC
            override fun withZone(zone: java.time.ZoneId) = this
            override fun instant() = now
        }
        val service = PhoneVerificationService(AuthService(repo, config, clock), config, clock)
        service.request(1, "+84912345678")
        assertFailsWith<InvalidPhoneVerificationCodeException> { service.verify(1, "+84912345679", "123456") }
        service.request(1, "+84912345678")
        now = now.plusSeconds(301)
        assertFailsWith<InvalidPhoneVerificationCodeException> { service.verify(1, "+84912345678", "123456") }
    }
}

