package vn.edu.hcmute.androidchat.feature.chat.ui

import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

internal object ChatTimeFormatter {
    private fun timeFormatter() = DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault())
    private fun shortDateFormatter() = DateTimeFormatter.ofPattern("dd/MM", Locale.getDefault())
    private fun fullDateFormatter() = DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.getDefault())

    fun formatTimeOnly(raw: String): String {
        val zoned = parseZonedDateTime(raw) ?: return raw
        return zoned.format(timeFormatter())
    }

    fun formatSearchTime(raw: String, nowInstant: Instant = Instant.now(), zone: ZoneId = ZoneId.systemDefault()): String {
        val time = parseZonedDateTime(raw, zone) ?: return raw
        val today = nowInstant.atZone(zone).toLocalDate()
        return when {
            time.toLocalDate() == today -> time.format(timeFormatter())
            time.year == today.year -> "${time.format(shortDateFormatter())} ${time.format(timeFormatter())}"
            else -> "${time.format(fullDateFormatter())} ${time.format(timeFormatter())}"
        }
    }

    fun formatConversationListTime(raw: String): String {
        val zoned = parseZonedDateTime(raw) ?: return raw
        val today = LocalDate.now(zoned.zone)
        return if (zoned.toLocalDate() == today) {
            zoned.format(timeFormatter())
        } else {
            zoned.format(shortDateFormatter())
        }
    }

    fun dateKey(raw: String): LocalDate? = parseZonedDateTime(raw)?.toLocalDate()

    fun formatDateHeader(
        date: LocalDate,
        todayLabel: String,
        yesterdayLabel: String,
        zone: ZoneId = ZoneId.systemDefault()
    ): String {
        val today = LocalDate.now(zone)
        return when (date) {
            today -> todayLabel
            today.minusDays(1) -> yesterdayLabel
            else -> date.format(fullDateFormatter())
        }
    }

    fun formatLastSeen(
        isoTimestamp: String?,
        yesterdayLabel: String = "Yesterday",
        todayLabel: String? = null,
        nowInstant: Instant = Instant.now(),
        zone: ZoneId = ZoneId.systemDefault(),
        justNowLabel: String = "Just active",
        minutesAgo: (Long) -> String = { "Active $it minutes ago" },
        hoursAgo: (Long) -> String = { "Active $it hours ago" }
    ): String? {
        val raw = isoTimestamp?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val zoned = parseZonedDateTime(raw, zone) ?: return null
        val today = nowInstant.atZone(zone).toLocalDate()
        val date = zoned.toLocalDate()
        val timeText = zoned.format(timeFormatter())
        val seconds = java.time.Duration.between(zoned.toInstant(), nowInstant).seconds.coerceAtLeast(0)
        return when {
            seconds < 60 -> justNowLabel
            seconds < 3_600 -> minutesAgo(seconds / 60)
            seconds < 86_400 -> hoursAgo(seconds / 3_600)
            date == today -> if (!todayLabel.isNullOrBlank()) "$todayLabel $timeText" else timeText
            date == today.minusDays(1) -> "$yesterdayLabel $timeText"
            else -> "${zoned.format(if (date.year == today.year) shortDateFormatter() else fullDateFormatter())} $timeText"
        }
    }

    private fun parseZonedDateTime(raw: String, zone: ZoneId = ZoneId.systemDefault()): ZonedDateTime? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        return runCatching { Instant.parse(trimmed).atZone(zone) }.getOrNull()
            ?: runCatching { OffsetDateTime.parse(trimmed).atZoneSameInstant(zone) }.getOrNull()
    }
}
