package vn.edu.hcmute.androidchat.feature.contacts.model

import java.time.Duration
import java.time.Instant

enum class RequestAgeUnit { NOW, MINUTES, HOURS, DAYS }
data class RequestAge(val unit: RequestAgeUnit, val count: Int = 0)

fun friendRequestAge(createdAt: String, now: Instant = Instant.now()): RequestAge? {
    val created = runCatching { Instant.parse(createdAt) }.getOrNull() ?: return null
    val seconds = Duration.between(created, now).seconds.coerceAtLeast(0)
    return when {
        seconds < 60 -> RequestAge(RequestAgeUnit.NOW)
        seconds < 3600 -> RequestAge(RequestAgeUnit.MINUTES, (seconds / 60).toInt())
        seconds < 86400 -> RequestAge(RequestAgeUnit.HOURS, (seconds / 3600).toInt())
        else -> RequestAge(RequestAgeUnit.DAYS, (seconds / 86400).coerceAtMost(Int.MAX_VALUE.toLong()).toInt())
    }
}
