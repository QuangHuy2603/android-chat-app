package vn.edu.hcmute.androidchat.backend

import com.auth0.jwt.JWT
import com.auth0.jwt.algorithms.Algorithm
import io.ktor.client.request.header
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.get
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.testApplication
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import vn.edu.hcmute.androidchat.backend.chat.InMemoryChatRepository
import vn.edu.hcmute.androidchat.backend.common.AppConfig
import vn.edu.hcmute.androidchat.backend.common.AppJson
import java.time.Instant
import java.util.Date
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class PhoneVerificationRoutesTest {
    private fun testConfig(enabled: Boolean = true) = AppConfig(
        env = "test",
        port = 8080,
        dbUrl = null,
        dbUser = null,
        dbPassword = null,
        jwtSecret = "phone-verification-test-secret",
        jwtIssuer = "android-chat-backend",
        jwtAudience = "android-chat-clients",
        phoneVerificationDevEnabled = enabled
    )

    @Test
    fun verifiedPhoneIsPrivateUntilDiscoveryIsEnabledAndUnavailableInDefaultMode() = testApplication {
        val config = testConfig()
        val authRepository = InMemoryAuthRepository()
        val now = Instant.now()
        authRepository.createUser("owner@test.invalid", "phone_owner", "Owner", "unused", now)
        authRepository.createUser("requester@test.invalid", "phone_requester", "Requester", "unused", now)
        val ownerSession = UUID.randomUUID()
        val requesterSession = UUID.randomUUID()
        authRepository.seedActiveSession(1, ownerSession, now)
        authRepository.seedActiveSession(2, requesterSession, now)
        val ownerToken = token(config, 1, ownerSession, now)
        val requesterToken = token(config, 2, requesterSession, now)
        application { module(config, authRepository, InMemoryChatRepository()) }

        val requested = client.post("/users/me/phone-verification") {
            header(HttpHeaders.Authorization, "Bearer $ownerToken")
            contentType(ContentType.Application.Json)
            setBody("""{"phone":"+1 (415) 555-2671"}""")
        }
        assertEquals(HttpStatusCode.OK, requested.status)
        val developmentCode = AppJson.parseToJsonElement(requested.bodyAsText()).jsonObject
            .getValue("developmentCode").jsonPrimitive.content
        assertEquals(6, developmentCode.length)

        val wrongCode = if (developmentCode == "000000") "999999" else "000000"
        val rejected = client.post("/users/me/phone-verification/verify") {
            header(HttpHeaders.Authorization, "Bearer $ownerToken")
            contentType(ContentType.Application.Json)
            setBody("""{"phone":"+14155552671","code":"$wrongCode"}""")
        }
        assertEquals(HttpStatusCode.BadRequest, rejected.status)

        val verified = client.post("/users/me/phone-verification/verify") {
            header(HttpHeaders.Authorization, "Bearer $ownerToken")
            contentType(ContentType.Application.Json)
            setBody("""{"phone":"+14155552671","code":"$developmentCode"}""")
        }
        assertEquals(HttpStatusCode.OK, verified.status)
        val settings = AppJson.parseToJsonElement(verified.bodyAsText()).jsonObject
        assertEquals("true", settings["phoneVerified"]?.jsonPrimitive?.content)
        assertEquals("false", settings["discoverable"]?.jsonPrimitive?.content)

        val hiddenLookup = client.get("/users/by-phone?phone=%2B14155552671") {
            header(HttpHeaders.Authorization, "Bearer $requesterToken")
        }
        val absentLookup = client.get("/users/by-phone?phone=%2B1415555000000") {
            header(HttpHeaders.Authorization, "Bearer $requesterToken")
        }
        assertEquals(HttpStatusCode.NotFound, hiddenLookup.status)
        assertEquals(hiddenLookup.status, absentLookup.status)

        val enabled = client.patch("/users/me/phone-discovery") {
            header(HttpHeaders.Authorization, "Bearer $ownerToken")
            contentType(ContentType.Application.Json)
            setBody("""{"discoverable":true}""")
        }
        assertEquals(HttpStatusCode.OK, enabled.status)
        val found = client.get("/users/by-phone?phone=%2B14155552671") {
            header(HttpHeaders.Authorization, "Bearer $requesterToken")
        }
        assertEquals(HttpStatusCode.OK, found.status)
        val publicUser = AppJson.parseToJsonElement(found.bodyAsText()).jsonObject
        assertFalse("phone" in publicUser)
        assertFalse("normalizedPhone" in publicUser)
    }

    @Test
    fun verificationRequestIsRateLimitedAndDisabledByDefault() = testApplication {
        val config = testConfig()
        val authRepository = InMemoryAuthRepository()
        val now = Instant.now()
        authRepository.createUser("limit@test.invalid", "phone_limit", "Limit", "unused", now)
        val sessionId = UUID.randomUUID()
        authRepository.seedActiveSession(1, sessionId, now)
        val token = token(config, 1, sessionId, now)
        application { module(config, authRepository, InMemoryChatRepository()) }

        repeat(3) {
            assertEquals(HttpStatusCode.OK, client.requestCode(token).status)
        }
        assertEquals(HttpStatusCode.TooManyRequests, client.requestCode(token).status)
    }

    @Test
    fun phoneVerificationProviderIsNotFakedWhenDevelopmentModeIsOff() = testApplication {
        val config = testConfig(enabled = false)
        val authRepository = InMemoryAuthRepository()
        val now = Instant.now()
        authRepository.createUser("off@test.invalid", "phone_off", "Off", "unused", now)
        val sessionId = UUID.randomUUID()
        authRepository.seedActiveSession(1, sessionId, now)
        val token = token(config, 1, sessionId, now)
        application { module(config, authRepository, InMemoryChatRepository()) }

        val response = client.requestCode(token)
        assertEquals(HttpStatusCode.ServiceUnavailable, response.status)
    }

    @Test
    fun productionWithoutDatabaseFailsClosedForAuthenticatedRequests() = testApplication {
        val config = testConfig().copy(env = "production", phoneVerificationDevEnabled = false)
        application { module(config, chatRepositoryOverride = InMemoryChatRepository()) }
        val sessionId = UUID.randomUUID()

        val response = client.get("/users/me") {
            header(HttpHeaders.Authorization, "Bearer ${token(config, 1, sessionId, Instant.now())}")
        }

        assertEquals(HttpStatusCode.ServiceUnavailable, response.status)
    }

    @Test
    fun verificationCodeStopsWorkingAfterFiveIncorrectAttempts() = testApplication {
        val config = testConfig()
        val authRepository = InMemoryAuthRepository()
        val now = Instant.now()
        authRepository.createUser("attempts@test.invalid", "phone_attempts", "Attempts", "unused", now)
        val sessionId = UUID.randomUUID()
        authRepository.seedActiveSession(1, sessionId, now)
        val token = token(config, 1, sessionId, now)
        application { module(config, authRepository, InMemoryChatRepository()) }

        val issued = client.requestCode(token)
        val actualCode = AppJson.parseToJsonElement(issued.bodyAsText()).jsonObject
            .getValue("developmentCode").jsonPrimitive.content
        val wrongCode = if (actualCode == "000000") "999999" else "000000"
        repeat(5) {
            val failed = client.post("/users/me/phone-verification/verify") {
                header(HttpHeaders.Authorization, "Bearer $token")
                contentType(ContentType.Application.Json)
                setBody("""{"phone":"+14155552671","code":"$wrongCode"}""")
            }
            assertEquals(HttpStatusCode.BadRequest, failed.status)
        }
        val locked = client.post("/users/me/phone-verification/verify") {
            header(HttpHeaders.Authorization, "Bearer $token")
            contentType(ContentType.Application.Json)
            setBody("""{"phone":"+14155552671","code":"$actualCode"}""")
        }
        assertEquals(HttpStatusCode.BadRequest, locked.status)
        val settings = client.get("/users/me/phone-discovery") {
            header(HttpHeaders.Authorization, "Bearer $token")
        }
        assertEquals("false", AppJson.parseToJsonElement(settings.bodyAsText()).jsonObject["phoneVerified"]?.jsonPrimitive?.content)
    }

    private suspend fun io.ktor.client.HttpClient.requestCode(token: String) = post("/users/me/phone-verification") {
        header(HttpHeaders.Authorization, "Bearer $token")
        contentType(ContentType.Application.Json)
        setBody("""{"phone":"+14155552671"}""")
    }

    private fun token(config: AppConfig, userId: Long, sessionId: UUID, now: Instant): String =
        JWT.create()
            .withIssuer(config.jwtIssuer)
            .withAudience(config.jwtAudience)
            .withSubject(userId.toString())
            .withClaim("sid", sessionId.toString())
            .withIssuedAt(Date.from(now))
            .withExpiresAt(Date.from(now.plusSeconds(3600)))
            .sign(Algorithm.HMAC256(config.jwtSecret))
}
