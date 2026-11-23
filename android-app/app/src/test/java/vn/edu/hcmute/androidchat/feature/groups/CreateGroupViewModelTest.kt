package vn.edu.hcmute.androidchat.feature.groups

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import vn.edu.hcmute.androidchat.feature.chat.data.ChatApiService
import vn.edu.hcmute.androidchat.feature.chat.data.CursorPageResult
import vn.edu.hcmute.androidchat.feature.chat.model.ConversationType
import vn.edu.hcmute.androidchat.feature.chat.model.ConversationUiModel
import vn.edu.hcmute.androidchat.feature.chat.model.MessageUiModel
import vn.edu.hcmute.androidchat.feature.groups.model.GroupMemberUiModel
import vn.edu.hcmute.androidchat.feature.groups.model.GroupRole
import vn.edu.hcmute.androidchat.feature.groups.viewmodel.CreateGroupViewModel
import vn.edu.hcmute.androidchat.feature.groups.viewmodel.GroupMembersViewModel

@OptIn(ExperimentalCoroutinesApi::class)
class CreateGroupViewModelTest {
    @Test fun memberReadNeverDisplaysPreviousGroupOrFailedMembershipSnapshot() = runTest {
        val old=kotlinx.coroutines.CompletableDeferred<Result<List<GroupMemberUiModel>>>()
        val recent=kotlinx.coroutines.CompletableDeferred<Result<List<GroupMemberUiModel>>>()
        val base=FakeGroupChatApiService()
        val api=object:ChatApiService by base {
            override suspend fun listGroupMembers(baseUrl:String,accessToken:String,conversationId:Long):Result<List<GroupMemberUiModel>> = if(conversationId==11L)old.await()else recent.await()
        }
        val vm=GroupMembersViewModel(api);vm.setCurrentUserId(1)
        vm.loadMembers("qa","unit",11);vm.loadMembers("qa","unit",22)
        assertTrue(vm.uiState.value.members.isEmpty());assertTrue(vm.uiState.value.isLoading)
        recent.complete(Result.failure(IllegalStateException("403 synthetic membership denial")))
        old.complete(Result.success(listOf(GroupMemberUiModel(1,"Old private owner",GroupRole.OWNER))))
        assertEquals(22L,vm.uiState.value.conversationId);assertTrue(vm.uiState.value.members.isEmpty())
        assertFalse(vm.uiState.value.canManageMembers);assertFalse(vm.uiState.value.isLoading)
    }

    private val testDispatcher = UnconfinedTestDispatcher()

    @Before
    fun setupMain() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDownMain() {
        Dispatchers.resetMain()
    }

    @Test fun inFlightDoubleSubmitAndDepartureCannotNavigateWithOldResponse() = runTest {
        val api = FakeGroupChatApiService().apply { createGate = kotlinx.coroutines.CompletableDeferred() }
        val vm = CreateGroupViewModel(api)
        vm.onGroupNameChanged("Pending"); vm.toggleMemberSelection(2); vm.toggleMemberSelection(3)
        var navigations = 0
        vm.submitCreateGroup("http://localhost", "qa") { navigations++ }
        vm.submitCreateGroup("http://localhost", "qa") { navigations++ }
        assertEquals(1, api.createCalls)
        vm.discardDraft(); api.createGate!!.complete(Unit)
        assertEquals(0, navigations)
        assertTrue(vm.uiState.value.selectedMemberIds.isEmpty())
        vm.onGroupNameChanged("Pending"); vm.toggleMemberSelection(2); vm.toggleMemberSelection(3)
        vm.submitCreateGroup("http://localhost", "qa") { navigations++ }
        assertEquals(1, api.createCalls)
        assertTrue(vm.uiState.value.outcomeUncertain)
    }

    @Test fun confirmedRejectionRetainsDraftForRetryButUnknownTransportCannotDuplicate() = runTest {
        val api = FakeGroupChatApiService().apply { createFailure = vn.edu.hcmute.androidchat.feature.chat.data.ChatHttpException(400, "Invalid") }
        val vm = CreateGroupViewModel(api)
        vm.onGroupNameChanged("Retry"); vm.toggleMemberSelection(2); vm.toggleMemberSelection(3)
        vm.submitCreateGroup("http://localhost", "qa") {}
        assertTrue(vm.uiState.value.canCreateGroup)
        assertEquals("Retry", vm.uiState.value.groupName)
        api.createFailure = java.io.IOException("Unknown transport result")
        vm.submitCreateGroup("http://localhost", "qa") {}
        assertFalse(vm.uiState.value.canCreateGroup)
        assertTrue(vm.uiState.value.outcomeUncertain)
        assertEquals(2, api.createCalls)
    }

    @Test fun leavingFlowDiscardsNameSelectionsAndRetainsAvailableContacts() {
        val vm = CreateGroupViewModel()
        vm.setContacts(listOf(GroupMemberUiModel(2, "Synthetic")))
        vm.onGroupNameChanged("Unsubmitted"); vm.toggleMemberSelection(2); vm.toggleMemberSelection(3)
        vm.discardDraft()
        assertEquals("", vm.uiState.value.groupName)
        assertTrue(vm.uiState.value.selectedMemberIds.isEmpty())
        assertEquals(1, vm.uiState.value.availableContacts.size)
    }

    @Test
    fun groupCreationRequiresNonBlankNameAndAtLeastTwoSelectedPeers() {
        val vm = CreateGroupViewModel()
        assertFalse(vm.uiState.value.canCreateGroup)

        vm.onGroupNameChanged("Nhom Android")
        vm.toggleMemberSelection(1L)
        assertFalse(vm.uiState.value.canCreateGroup)

        vm.toggleMemberSelection(2L)
        assertTrue(vm.uiState.value.canCreateGroup)

        vm.toggleMemberSelection(1L)
        assertFalse(vm.uiState.value.canCreateGroup)
    }

    @Test
    fun submitCreateGroupCallsApiAndReturnsGroupConversation() = runTest {
        val fakeApi = FakeGroupChatApiService()
        val vm = CreateGroupViewModel(apiService = fakeApi)
        vm.onGroupNameChanged("UTE Mobile")
        vm.toggleMemberSelection(2L)
        vm.toggleMemberSelection(3L)

        var created: ConversationUiModel? = null
        vm.submitCreateGroup(baseUrl = "http://localhost:8080", accessToken = "tok") {
            created = it
        }

        assertEquals(ConversationType.GROUP, created?.type)
        assertEquals("UTE Mobile", created?.title)
        assertEquals(listOf(2L, 3L), fakeApi.lastMemberIds)
    }

    @Test
    fun groupMembersViewModelLoadsAddsUpdatesRoleAndRemovesMember() = runTest {
        val fakeApi = FakeGroupChatApiService()
        val vm = GroupMembersViewModel(apiService = fakeApi)

        vm.loadMembers("http://localhost:8080", "tok", conversationId = 500L)
        assertEquals(3, vm.uiState.value.members.size)

        vm.addMembers("http://localhost:8080", "tok", conversationId = 500L, userIds = listOf(4L))
        assertEquals(4, vm.uiState.value.members.size)

        vm.updateRole("http://localhost:8080", "tok", conversationId = 500L, targetUserId = 2L, newRole = GroupRole.ADMIN)
        assertEquals(GroupRole.ADMIN, vm.uiState.value.members.first { it.userId == 2L }.role)

        vm.removeMember("http://localhost:8080", "tok", conversationId = 500L, targetUserId = 3L)
        assertFalse(vm.uiState.value.members.any { it.userId == 3L })
    }

    @Test
    fun groupMembersViewModelComputesRolePermissionsAddableFriendsAndLeavesGroup() = runTest {
        val fakeApi = FakeGroupChatApiService()
        val vm = GroupMembersViewModel(apiService = fakeApi)
        vm.setCurrentUserId(1L)
        vm.loadMembers("http://localhost:8080", "tok", conversationId = 500L)
        assertEquals(GroupRole.OWNER, vm.uiState.value.currentUserRole)
        assertTrue(vm.uiState.value.canManageMembers)
        assertTrue(vm.uiState.value.canChangeRoles)

        vm.setAvailableFriends(
            listOf(
                GroupMemberUiModel(2L, "Peer 2"),
                GroupMemberUiModel(4L, "Lan Anh"),
                GroupMemberUiModel(5L, "Minh Tuan")
            )
        )
        assertEquals(listOf(4L, 5L), vm.uiState.value.addableFriends.map { it.userId })
        vm.onAddMemberQueryChanged("lan")
        assertEquals(listOf(4L), vm.uiState.value.addableFriends.map { it.userId })

        var leftCalled = false
        vm.leaveGroup("http://localhost:8080", "tok", conversationId = 500L, currentUserId = 2L) {
            leftCalled = true
        }
        assertTrue(leftCalled)
        assertTrue(vm.uiState.value.hasLeftGroup)
        assertFalse(vm.uiState.value.members.any { it.userId == 2L })
    }

    private class FakeGroupChatApiService : ChatApiService {
        var createGate: kotlinx.coroutines.CompletableDeferred<Unit>? = null
        var createFailure: Throwable? = null
        var createCalls = 0
        var lastMemberIds: List<Long> = emptyList()
        private val members = mutableListOf(
            GroupMemberUiModel(1L, "Owner", GroupRole.OWNER),
            GroupMemberUiModel(2L, "Peer 2", GroupRole.MEMBER),
            GroupMemberUiModel(3L, "Peer 3", GroupRole.MEMBER)
        )

        override suspend fun listConversations(baseUrl: String, accessToken: String, cursor: String?, limit: Int) =
            Result.success(CursorPageResult<ConversationUiModel>(emptyList(), null, false))

        override suspend fun createOrGetDirectConversation(baseUrl: String, accessToken: String, targetUserId: Long) =
            Result.failure<ConversationUiModel>(UnsupportedOperationException())

        override suspend fun listMessages(
            baseUrl: String,
            accessToken: String,
            conversationId: Long,
            currentUserId: Long,
            cursor: String?,
            limit: Int
        ) = Result.success(CursorPageResult<MessageUiModel>(emptyList(), null, false))

        override suspend fun createGroupConversation(
            baseUrl: String,
            accessToken: String,
            name: String,
            memberIds: List<Long>
        ): Result<ConversationUiModel> {
            createCalls++
            createGate?.await()
            createFailure?.let { return Result.failure(it) }
            lastMemberIds = memberIds
            return Result.success(
                ConversationUiModel(
                    id = 500L,
                    type = ConversationType.GROUP,
                    title = name,
                    lastMessagePreview = null,
                    lastMessageTime = "2026-11-13T11:30:00Z"
                )
            )
        }

        override suspend fun listGroupMembers(baseUrl: String, accessToken: String, conversationId: Long) =
            Result.success(members.toList())

        override suspend fun addGroupMembers(
            baseUrl: String,
            accessToken: String,
            conversationId: Long,
            userIds: List<Long>
        ): Result<List<GroupMemberUiModel>> {
            userIds.forEach { uid ->
                if (members.none { it.userId == uid }) {
                    members.add(GroupMemberUiModel(uid, "User #$uid", GroupRole.MEMBER))
                }
            }
            return Result.success(members.toList())
        }

        override suspend fun updateGroupMemberRole(
            baseUrl: String,
            accessToken: String,
            conversationId: Long,
            targetUserId: Long,
            role: GroupRole
        ): Result<GroupMemberUiModel> {
            val idx = members.indexOfFirst { it.userId == targetUserId }
            val updated = members[idx].copy(role = role)
            members[idx] = updated
            return Result.success(updated)
        }

        override suspend fun removeGroupMember(
            baseUrl: String,
            accessToken: String,
            conversationId: Long,
            targetUserId: Long
        ): Result<Unit> {
            members.removeAll { it.userId == targetUserId }
            return Result.success(Unit)
        }

        override suspend fun editMessage(baseUrl: String, accessToken: String, messageId: Long, currentUserId: Long, content: String) =
            Result.failure<MessageUiModel>(UnsupportedOperationException())

        override suspend fun recallMessage(baseUrl: String, accessToken: String, messageId: Long, currentUserId: Long) =
            Result.failure<MessageUiModel>(UnsupportedOperationException())

        override suspend fun forwardMessage(
            baseUrl: String,
            accessToken: String,
            sourceMessageId: Long,
            targetConversationId: Long,
            clientMessageId: String,
            currentUserId: Long
        ) = Result.failure<MessageUiModel>(UnsupportedOperationException())

        override suspend fun toggleReaction(baseUrl: String, accessToken: String, messageId: Long, emoji: String) =
            Result.success(emptyMap<String, Int>())

        override suspend fun searchMessages(
            baseUrl: String,
            accessToken: String,
            conversationId: Long?,
            query: String,
            currentUserId: Long,
            cursor: String?,
            limit: Int
        ) = Result.success(CursorPageResult<MessageUiModel>(emptyList(), null, false))

        override suspend fun setConversationPinned(baseUrl: String, accessToken: String, conversationId: Long, pinned: Boolean) =
            Result.failure<ConversationUiModel>(UnsupportedOperationException())

        override suspend fun listPinnedMessageIds(baseUrl: String, accessToken: String, conversationId: Long) =
            Result.success(emptyList<Long>())

        override suspend fun pinMessage(baseUrl: String, accessToken: String, conversationId: Long, messageId: Long) =
            Result.success(Unit)

        override suspend fun unpinMessage(baseUrl: String, accessToken: String, conversationId: Long, messageId: Long) =
            Result.success(Unit)
    }
}
