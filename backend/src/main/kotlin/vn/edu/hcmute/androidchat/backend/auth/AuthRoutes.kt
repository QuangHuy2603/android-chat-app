package vn.edu.hcmute.androidchat.backend.auth

import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.auth.authenticate
import io.ktor.server.auth.jwt.JWTPrincipal
import io.ktor.server.auth.principal
import io.ktor.server.plugins.BadRequestException
import io.ktor.server.plugins.ContentTransformationException
import io.ktor.server.plugins.UnsupportedMediaTypeException
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import vn.edu.hcmute.androidchat.backend.common.AUTH_JWT_NAME
import vn.edu.hcmute.androidchat.backend.common.ApiErrorDetail
import vn.edu.hcmute.androidchat.backend.common.ApiErrorResponse
import vn.edu.hcmute.androidchat.backend.common.AppConfig
import vn.edu.hcmute.androidchat.backend.common.DatabaseManager
import vn.edu.hcmute.androidchat.backend.common.authenticatedUserId

fun Route.registerAuthRoutes(config: AppConfig, database: DatabaseManager) {
    val service = AuthService(config, database)
    route("/auth") {
        post("/register") { call.respondAuth { service.register(call.receive<RegisterRequest>()) } }
        post("/login") { call.respondAuth { service.login(call.receive<LoginRequest>()) } }
        post("/refresh") { call.respondAuth { service.refresh(call.receive<RefreshRequest>().refreshToken) } }
        post("/logout") {
            call.respondAuth {
                val token = call.receive<LogoutRequest>().refreshToken
                LogoutResponse(success = service.logout(token))
            }
        }
    }
    authenticate(AUTH_JWT_NAME) {
        get("/users/me") {
            call.respondAuth {
                val userId = call.principal<JWTPrincipal>()?.authenticatedUserId()
                    ?: throw AuthFailure(401, "UNAUTHORIZED", "Invalid access token")
                service.currentUser(userId)
            }
        }
    }
}

private suspend inline fun <reified T : Any> ApplicationCall.respondAuth(crossinline action: suspend () -> T) {
    try {
        val result = withContext(Dispatchers.IO) { action() }
        respond(result)
    } catch (failure: Exception) {
        val error = when (failure) {
            is AuthFailure -> ApiErrorDetail(failure.errorCode, failure.message)
            is UnsupportedMediaTypeException -> ApiErrorDetail(
                code = "UNSUPPORTED_MEDIA_TYPE",
                message = "Content-Type must be application/json"
            )
            is ContentTransformationException, is BadRequestException -> ApiErrorDetail(
                code = "INVALID_REQUEST",
                message = "Request body is missing or invalid"
            )
            else -> throw failure
        }
        val status = when (failure) {
            is AuthFailure -> HttpStatusCode.fromValue(failure.status)
            is UnsupportedMediaTypeException -> HttpStatusCode.UnsupportedMediaType
            else -> HttpStatusCode.BadRequest
        }
        respond(
            status,
            ApiErrorResponse(error)
        )
    }
}
