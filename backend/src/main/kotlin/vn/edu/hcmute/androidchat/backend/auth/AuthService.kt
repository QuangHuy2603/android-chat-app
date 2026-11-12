package vn.edu.hcmute.androidchat.backend.auth

import com.auth0.jwt.JWT
import com.auth0.jwt.algorithms.Algorithm
import vn.edu.hcmute.androidchat.backend.common.AppConfig
import vn.edu.hcmute.androidchat.backend.common.DatabaseManager
import java.security.MessageDigest
import java.security.SecureRandom
import java.sql.Connection
import java.sql.SQLException
import java.sql.Timestamp
import java.time.Instant
import java.util.Base64
import java.util.Date
import java.util.UUID

internal class AuthFailure(val status: Int, val errorCode: String, override val message: String) : RuntimeException(message)

class AuthService(private val config: AppConfig, private val database: DatabaseManager) {
    private val random = SecureRandom()

    fun register(input: RegisterRequest): AuthSessionDto {
        val email = normalizeEmail(input.email)
        val displayName = input.displayName.trim()
        validateCredentials(email, input.password)
        if (displayName.length !in 1..80) invalid("Display name must be 1 to 80 characters")

        val passwordChars = input.password.toCharArray()
        val passwordHash = try { PasswordHasher.hash(passwordChars) } finally { passwordChars.fill('\u0000') }
        return withConnection { connection ->
            connection.autoCommit = false
            try {
                val userId = connection.prepareStatement(
                    "INSERT INTO users(email, password_hash, display_name) VALUES (?, ?, ?) RETURNING id"
                ).use { statement ->
                    statement.setString(1, email)
                    statement.setString(2, passwordHash)
                    statement.setString(3, displayName)
                    statement.executeQuery().use { rows ->
                        if (!rows.next()) throw SQLException("User insert returned no id")
                        rows.getLong("id")
                    }
                }
                val result = createSession(connection, userId, email, displayName)
                connection.commit()
                result
            } catch (ex: SQLException) {
                connection.rollback()
                if (ex.sqlState == "23505") throw AuthFailure(409, "CONFLICT", "An account with this email already exists")
                throw ex
            } catch (ex: Exception) {
                connection.rollback()
                throw ex
            } finally {
                connection.autoCommit = true
            }
        }
    }

    fun login(input: LoginRequest): AuthSessionDto {
        val email = normalizeEmail(input.email)
        if (email.length !in 3..254 || input.password.isEmpty() || input.password.length > 128) {
            unauthorized()
        }
        return withConnection { connection ->
            val account = connection.prepareStatement(
                "SELECT id, email, display_name, password_hash FROM users WHERE email = ?"
            ).use { statement ->
                statement.setString(1, email)
                statement.executeQuery().use { rows ->
                    if (!rows.next()) null else Account(
                        id = rows.getLong("id"),
                        email = rows.getString("email"),
                        displayName = rows.getString("display_name"),
                        passwordHash = rows.getString("password_hash")
                    )
                }
            } ?: unauthorized()

            val passwordChars = input.password.toCharArray()
            val valid = try { PasswordHasher.verify(passwordChars, account.passwordHash) } finally { passwordChars.fill('\u0000') }
            if (!valid) unauthorized()

            connection.autoCommit = false
            try {
                val result = createSession(connection, account.id, account.email, account.displayName)
                connection.commit()
                result
            } catch (ex: Exception) {
                connection.rollback()
                throw ex
            } finally {
                connection.autoCommit = true
            }
        }
    }

    fun refresh(rawRefreshToken: String): AuthSessionDto {
        if (rawRefreshToken.length !in 40..128) unauthorized()
        return withConnection { connection ->
            connection.autoCommit = false
            try {
                val account = connection.prepareStatement(
                    "SELECT s.id AS session_id, u.id, u.email, u.display_name " +
                        "FROM user_sessions s JOIN users u ON u.id = s.user_id " +
                        "WHERE s.refresh_token_hash = ? AND s.revoked_at IS NULL AND s.expires_at > NOW() FOR UPDATE OF s"
                ).use { statement ->
                    statement.setString(1, sha256(rawRefreshToken))
                    statement.executeQuery().use { rows ->
                        if (!rows.next()) null else RefreshAccount(
                            sessionId = rows.getObject("session_id", UUID::class.java),
                            userId = rows.getLong("id"),
                            email = rows.getString("email"),
                            displayName = rows.getString("display_name")
                        )
                    }
                } ?: unauthorized()

                val nextRefreshToken = newRefreshToken()
                connection.prepareStatement(
                    "UPDATE user_sessions SET refresh_token_hash = ?, expires_at = ? WHERE id = ?"
                ).use { statement ->
                    statement.setString(1, sha256(nextRefreshToken))
                    statement.setTimestamp(2, Timestamp.from(Instant.now().plusSeconds(30L * 24 * 60 * 60)))
                    statement.setObject(3, account.sessionId)
                    check(statement.executeUpdate() == 1)
                }
                val result = sessionDto(account.userId, account.email, account.displayName, account.sessionId, nextRefreshToken)
                connection.commit()
                result
            } catch (ex: Exception) {
                connection.rollback()
                throw ex
            } finally {
                connection.autoCommit = true
            }
        }
    }

    fun logout(rawRefreshToken: String): Boolean {
        if (rawRefreshToken.length !in 40..128) return false
        return withConnection { connection ->
            connection.prepareStatement(
                "UPDATE user_sessions SET revoked_at = NOW() WHERE refresh_token_hash = ? AND revoked_at IS NULL"
            ).use { statement ->
                statement.setString(1, sha256(rawRefreshToken))
                statement.executeUpdate() > 0
            }
        }
    }

    fun currentUser(userId: Long): AuthUserDto = withConnection { connection ->
        connection.prepareStatement("SELECT id, email, display_name FROM users WHERE id = ?").use { statement ->
            statement.setLong(1, userId)
            statement.executeQuery().use { rows ->
                if (!rows.next()) throw AuthFailure(404, "NOT_FOUND", "User not found")
                AuthUserDto(rows.getLong("id"), rows.getString("email"), rows.getString("display_name"))
            }
        }
    }

    private fun createSession(connection: Connection, userId: Long, email: String, displayName: String): AuthSessionDto {
        val sessionId = UUID.randomUUID()
        val refreshToken = newRefreshToken()
        connection.prepareStatement(
            "INSERT INTO user_sessions(id, user_id, refresh_token_hash, expires_at) VALUES (?, ?, ?, ?)"
        ).use { statement ->
            statement.setObject(1, sessionId)
            statement.setLong(2, userId)
            statement.setString(3, sha256(refreshToken))
            statement.setTimestamp(4, Timestamp.from(Instant.now().plusSeconds(30L * 24 * 60 * 60)))
            statement.executeUpdate()
        }
        return sessionDto(userId, email, displayName, sessionId, refreshToken)
    }

    private fun sessionDto(userId: Long, email: String, displayName: String, sessionId: UUID, refreshToken: String): AuthSessionDto {
        val now = Instant.now()
        val expiresAt = now.plusSeconds(15 * 60L)
        val accessToken = JWT.create()
            .withIssuer(config.jwtIssuer)
            .withAudience(config.jwtAudience)
            .withSubject(userId.toString())
            .withClaim("sid", sessionId.toString())
            .withIssuedAt(Date.from(now))
            .withExpiresAt(Date.from(expiresAt))
            .sign(Algorithm.HMAC256(config.jwtSecret))
        return AuthSessionDto(accessToken, expiresIn = 15 * 60L, refreshToken = refreshToken, user = AuthUserDto(userId, email, displayName))
    }

    private fun <T> withConnection(block: (Connection) -> T): T {
        val connection = database.openConnection()
            ?: throw AuthFailure(503, "DATABASE_UNAVAILABLE", "Authentication service is temporarily unavailable")
        return connection.use(block)
    }

    private fun newRefreshToken(): String = Base64.getUrlEncoder().withoutPadding()
        .encodeToString(ByteArray(48).also(random::nextBytes))

    private fun sha256(value: String): String = Base64.getUrlEncoder().withoutPadding()
        .encodeToString(MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8)))

    private fun normalizeEmail(value: String): String = value.trim().lowercase()

    private fun validateCredentials(email: String, password: String) {
        if (email.length !in 3..254 || !EMAIL_REGEX.matches(email)) invalid("A valid email address is required")
        if (password.length !in 8..128) invalid("Password must be 8 to 128 characters")
    }

    private fun invalid(message: String): Nothing = throw AuthFailure(400, "VALIDATION_ERROR", message)
    private fun unauthorized(): Nothing = throw AuthFailure(401, "UNAUTHORIZED", "Invalid email/password or expired refresh token")

    private data class Account(val id: Long, val email: String, val displayName: String, val passwordHash: String)
    private data class RefreshAccount(val sessionId: UUID, val userId: Long, val email: String, val displayName: String)

    companion object {
        private val EMAIL_REGEX = Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")
    }
}
