package vn.edu.hcmute.androidchat.backend.common

import com.auth0.jwt.JWT
import com.auth0.jwt.JWTVerifier
import com.auth0.jwt.algorithms.Algorithm
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.auth.Authentication
import io.ktor.server.auth.jwt.JWTPrincipal
import io.ktor.server.auth.jwt.jwt
import io.ktor.server.response.respond
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID

const val AUTH_JWT_NAME = "auth-jwt"

/** Builds a JWT verifier aligned with [AppConfig]. */
fun buildJwtVerifier(config: AppConfig): JWTVerifier =
    JWT.require(Algorithm.HMAC256(config.jwtSecret))
        .withIssuer(config.jwtIssuer)
        .withAudience(config.jwtAudience)
        .build()

/**
 * Installs JWT authentication. When PostgreSQL is configured, each protected request checks that
 * the JWT's session ID is active; development/test mode without a database retains signature-only auth.
 */
fun Application.configureJwtAuth(config: AppConfig, isSessionActive: (UUID) -> Boolean = { false }) {
    val verifier = buildJwtVerifier(config)

    install(Authentication) {
        jwt(AUTH_JWT_NAME) {
            realm = config.jwtRealm
            verifier(verifier)
            validate { credential ->
                val userId = credential.payload.subject?.toLongOrNull()
                if (userId == null || userId <= 0L) return@validate null

                if (config.dbUrl != null) {
                    val sessionId = credential.payload.getClaim("sid").asString()
                        ?.let { runCatching { UUID.fromString(it) }.getOrNull() }
                        ?: return@validate null
                    val active = withContext(Dispatchers.IO) { isSessionActive(sessionId) }
                    if (!active) return@validate null
                }

                JWTPrincipal(credential.payload)
            }
            challenge { _, _ ->
                call.respond(
                    HttpStatusCode.Unauthorized,
                    ApiErrorResponse(
                        error = ApiErrorDetail(
                            code = "UNAUTHORIZED",
                            message = "Missing or invalid access token"
                        )
                    )
                )
            }
        }
    }
}

/** Extracts authenticated numeric user ID from the verified JWT subject claim. */
fun JWTPrincipal.authenticatedUserId(): Long? = payload.subject?.toLongOrNull()
