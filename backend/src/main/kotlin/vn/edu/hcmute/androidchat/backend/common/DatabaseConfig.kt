package vn.edu.hcmute.androidchat.backend.common

import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import org.slf4j.LoggerFactory
import java.util.UUID

/**
 * Manages optional PostgreSQL HikariCP connection pool for the backend skeleton.
 */
class DatabaseManager(private val config: AppConfig) : AutoCloseable {
    private val logger = LoggerFactory.getLogger(DatabaseManager::class.java)
    private var dataSource: HikariDataSource? = null

    fun initIfConfigured() {
        val jdbcUrl = config.dbUrl ?: run {
            logger.info("DB_URL not set; running backend skeleton without PostgreSQL pool.")
            return
        }

        val hikariConfig = HikariConfig().apply {
            this.jdbcUrl = jdbcUrl
            username = config.dbUser
            password = config.dbPassword
            driverClassName = "org.postgresql.Driver"
            maximumPoolSize = 5
            minimumIdle = 1
            connectionTimeout = 3_000
            initializationFailTimeout = -1 // Allow app startup even if DB boots slightly later
        }

        dataSource = HikariDataSource(hikariConfig)
        logger.info("PostgreSQL HikariDataSource initialized.")
    }

    fun healthStatus(): String {
        val ds = dataSource ?: return "NOT_CONFIGURED"
        return try {
            ds.connection.use { conn ->
                if (conn.isValid(2)) "UP" else "DOWN"
            }
        } catch (ex: Exception) {
            logger.warn("PostgreSQL health check failed: {}", ex.javaClass.simpleName)
            "DOWN"
        }
    }

    /** Borrows a pooled connection for repository operations, or null when DB is not configured. */
    fun openConnection() = dataSource?.connection

    /** Fails closed when the backing session is missing, expired, revoked, or the database is unavailable. */
    fun isSessionActive(sessionId: UUID): Boolean = try {
        openConnection()?.use { connection ->
            connection.prepareStatement(
                "SELECT 1 FROM user_sessions WHERE id = ? AND revoked_at IS NULL AND expires_at > NOW()"
            ).use { statement ->
                statement.setObject(1, sessionId)
                statement.executeQuery().use { rows -> rows.next() }
            }
        } ?: false
    } catch (ex: Exception) {
        logger.warn("Session validation failed: {}", ex.javaClass.simpleName)
        false
    }

    override fun close() {
        dataSource?.close()
        dataSource = null
    }
}
