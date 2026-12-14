package vn.edu.hcmute.androidchat.backend

import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import kotlin.test.*
import org.junit.Test
import vn.edu.hcmute.androidchat.backend.auth.*
import vn.edu.hcmute.androidchat.backend.common.AppConfig
import vn.edu.hcmute.androidchat.backend.common.AppJson
import io.ktor.server.testing.testApplication
import io.ktor.client.request.*
import io.ktor.client.statement.bodyAsText
import io.ktor.http.*

class PasswordSecurityTest {
    private val config = AppConfig("test",8080,null,null,null,"test-secret-with-enough-length-123456","issuer","audience")
    @Test fun passwordRoutesRevokeAccessAndRequireAuthentication() = testApplication {
        application { module(config, authRepositoryOverride = InMemoryAuthRepository()) }
        val register = client.post("/auth/register") {
            contentType(ContentType.Application.Json)
            setBody("""{"email":"route@example.invalid","password":"original-pass-123","displayName":"Test","username":"route"}""")
        }
        assertEquals(HttpStatusCode.Created, register.status)
        val tokens = AppJson.decodeFromString<AuthTokenResponse>(register.bodyAsText())
        val body = """{"currentPassword":"original-pass-123","newPassword":"replacement-123"}"""
        assertEquals(HttpStatusCode.Unauthorized, client.post("/auth/change-password") {
            contentType(ContentType.Application.Json); setBody(body)
        }.status)
        assertEquals(HttpStatusCode.BadRequest, client.post("/auth/change-password") {
            bearerAuth(tokens.accessToken); contentType(ContentType.Application.Json)
            setBody("""{"currentPassword":"wrong","newPassword":"replacement-123"}""")
        }.status)
        assertEquals(HttpStatusCode.OK, client.post("/auth/change-password") {
            bearerAuth(tokens.accessToken); contentType(ContentType.Application.Json); setBody(body)
        }.status)
        assertEquals(HttpStatusCode.Unauthorized, client.get("/users/me") { bearerAuth(tokens.accessToken) }.status)
        assertEquals(HttpStatusCode.ServiceUnavailable, client.post("/auth/forgot-password") {
            contentType(ContentType.Application.Json); setBody("""{"email":"route@example.invalid"}""")
        }.status)
    }

    @Test fun resetRequestsAreBoundedBeforeHashingPasswords() {
        val auth = AuthService(InMemoryAuthRepository(),config)
        val request = ResetPasswordRequest(java.util.UUID.randomUUID().toString(),"123456","replacement-123")
        repeat(20) { assertFailsWith<InvalidRecoveryCodeException> { auth.resetPassword(request,"client") } }
        assertFailsWith<AuthRateLimitException> { auth.resetPassword(request,"client") }
    }
    private class Mailer : PasswordRecoveryMailer {
        var deliveries=0
        var code=""
        override fun requireConfigured() { }
        override fun send(email: String,code: String) { deliveries++; this.code=code }
    }
    private class TestClock(var now: Instant = Instant.parse("2026-12-13T00:00:00Z")) : Clock() {
        override fun instant()=now
        override fun getZone()=ZoneId.of("UTC")
        override fun withZone(zone: ZoneId)=this
    }
    @Test fun changeRequiresOldPasswordAndRevokesAllSessions() {
        val repo=InMemoryAuthRepository();val auth=AuthService(repo,config)
        val first=auth.register(RegisterRequest("pass@example.com","original-pass-123","Peer","peer"))
        val second=auth.login(LoginRequest("pass@example.com","original-pass-123"))
        assertFailsWith<WrongCurrentPasswordException> { auth.changePassword(first.user.id,ChangePasswordRequest("wrong","replacement-123")) }
        assertNotNull(auth.refresh(first.refreshToken))
        auth.changePassword(first.user.id,ChangePasswordRequest("original-pass-123","replacement-123"))
        assertFailsWith<InvalidRefreshTokenException> { auth.refresh(second.refreshToken) }
        assertFailsWith<InvalidCredentialsException> { auth.login(LoginRequest("pass@example.com","original-pass-123")) }
        assertNotNull(auth.login(LoginRequest("pass@example.com","replacement-123")))
    }
    @Test fun recoveryCodeIsSingleUseAndReissueInvalidatesPreviousCode() {
        val mail=Mailer();val repo=InMemoryAuthRepository();val auth=AuthService(repo,config,recoveryMailer=mail)
        val user=auth.register(RegisterRequest("recover@example.com","original-pass-123","Peer","peer"))
        val old=auth.forgotPassword(ForgotPasswordRequest("recover@example.com"),"client")
        val oldCode=mail.code
        val current=auth.forgotPassword(ForgotPasswordRequest("recover@example.com"),"client")
        assertFailsWith<InvalidRecoveryCodeException> { auth.resetPassword(ResetPasswordRequest(old.recoveryId,oldCode,"replacement-123")) }
        auth.resetPassword(ResetPasswordRequest(current.recoveryId,mail.code,"replacement-123"))
        assertFailsWith<InvalidRecoveryCodeException> { auth.resetPassword(ResetPasswordRequest(current.recoveryId,mail.code,"another-pass-123")) }
        assertFailsWith<InvalidRefreshTokenException> { auth.refresh(user.refreshToken) }
        assertNotNull(auth.login(LoginRequest("recover@example.com","replacement-123")))
    }
    @Test fun wrongCodeLocksAfterFiveAttemptsAndExpiresAfterTenMinutes() {
        val mail=Mailer();val clock=TestClock();val auth=AuthService(InMemoryAuthRepository(),config,clock,recoveryMailer=mail)
        auth.register(RegisterRequest("recover@example.com","original-pass-123","Peer","peer"))
        val id=auth.forgotPassword(ForgotPasswordRequest("recover@example.com"),"client").recoveryId
        val wrong=if(mail.code=="000000") "111111" else "000000"
        repeat(5) { assertFailsWith<InvalidRecoveryCodeException> { auth.resetPassword(ResetPasswordRequest(id,wrong,"replacement-123")) } }
        assertFailsWith<InvalidRecoveryCodeException> { auth.resetPassword(ResetPasswordRequest(id,mail.code,"replacement-123")) }
        val fresh=auth.forgotPassword(ForgotPasswordRequest("recover@example.com"),"client").recoveryId
        clock.now=clock.now.plusSeconds(601)
        assertFailsWith<InvalidRecoveryCodeException> { auth.resetPassword(ResetPasswordRequest(fresh,mail.code,"replacement-123")) }
    }
    @Test fun unknownEmailHasSameResponseAndRequestsAreRateLimited() {
        val mail=Mailer();val auth=AuthService(InMemoryAuthRepository(),config,recoveryMailer=mail)
        repeat(3) { assertEquals(600,auth.forgotPassword(ForgotPasswordRequest("unknown@example.com"),"client").expiresInSeconds) }
        assertEquals(0,mail.deliveries)
        assertFailsWith<AuthRateLimitException> { auth.forgotPassword(ForgotPasswordRequest("unknown@example.com"),"client") }
    }
}
