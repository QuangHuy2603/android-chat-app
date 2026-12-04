package vn.edu.hcmute.androidchat.feature.chat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import vn.edu.hcmute.androidchat.feature.chat.ui.ChatTimeFormatter
import java.time.Instant
import java.time.ZoneOffset

class ChatTimeFormatterTest {
    private val now = Instant.parse("2026-11-14T12:00:00Z")
    private val utc = ZoneOffset.UTC

    @Test
    fun formatLastSeenFormatsTodayYesterdayOlderAndInvalid() {
        assertEquals(
            "Active 2 hours ago",
            ChatTimeFormatter.formatLastSeen(
                isoTimestamp = "2026-11-14T09:15:00Z",
                yesterdayLabel = "Yesterday",
                nowInstant = now,
                zone = utc
            )
        )
        assertEquals(
            "Active 14 hours ago",
            ChatTimeFormatter.formatLastSeen(
                isoTimestamp = "2026-11-13T21:40:00Z",
                yesterdayLabel = "Hôm qua",
                nowInstant = now,
                zone = utc
            )
        )
        assertEquals(
            "10/11 08:05",
            ChatTimeFormatter.formatLastSeen(
                isoTimestamp = "2026-11-10T08:05:00Z",
                yesterdayLabel = "Yesterday",
                nowInstant = now,
                zone = utc
            )
        )
        assertNull(ChatTimeFormatter.formatLastSeen(null, nowInstant = now, zone = utc))
        assertNull(ChatTimeFormatter.formatLastSeen("  ", nowInstant = now, zone = utc))
        assertNull(ChatTimeFormatter.formatLastSeen("not-a-timestamp", nowInstant = now, zone = utc))
    }
    @Test fun searchTimeIncludesDateAndYearInLocalZone() {
        assertEquals("09:15", ChatTimeFormatter.formatSearchTime("2026-11-14T09:15:00Z", now, utc))
        assertEquals("13/11 09:15", ChatTimeFormatter.formatSearchTime("2026-11-13T09:15:00Z", now, utc))
        assertEquals("14/11/2025 09:15", ChatTimeFormatter.formatSearchTime("2025-11-14T09:15:00Z", now, utc))
        assertEquals("invalid", ChatTimeFormatter.formatSearchTime("invalid", now, utc))
        val zone = java.time.ZoneId.of("Asia/Ho_Chi_Minh")
        assertEquals("06:30", ChatTimeFormatter.formatSearchTime("2026-11-13T23:30:00Z", now, zone))
    }

    @Test fun relativePresenceThresholdsAndYesterday() {
        fun label(seconds: Long) = ChatTimeFormatter.formatLastSeen(now.minusSeconds(seconds).toString(), nowInstant = now, zone = utc)
        assertEquals("Just active", label(59))
        assertEquals("Active 1 minutes ago", label(60))
        assertEquals("Active 59 minutes ago", label(3599))
        assertEquals("Active 1 hours ago", label(3600))
        assertEquals("Active 23 hours ago", label(86399))
        assertEquals("Yesterday 12:00", label(86400))
    }

}
