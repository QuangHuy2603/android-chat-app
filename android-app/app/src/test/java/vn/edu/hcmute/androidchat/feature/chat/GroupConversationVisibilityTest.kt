package vn.edu.hcmute.androidchat.feature.chat

import kotlinx.coroutines.*
import kotlinx.coroutines.test.*
import org.junit.*
import org.junit.Assert.*
import vn.edu.hcmute.androidchat.feature.auth.data.*
import vn.edu.hcmute.androidchat.feature.auth.session.AuthTokenProvider
import vn.edu.hcmute.androidchat.feature.chat.data.*
import vn.edu.hcmute.androidchat.feature.chat.model.*
import vn.edu.hcmute.androidchat.feature.chat.viewmodel.DirectInfoViewModel

@OptIn(ExperimentalCoroutinesApi::class)
class GroupConversationVisibilityTest {
    private class Store : DirectConversationStore {
        val values = mutableMapOf<Pair<Long, Long>, DirectConversationSettings>()
        override fun get(owner: Long, id: Long) = values[owner to id] ?: DirectConversationSettings()
        override fun set(owner: Long, id: Long, value: DirectConversationSettings) { values[owner to id] = value }
    }
    private val store = Store()
    private val group = ConversationUiModel(65, ConversationType.GROUP, "Nhóm đồ án", "message", null)
    private val direct = ConversationUiModel(66, ConversationType.DIRECT, "Peer", null, null)
    private val requests = mutableListOf<String>()
    private var verified = false
    private var offline = false
    private val tokens = object : AuthTokenProvider {
        override suspend fun accessToken() = "test-token"
        override suspend fun refreshAfterUnauthorized() = "refreshed-test-token"
    }
    private val transport = object : AuthHttpTransport {
        override suspend fun execute(method: String, path: String, body: String?, bearerToken: String?): AuthHttpResponse {
            requests += "$method $path"
            if (offline) throw java.io.IOException("offline")
            return AuthHttpResponse(200, "{\"verified\":$verified}")
        }
    }
    private fun vm(http: AuthHttpTransport = transport) = DirectInfoViewModel("test", tokens, http, OkHttpChatApiService(), store)
    @Before fun setup() { Dispatchers.setMain(UnconfinedTestDispatcher()) }
    @After fun cleanup() { Dispatchers.resetMain() }

    @Test fun groupHideRequiresPasswordAndOnlyWritesOwnersLocalPreference() = runTest {
        val vm = vm()
        vm.openVisibility(10, group.id)
        assertTrue(requests.isEmpty())
        vm.hide("wrong") {}
        assertFalse(store.get(10, group.id).hidden)
        assertTrue(vm.state.value.passwordError)
        verified = true
        vm.hide("correct") {}
        assertTrue(store.get(10, group.id).hidden)
        assertFalse(store.get(20, group.id).hidden)
        assertFalse(store.get(10, direct.id).hidden)
        assertEquals(listOf("POST /auth/verify-password", "POST /auth/verify-password"), requests)
        assertEquals("message", group.lastMessagePreview)
    }

    @Test fun hiddenGroupStaysHiddenAfterNewMessageAndCanBeFoundThenUnhidden() = runTest {
        store.set(10, group.id, DirectConversationSettings(hidden = true))
        val updated = group.copy(lastMessagePreview = "new message", unreadCount = 1)
        assertEquals(listOf(direct), store.visibleConversations(10, listOf(updated, direct)))
        assertTrue(store.hiddenConversationsMatching(10, listOf(updated), " ").isEmpty())
        assertTrue(store.hiddenConversationsMatching(10, listOf(updated), "n").isEmpty())
        assertEquals(listOf(updated), store.hiddenConversationsMatching(10, listOf(updated), " ĐỒ ÁN "))
        val reopened = vm()
        reopened.openVisibility(10, group.id)
        assertTrue(reopened.state.value.settings.hidden)
        reopened.updateSettings { it.copy(hidden = false) }
        assertEquals(listOf(updated), store.visibleConversations(10, listOf(updated)))
        assertTrue(requests.isEmpty())
    }

    @Test fun aliasesRemainDirectOnlyAndSettingsAreAccountScoped() {
        store.set(10, group.id, DirectConversationSettings(alias = "ignored", hidden = true))
        store.set(10, direct.id, DirectConversationSettings(alias = "Nickname"))
        assertEquals("Nickname", store.visibleConversations(10, listOf(direct)).single().title)
        assertTrue(store.hiddenConversationsMatching(10, listOf(group), "ignored").isEmpty())
        assertEquals(listOf(group, direct), store.visibleConversations(20, listOf(group, direct)))
        assertTrue(store.hiddenConversationsMatching(20, listOf(group), "Nhóm").isEmpty())
    }

    @Test fun hiddenGroupSuppressesMessagesAndInvitationsWithoutChangingOtherSettings() {
        val initial = DirectConversationSettings(muteUntil = 1234, callAlerts = true)
        val hidden = initial.copy(hidden = true)
        assertFalse(hidden.messagesEnabled(2000))
        assertFalse(hidden.callsEnabled())
        assertTrue(hidden.copy(hidden = false).messagesEnabled(2000))
        assertEquals(initial, hidden.copy(hidden = false))
        val snapshot = vn.edu.hcmute.androidchat.feature.media.call.CallSessionSnapshot(
            callId = "test-call", conversationId = 65, callerId = 20, calleeId = 10,
            media = vn.edu.hcmute.androidchat.feature.media.call.CallMedia.AUDIO, mode = "GROUP", state = "RINGING",
            participantIds = setOf(10, 20), activeParticipantIds = setOf(20), revision = 1, expiresAt = null)
        assertFalse(vn.edu.hcmute.androidchat.feature.media.call.shouldPresentCallSnapshot(snapshot, 10, hidden, false))
    }

    @Test fun offlineVerificationDoesNotHideOrLoseRetry() = runTest {
        val vm = vm(); vm.openVisibility(10, group.id)
        offline = true
        vm.hide("correct") {}
        assertTrue(vm.state.value.error)
        assertFalse(store.get(10, group.id).hidden)
        offline = false; verified = true
        vm.hide("correct") {}
        assertTrue(store.get(10, group.id).hidden)
    }

    @Test fun unauthorizedVerificationRefreshesOnceBeforeHiding() = runTest {
        var attempts = 0
        val http = object : AuthHttpTransport {
            override suspend fun execute(method: String, path: String, body: String?, bearerToken: String?): AuthHttpResponse {
                attempts++
                return if (attempts == 1) AuthHttpResponse(401, "") else {
                    assertEquals("refreshed-test-token", bearerToken)
                    AuthHttpResponse(200, "{\"verified\":true}")
                }
            }
        }
        val vm = vm(http); vm.openVisibility(10, group.id); vm.hide("correct") {}
        assertEquals(2, attempts)
        assertTrue(store.get(10, group.id).hidden)
    }

    @Test fun latePasswordResponseCannotHideNewAccountOrDifferentConversation() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val pending = CompletableDeferred<Unit>()
        val http = object : AuthHttpTransport {
            override suspend fun execute(method: String, path: String, body: String?, bearerToken: String?): AuthHttpResponse {
                withContext(NonCancellable) { pending.await() }
                return AuthHttpResponse(200, "{\"verified\":true}")
            }
        }
        val vm = vm(http); vm.openVisibility(10, group.id)
        var completed = false
        vm.hide("correct") { completed = true }; runCurrent()
        vm.openVisibility(20, direct.id)
        pending.complete(Unit); advanceUntilIdle()
        assertFalse(completed)
        assertTrue(store.values.isEmpty())
        assertFalse(vm.state.value.busy)
    }
}
