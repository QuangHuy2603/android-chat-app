package vn.edu.hcmute.androidchat.backend.auth

import kotlinx.serialization.Serializable

@Serializable
data class RegisterRequest(val email: String, val password: String, val displayName: String)

@Serializable
data class LoginRequest(val email: String, val password: String)

@Serializable
data class RefreshRequest(val refreshToken: String)

@Serializable
data class LogoutRequest(val refreshToken: String)

@Serializable
data class AuthUserDto(val id: Long, val email: String, val displayName: String)

@Serializable
data class AuthSessionDto(
    val accessToken: String,
    val tokenType: String = "Bearer",
    val expiresIn: Long,
    val refreshToken: String,
    val user: AuthUserDto
)

@Serializable
data class LogoutResponse(val success: Boolean)
