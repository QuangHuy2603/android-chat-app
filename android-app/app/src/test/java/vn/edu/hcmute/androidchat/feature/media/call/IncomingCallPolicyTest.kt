package vn.edu.hcmute.androidchat.feature.media.call

import org.junit.Assert.*
import org.junit.Test
import vn.edu.hcmute.androidchat.feature.chat.data.DirectConversationSettings

class IncomingCallPolicyTest {
    private val incoming = CallSessionSnapshot("call", 10, 20, 65, CallMedia.AUDIO, "DIRECT", "RINGING",
        setOf(10, 20), setOf(10), 1, null)

    @Test fun foregroundAndBackgroundShareCallAlertPolicyForDirectAndGroupInvitations() {
        for (mode in listOf("DIRECT", "GROUP")) {
            val snapshot = incoming.copy(mode = mode)
            assertFalse(shouldPresentCallSnapshot(snapshot, 20, DirectConversationSettings(callAlerts = false), false))
            assertFalse(shouldPresentCallSnapshot(snapshot, 20, DirectConversationSettings(hidden = true), false))
            assertTrue(shouldPresentCallSnapshot(snapshot, 20, DirectConversationSettings(muteUntil = Long.MAX_VALUE), false))
        }
    }

    @Test fun disablingAlertsDoesNotEndAnAcceptedCallOrSuppressTerminalCleanup() {
        val off = DirectConversationSettings(callAlerts = false, hidden = true)
        assertTrue(shouldPresentCallSnapshot(incoming, 20, off, true))
        assertTrue(shouldPresentCallSnapshot(incoming, 10, off, false))
        for (terminal in listOf("ENDED", "DECLINED", "EXPIRED")) {
            assertTrue(shouldPresentCallSnapshot(incoming.copy(state = terminal), 20, off, false))
        }
    }
}
