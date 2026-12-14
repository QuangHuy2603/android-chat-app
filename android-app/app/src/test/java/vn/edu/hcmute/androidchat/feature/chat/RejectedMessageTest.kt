package vn.edu.hcmute.androidchat.feature.chat

import androidx.lifecycle.ViewModelStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.*
import org.junit.Assert.*
import org.junit.Test
import vn.edu.hcmute.androidchat.feature.chat.data.*
import vn.edu.hcmute.androidchat.feature.chat.model.*
import vn.edu.hcmute.androidchat.feature.chat.viewmodel.ChatRoomViewModel
import vn.edu.hcmute.androidchat.feature.chat.viewmodel.ChatListViewModel

@OptIn(ExperimentalCoroutinesApi::class)
class RejectedMessageTest {
    @Test fun backgroundRejectionDoesNotLeakIntoListOrReplayAfterReconnect() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val store = ViewModelStore()
        try {
            val cache = Cache()
            val transport = Transport()
            val list = ChatListViewModel(transport, localCache = cache)
            val room = ChatRoomViewModel(transport, localCache = cache)
            store.put("list", list)
            store.put("room", room)
            room.openConversation(62, "Peer", currentUserId = 1)
            runCurrent()
            room.onDraftChanged("pending")
            val message = room.queueOutgoingTextMessage(1, "2026-12-13T10:00:00Z")!!
            runCurrent()
            transport.events.emit(ChatServerEvent.Error(MessageSendRequestId.encode(62, message.clientMessageId), "BLOCKED", "denied"))
            transport.events.emit(ChatServerEvent.Error("receipt-request", "FORBIDDEN", "denied"))
            runCurrent()
            assertNull(list.uiState.value.errorMessage)
            assertNull(room.uiState.value.errorMessage)
            assertEquals("BLOCKED", cache.getMessages(62).single().sendFailureCode)
            transport.sent.clear()
            repeat(2) {
                transport.connectionState.value = WsConnectionState.DISCONNECTED
                runCurrent()
                transport.connectionState.value = WsConnectionState.CONNECTED
                runCurrent()
            }
            assertTrue(transport.sent.isEmpty())
            assertNull(list.uiState.value.errorMessage)
            room.setRoomVisible(true)
            assertTrue(room.retryMessage(message.localId))
            transport.events.emit(ChatServerEvent.Error(MessageSendRequestId.encode(62, message.clientMessageId), "BLOCKED", "denied"))
            runCurrent()
            assertEquals("error_message_send_denied", room.uiState.value.errorMessage)
            assertNull(list.uiState.value.errorMessage)
            transport.events.emit(ChatServerEvent.Error(null, "WS_AUTH_RETRYING", "retrying"))
            runCurrent()
            assertEquals("error_session_retrying", list.uiState.value.errorMessage)
            assertEquals("error_session_retrying", room.uiState.value.errorMessage)
        } finally { store.clear(); Dispatchers.resetMain() }
    }

    @Test fun onlyRejectedMessageFailsAndRequiresExplicitRetry() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val store = ViewModelStore()
        try {
            val transport = Transport()
            val vm = ChatRoomViewModel(transport)
            store.put("room", vm)
            vm.openConversation(62, "Peer", currentUserId = 1)
            runCurrent()
            vm.onDraftChanged("first")
            val first = vm.queueOutgoingTextMessage(1, "2026-12-12T10:00:00Z")!!
            vm.onDraftChanged("second")
            val second = vm.queueOutgoingTextMessage(1, "2026-12-12T10:00:01Z")!!
            transport.events.emit(ChatServerEvent.Error(MessageSendRequestId.encode(62, first.clientMessageId), "BLOCKED", "denied"))
            runCurrent()
            assertEquals(MessageDeliveryStatus.FAILED, vm.uiState.value.messages[0].deliveryStatus)
            assertEquals("BLOCKED", vm.uiState.value.messages[0].sendFailureCode)
            assertEquals(MessageDeliveryStatus.SENDING, vm.uiState.value.messages[1].deliveryStatus)
            transport.sent.clear(); vm.retryPendingMessages()
            assertEquals(listOf(second.clientMessageId), transport.sent)
            assertTrue(vm.retryMessage(first.localId))
            assertNull(vm.uiState.value.messages[0].sendFailureCode)
            vm.applyServerAck(first.clientMessageId, 100, "2026-12-12T10:00:02Z")
            transport.events.emit(ChatServerEvent.Error(MessageSendRequestId.encode(62, first.clientMessageId), "BLOCKED", "late"))
            transport.events.emit(ChatServerEvent.Error("typing-request", "FORBIDDEN", "unrelated"))
            runCurrent()
            assertEquals(MessageDeliveryStatus.ACCEPTED, vm.uiState.value.messages[0].deliveryStatus)
            assertEquals(MessageDeliveryStatus.SENDING, vm.uiState.value.messages[1].deliveryStatus)
        } finally { store.clear(); Dispatchers.resetMain() }
    }

    @Test fun errorAfterSwitchingRoomsUpdatesOnlyOriginalCache() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val store = ViewModelStore()
        try {
            val cache = Cache()
            val transport = Transport()
            val vm = ChatRoomViewModel(transport, localCache = cache)
            store.put("room", vm)
            vm.openConversation(62, "First", currentUserId = 1); runCurrent()
            vm.onDraftChanged("pending")
            val message = vm.queueOutgoingTextMessage(1, "2026-12-12T10:00:00Z")!!
            runCurrent()
            vm.openConversation(63, "Second", currentUserId = 1)
            transport.events.emit(ChatServerEvent.Error(MessageSendRequestId.encode(62, message.clientMessageId), "BLOCKED", "denied"))
            runCurrent()
            assertEquals(63L, vm.uiState.value.conversationId)
            assertTrue(vm.uiState.value.messages.isEmpty())
            assertEquals(MessageDeliveryStatus.FAILED, cache.getMessages(62).single().deliveryStatus)
            assertEquals("BLOCKED", cache.getMessages(62).single().sendFailureCode)
        } finally { store.clear(); Dispatchers.resetMain() }
    }

    private class Transport : ChatRealtimeTransport {
        override val connectionState = MutableStateFlow(WsConnectionState.CONNECTED)
        override val events = MutableSharedFlow<ChatServerEvent>()
        val sent = mutableListOf<String>()
        override fun connect(wsUrl: String, accessToken: String) {}
        override fun disconnect() {}
        override fun sendMessage(clientMessageId: String, conversationId: Long, content: String, type: MessageType,
            replyToId: Long?, mediaRef: Long?, metadataJson: String?): Boolean { sent += clientMessageId; return true }
        override fun sendTyping(conversationId: Long, isTyping: Boolean) = true
        override fun sendReceipt(conversationId: Long, messageId: Long, status: MessageDeliveryStatus) = true
    }
    private class Cache : ChatLocalCache {
        private val messages = mutableMapOf<Long, List<MessageUiModel>>()
        override suspend fun saveMessages(conversationId: Long, messages: List<MessageUiModel>) { this.messages[conversationId] = messages }
        override suspend fun getMessages(conversationId: Long) = messages[conversationId].orEmpty()
        override suspend fun saveConversations(conversations: List<ConversationUiModel>) {}
        override suspend fun getConversations() = emptyList<ConversationUiModel>()
        override suspend fun clear() { messages.clear() }
    }
}
