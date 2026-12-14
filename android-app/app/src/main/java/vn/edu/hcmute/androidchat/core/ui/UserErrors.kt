package vn.edu.hcmute.androidchat.core.ui

import android.content.Context
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import vn.edu.hcmute.androidchat.R
import java.io.IOException
import kotlinx.coroutines.CancellationException

/** UI state holds a stable key; technical exception text never becomes display text. */
object UserErrors {
    fun report(tag: String, operation: String, failure: Throwable): String {
        if (failure is CancellationException) throw failure
        val status = (failure as? vn.edu.hcmute.androidchat.feature.chat.data.ChatHttpException)?.statusCode?.toString()
            ?: httpCode(failure.message)
        runCatching { Log.w(tag, "$operation: ${failure.javaClass.simpleName}; code=$status") }
        return when {
            failure.message == "NOT_FRIENDS" -> "error_not_friends"
            status == "401" -> "error_session"
            status == "403" -> "error_forbidden"
            status == "404" -> "error_message_unavailable"
            failure is IOException || failure.cause is IOException -> "error_network"
            else -> key(operation)
        }
    }

    fun event(tag: String, code: String): String {
        runCatching { Log.w(tag, "Realtime error: ${code.take(64).replace(Regex("[^A-Za-z0-9_]"), "_")}") }
        return when (code) {
            "WS_AUTH_RETRYING" -> "error_session_retrying"
            "WS_AUTH_TOKEN_UNAVAILABLE", "UNAUTHORIZED", "AUTH_EXPIRED" -> "error_session"
            "NOT_FRIENDS" -> "error_not_friends"
            "FORBIDDEN", "BLOCKED" -> "error_forbidden"
            else -> "error_action"
        }
    }

    fun key(operation: String): String = when {
        operation.contains("search", true) -> "error_search"
        operation.contains("Call", true) || operation.contains("WebRTC", true) -> "error_call"
        operation.contains("Group name") -> "error_group_validation"
        operation.contains("Message is unavailable") -> "error_message_unavailable"
        operation.contains("load", true) -> "error_load"
        else -> "error_action"
    }

    @Composable fun text(value: String?): String = text(LocalContext.current, value)

    fun text(context: Context, value: String?): String = context.getString(when (value) {
        "error_not_friends" -> R.string.calls_friends_only
        "error_network" -> R.string.error_network
        "error_session_retrying", "WS_AUTH_RETRYING" -> R.string.error_session_retrying
        "error_session", "WS_AUTH_TOKEN_UNAVAILABLE" -> R.string.error_session
        "error_forbidden" -> R.string.error_forbidden
        "error_message_send_denied" -> R.string.message_send_denied
        "error_reconnecting", "Connection lost" -> R.string.error_reconnecting
        "error_message_unavailable", "Message is unavailable" -> R.string.error_message_unavailable
        "error_search" -> R.string.error_search
        "error_load" -> R.string.error_load
        "error_call" -> R.string.error_call
        "error_group_validation" -> R.string.error_group_validation
        "group_outcome_uncertain" -> R.string.group_outcome_uncertain
        "Người nhận không bắt máy", "error_no_answer" -> R.string.error_no_answer
        "Không liên lạc được", "error_unreachable" -> R.string.error_unreachable
        else -> R.string.error_action
    })

    private fun httpCode(message: String?): String = Regex("(?<![0-9])(401|403|404|408|429|5[0-9]{2})(?![0-9])")
        .find(message.orEmpty())?.value ?: "unknown"
}
