package vn.edu.hcmute.androidchat.feature.chat
import org.junit.Test
import org.junit.Assert.*
import java.time.ZonedDateTime
import vn.edu.hcmute.androidchat.feature.chat.data.*
class DirectConversationSettingsTest {
 @Test fun muteExpiresAndHiddenSuppressesContent() {
  assertTrue(DirectConversationSettings().messagesEnabled(1000))
  assertFalse(DirectConversationSettings(muteUntil=1001).messagesEnabled(1000))
  assertTrue(DirectConversationSettings(muteUntil=1001).messagesEnabled(1001))
  assertFalse(DirectConversationSettings(hidden=true).messagesEnabled())
  assertFalse(DirectConversationSettings(muteUntil=Long.MAX_VALUE).messagesEnabled())
 }
 @Test fun durationsRespectNextEightAmIncludingExactBoundary() {
  val now=ZonedDateTime.parse("2026-11-22T07:30:00+07:00[Asia/Ho_Chi_Minh]")
  assertEquals(now.plusHours(1).toInstant().toEpochMilli(),MuteDuration.HOUR.until(now))
  assertEquals(now.plusHours(4).toInstant().toEpochMilli(),MuteDuration.FOUR_HOURS.until(now))
  assertEquals(now.withHour(8).withMinute(0).toInstant().toEpochMilli(),MuteDuration.MORNING.until(now))
  val eight=now.withHour(8).withMinute(0)
  assertEquals(eight.plusDays(1).toInstant().toEpochMilli(),MuteDuration.MORNING.until(eight))
  assertEquals(Long.MAX_VALUE,MuteDuration.FOREVER.until(now))
 }
}
