package vn.edu.hcmute.androidchat.backend.auth

import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.add
import kotlinx.serialization.json.put
import vn.edu.hcmute.androidchat.backend.common.AppConfig

internal interface PasswordRecoveryMailer {
    fun requireConfigured()
    fun send(email: String, code: String)
}

internal class ResendPasswordRecoveryMailer(private val config: AppConfig) : PasswordRecoveryMailer {
    private val client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build()

    override fun requireConfigured() {
        if (config.resendApiKey.isNullOrBlank() || config.resendFrom.isNullOrBlank()) throw RecoveryDeliveryException()
    }

    override fun send(email: String, code: String) {
        requireConfigured()
        val body = buildJsonObject {
            put("from", config.resendFrom)
            put("to", buildJsonArray { add(email) })
            put("subject", "Android Chat - Mã khôi phục mật khẩu")
            put("text", "Mã khôi phục mật khẩu Android Chat của bạn: $code\nMã có hiệu lực trong 10 phút và chỉ dùng một lần. Nếu bạn không yêu cầu, hãy bỏ qua email này.")
        }
        val request = HttpRequest.newBuilder(URI.create("https://api.resend.com/emails"))
            .timeout(Duration.ofSeconds(15))
            .header("Authorization", "Bearer ${config.resendApiKey}")
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(body.toString())).build()
        try {
            val response = client.send(request, HttpResponse.BodyHandlers.discarding())
            if (response.statusCode() !in 200..299) throw RecoveryDeliveryException()
        } catch (_: java.io.IOException) {
            throw RecoveryDeliveryException()
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
            throw RecoveryDeliveryException()
        }
    }
}

internal class RecoveryDeliveryException : RuntimeException()
internal class InvalidRecoveryCodeException : RuntimeException()
internal class WrongCurrentPasswordException : RuntimeException()
