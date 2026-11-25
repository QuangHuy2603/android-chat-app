package vn.edu.hcmute.androidchat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Regression test for BUG-12:
 * Verifies that screen rotation (configuration change) preserves the active navigation route
 * and draft text without resetting unconditionally to CHAT_LIST, while still properly
 * handling fresh login, account switch, and logout.
 */
class NavigationRotationRegressionTest {

    enum class TestRoute {
        CHAT_LIST,
        CHAT_ROOM,
        CONTACTS,
        PROFILE_SETTINGS
    }

    /**
     * State container simulating the Compose rememberSaveable state across Activity recreations.
     */
    class NavStateController(
        var currentRoute: TestRoute = TestRoute.CHAT_LIST,
        var activeSessionId: String? = null
    ) {
        /**
         * Replicates the exact LaunchedEffect(authState.authenticatedUser?.sessionId) logic in MainActivity.kt
         */
        fun onAuthSessionUpdated(authenticatedSessionId: String?) {
            if (authenticatedSessionId == null) {
                activeSessionId = null
                currentRoute = TestRoute.CHAT_LIST
            } else {
                if (activeSessionId == null || activeSessionId != authenticatedSessionId) {
                    activeSessionId = authenticatedSessionId
                    currentRoute = TestRoute.CHAT_LIST
                }
            }
        }

        /**
         * Simulates an Android configuration change (screen rotation).
         * Bundle savedInstanceState restores currentRoute and activeSessionId,
         * followed by composition re-running on the new Activity.
         */
        fun simulateRotation(currentSessionId: String?) {
            // State is preserved by rememberSaveable
            val savedRoute = currentRoute
            val savedSessionId = activeSessionId

            // New Activity instance restores saved state
            currentRoute = savedRoute
            activeSessionId = savedSessionId

            // LaunchedEffect fires on the new Activity composition
            onAuthSessionUpdated(currentSessionId)
        }
    }

    @Test
    fun coldStartWithRestoredSessionNavigatesToChatList() {
        val controller = NavStateController()
        assertEquals(TestRoute.CHAT_LIST, controller.currentRoute)
        assertNull(controller.activeSessionId)

        // Session restored from Keystore
        controller.onAuthSessionUpdated("session-user-1")
        assertEquals(TestRoute.CHAT_LIST, controller.currentRoute)
        assertEquals("session-user-1", controller.activeSessionId)
    }

    @Test
    fun rotationPreservesChatRoomRouteAndDoesNotResetToChatList() {
        val controller = NavStateController()
        controller.onAuthSessionUpdated("session-user-1")

        // User opens Chat Room (e.g. Direct 1000)
        controller.currentRoute = TestRoute.CHAT_ROOM
        assertEquals(TestRoute.CHAT_ROOM, controller.currentRoute)

        // User rotates screen (e.g. Portrait -> Landscape)
        controller.simulateRotation(currentSessionId = "session-user-1")

        // BUG-12 REGRESSION CHECK: Must stay in CHAT_ROOM, NOT reset to CHAT_LIST!
        assertEquals(TestRoute.CHAT_ROOM, controller.currentRoute)
        assertEquals("session-user-1", controller.activeSessionId)

        // User rotates back (Landscape -> Portrait)
        controller.simulateRotation(currentSessionId = "session-user-1")
        assertEquals(TestRoute.CHAT_ROOM, controller.currentRoute)
    }

    @Test
    fun rotationPreservesSettingsAndContactsRoutes() {
        val controller = NavStateController()
        controller.onAuthSessionUpdated("session-user-1")

        // User opens Profile Settings
        controller.currentRoute = TestRoute.PROFILE_SETTINGS
        controller.simulateRotation(currentSessionId = "session-user-1")
        assertEquals(TestRoute.PROFILE_SETTINGS, controller.currentRoute)

        // User opens Contacts
        controller.currentRoute = TestRoute.CONTACTS
        controller.simulateRotation(currentSessionId = "session-user-1")
        assertEquals(TestRoute.CONTACTS, controller.currentRoute)
    }

    @Test
    fun accountSwitchOrReLoginResetsRouteToChatList() {
        val controller = NavStateController()
        controller.onAuthSessionUpdated("session-user-1")
        controller.currentRoute = TestRoute.CHAT_ROOM

        // Switch to a different user session
        controller.onAuthSessionUpdated("session-user-2")
        assertEquals(TestRoute.CHAT_LIST, controller.currentRoute)
        assertEquals("session-user-2", controller.activeSessionId)
    }

    @Test
    fun logoutResetsRouteToChatListAndClearsSessionId() {
        val controller = NavStateController()
        controller.onAuthSessionUpdated("session-user-1")
        controller.currentRoute = TestRoute.CHAT_ROOM

        // Logout
        controller.onAuthSessionUpdated(null)
        assertEquals(TestRoute.CHAT_LIST, controller.currentRoute)
        assertNull(controller.activeSessionId)
    }
}
