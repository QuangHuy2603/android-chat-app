package vn.edu.hcmute.androidchat.backend

import io.ktor.client.request.get
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.testApplication
import vn.edu.hcmute.androidchat.backend.chat.InMemoryChatRepository
import vn.edu.hcmute.androidchat.backend.common.AppConfig
import kotlin.test.Test
import kotlin.test.assertEquals

class DevServerTest {
    @Test
    fun devApplicationHealthCheckUsesIsolatedRepositories() = testApplication {
        val config = AppConfig(
            env = "dev",
            port = 8080,
            dbUrl = null,
            dbUser = null,
            dbPassword = null,
            jwtSecret = "dev-secret-key-for-local-demo-do-not-leak",
            jwtIssuer = "android-chat-backend",
            jwtAudience = "android-chat-clients"
        )
        val authRepo = InMemoryAuthRepository()
        val chatRepo = InMemoryChatRepository()
        application {
            module(config, authRepositoryOverride = authRepo, chatRepositoryOverride = chatRepo)
        }

        val response = client.get("/health")
        assertEquals(HttpStatusCode.OK, response.status)
    }
}
