package vn.edu.hcmute.androidchat.feature.contacts

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import vn.edu.hcmute.androidchat.feature.contacts.data.RecentContactHistory
import vn.edu.hcmute.androidchat.feature.contacts.data.RecentContactRef
import vn.edu.hcmute.androidchat.feature.contacts.data.visitedContacts
import org.junit.Test
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.NonCancellable
import vn.edu.hcmute.androidchat.core.session.SessionViewModels
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModel
import vn.edu.hcmute.androidchat.feature.contacts.model.orderedFriends
import vn.edu.hcmute.androidchat.feature.auth.data.AuthHttpException
import vn.edu.hcmute.androidchat.feature.auth.model.User
import vn.edu.hcmute.androidchat.feature.contacts.data.ContactsRepository
import vn.edu.hcmute.androidchat.feature.contacts.model.FriendRequest
import vn.edu.hcmute.androidchat.feature.contacts.model.FriendRequestDirection
import vn.edu.hcmute.androidchat.feature.contacts.model.FriendRequestStatus
import vn.edu.hcmute.androidchat.feature.contacts.model.PhoneDiscoverySettings
import vn.edu.hcmute.androidchat.feature.contacts.model.UserSearchPage
import vn.edu.hcmute.androidchat.feature.contacts.viewmodel.ContactsUiState
import vn.edu.hcmute.androidchat.feature.contacts.viewmodel.ContactRelationship
import vn.edu.hcmute.androidchat.feature.contacts.viewmodel.relationshipTo
import vn.edu.hcmute.androidchat.feature.contacts.viewmodel.ContactsViewModel

class ContactsViewModelTest {
    @Test fun profileQrProofIsUsedEvenWithoutSearchResultsAndDoesNotLeakToNextTarget() {
        val repo=FakeContactsRepository()
        val vm=ContactsViewModel(repo,Dispatchers.Unconfined)
        vm.sendFriendRequest(2,"qr-proof-for-two")
        assertEquals("qr-proof-for-two",repo.lastDiscoveryProof)
        vm.sendFriendRequest(3)
        assertNull(repo.lastDiscoveryProof)
        assertEquals(listOf(2L,3L),repo.sentTargetIds)
    }

    @Test fun profileRelationshipUsesCurrentRequestsBlocksAndConfirmedFriendship() {
        val me=user(1,"me","Me")
        val peer=user(2,"peer","Peer")
        val loaded=ContactsUiState(hasLoadedConnections=true)
        assertEquals(ContactRelationship.UNKNOWN,ContactsUiState().relationshipTo(2))
        assertEquals(ContactRelationship.STRANGER,loaded.relationshipTo(2))
        assertEquals(ContactRelationship.INCOMING,loaded.copy(incomingRequests=listOf(request("in",peer,me))).relationshipTo(2))
        assertEquals(ContactRelationship.OUTGOING,loaded.copy(outgoingRequests=listOf(request("out",me,peer))).relationshipTo(2))
        val friend=loaded.copy(friends=listOf(peer))
        assertEquals(ContactRelationship.FRIEND,friend.relationshipTo(2))
        assertEquals(ContactRelationship.UNKNOWN,friend.copy(isLoadingConnections=true).relationshipTo(2))
        assertEquals(ContactRelationship.UNKNOWN,friend.copy(connectionsLoadErrorMessage="network_unavailable").relationshipTo(2))
        assertEquals(ContactRelationship.BLOCKED,friend.copy(blockedUsers=listOf(peer)).relationshipTo(2))
    }

    @Test fun realtimeRefreshSupersedesAnInFlightConnectionsSnapshot() {
        val old = CompletableDeferred<List<User>>()
        val repo = FakeContactsRepository().apply { friendsDeferred = old }
        val vm = ContactsViewModel(repo, Dispatchers.Unconfined)
        vm.loadConnections()
        assertTrue(vm.uiState.value.isLoadingConnections)
        val peer = user(2, "new_friend", "New friend")
        repo.friendsDeferred = null
        repo.friends = listOf(peer)
        vm.refreshConnections()
        assertEquals(listOf(peer), vm.uiState.value.friends)
        old.complete(emptyList())
        assertEquals(listOf(peer), vm.uiState.value.friends)
        assertFalse(vm.uiState.value.isLoadingConnections)
    }

    @Test fun largePhoneSyncRetainsProgressAcrossRateLimitWindows() {
        var now = 0L
        val waits = mutableListOf<Long>()
        val pacer = vn.edu.hcmute.androidchat.feature.contacts.sync.PhoneLookupPacer(
            { now }, { waits += it; now += it })
        val repository = FakeContactsRepository()
        val vm = ContactsViewModel(repository, Dispatchers.Unconfined, phoneLookupPacer = pacer)
        vm.grantPhoneContactsSyncConsent(true, true)
        vm.syncPhoneContacts((0 until 70).map { "+849${10000000 + it}" })
        assertEquals(70, repository.phoneLookupCalls.size)
        assertEquals(70, vm.uiState.value.phoneContactsProcessedCount)
        assertTrue(vm.uiState.value.hasSyncedPhoneContacts)
        assertEquals(listOf(60_000L), waits)
    }

    @Test fun retryPhoneSyncSkipsNumbersAlreadyCompleted() {
        val repository = FakeContactsRepository()
        val first = "+84912345678"
        val second = "+84901234567"
        repository.phoneLookupResults[second] = AuthHttpException(500)
        val vm = ContactsViewModel(repository, Dispatchers.Unconfined)
        vm.grantPhoneContactsSyncConsent(true, true)
        vm.syncPhoneContacts(listOf(first, second))
        assertEquals(1, vm.uiState.value.phoneContactsProcessedCount)
        repository.phoneLookupResults.remove(second)
        vm.grantPhoneContactsSyncConsent(true, true)
        vm.syncPhoneContacts(listOf(first, second))
        assertEquals(listOf(first, second, second), repository.phoneLookupCalls)
        assertEquals(2, vm.uiState.value.phoneContactsProcessedCount)
        assertTrue(vm.uiState.value.hasSyncedPhoneContacts)
    }

    @Test fun selectedDiscoveryProofDoesNotSurviveIntoAnotherAccountController() {
        val found=user(2L,"proof_peer","Proof peer").copy(discoveryToken="unit-owner-one-proof")
        val repo=FakeContactsRepository().apply {searchResult=UserSearchPage(listOf(found),null,false)}
        val first=ContactsViewModel(repo,Dispatchers.Unconfined,ownerUserId=1L)
        first.onQueryChanged("proof");first.searchUsers();first.sendFriendRequest(2L)
        assertEquals("unit-owner-one-proof",repo.lastDiscoveryProof)
        val second=ContactsViewModel(repo,Dispatchers.Unconfined,ownerUserId=3L)
        second.sendFriendRequest(2L)
        assertNull(repo.lastDiscoveryProof)
    }

    @Test
    fun invalidSearchDoesNotCallRepositoryAndNoMatchesAreRepresented() {
        val repository = FakeContactsRepository()
        val viewModel = ContactsViewModel(repository, Dispatchers.Unconfined)

        viewModel.onQueryChanged("a")
        viewModel.searchUsers()
        assertEquals(0, repository.searchCalls)
        assertEquals("invalid_search_query", viewModel.uiState.value.errorMessage)

        repository.searchResult = UserSearchPage(emptyList(), null, false)
        viewModel.onQueryChanged("nobody")
        viewModel.searchUsers()
        assertTrue(viewModel.uiState.value.hasSearched)
        assertTrue(viewModel.uiState.value.users.isEmpty())
        assertNull(viewModel.uiState.value.errorMessage)
    }

    @Test
    fun searchAppendsNextCursorPageWithoutDuplicates() {
        val first = user(2L, "huy_two", "Huy Two")
        val second = user(3L, "huy_three", "Huy Three")
        val repository = FakeContactsRepository().apply {
            pages += UserSearchPage(listOf(first), "cursor-2", true)
            pages += UserSearchPage(listOf(first, second), null, false)
        }
        val viewModel = ContactsViewModel(repository, Dispatchers.Unconfined)
        viewModel.onQueryChanged("huy")

        viewModel.searchUsers()
        viewModel.loadNextPage()

        assertEquals(listOf(first, second), viewModel.uiState.value.users)
        assertFalse(viewModel.uiState.value.hasMore)
        assertEquals(listOf(null, "cursor-2"), repository.cursors)
    }

    @Test
    fun loadConnectionsExposesFriendsRequestsAndPhoneDiscovery() {
        val friend = user(3L, "friend", "Friend")
        val incoming = request("in-1", sender = friend)
        val outgoing = request("out-1", sender = user(1L, "me", "Me"), recipient = friend)
        val repository = FakeContactsRepository().apply {
            friends = listOf(friend)
            requests[FriendRequestDirection.INCOMING] = listOf(incoming)
            requests[FriendRequestDirection.OUTGOING] = listOf(outgoing)
            blockedUsers = listOf(user(4L, "blocked", "Blocked"))
            phoneDiscoverySettings = PhoneDiscoverySettings(phoneVerified = true, discoverable = false)
        }
        val viewModel = ContactsViewModel(repository, Dispatchers.Unconfined)

        viewModel.loadConnections()

        assertTrue(viewModel.uiState.value.hasLoadedConnections)
        assertEquals(listOf(friend), viewModel.uiState.value.friends)
        assertEquals(listOf(incoming), viewModel.uiState.value.incomingRequests)
        assertEquals(listOf(outgoing), viewModel.uiState.value.outgoingRequests)
        assertEquals(repository.blockedUsers, viewModel.uiState.value.blockedUsers)
        assertEquals(repository.phoneDiscoverySettings, viewModel.uiState.value.phoneDiscovery)
        assertFalse(viewModel.uiState.value.isLoadingConnections)
    }

    @Test
    fun loadConnectionsExposesLoadingUntilRepositoryResponds() {
        val deferredFriends = CompletableDeferred<List<User>>()
        val friend = user(3L, "friend", "Friend")
        val repository = FakeContactsRepository().apply { friendsDeferred = deferredFriends }
        val viewModel = ContactsViewModel(repository, Dispatchers.Unconfined)

        viewModel.loadConnections()

        assertTrue(viewModel.uiState.value.isLoadingConnections)
        assertFalse(viewModel.uiState.value.hasLoadedConnections)

        deferredFriends.complete(listOf(friend))

        assertFalse(viewModel.uiState.value.isLoadingConnections)
        assertTrue(viewModel.uiState.value.hasLoadedConnections)
        assertEquals(listOf(friend), viewModel.uiState.value.friends)
    }

    @Test
    fun loadConnectionsFailureCanBeRetriedWithoutReadingContacts() {
        val repository = FakeContactsRepository().apply {
            friendsFailure = AuthHttpException(503)
        }
        val viewModel = ContactsViewModel(repository, Dispatchers.Unconfined)

        viewModel.loadConnections()

        assertFalse(viewModel.uiState.value.hasLoadedConnections)
        assertFalse(viewModel.uiState.value.isLoadingConnections)
        assertEquals("service_unavailable", viewModel.uiState.value.connectionsLoadErrorMessage)
        assertNull(viewModel.uiState.value.errorMessage)
        assertTrue(repository.phoneLookupCalls.isEmpty())

        viewModel.loadConnections()

        assertTrue(viewModel.uiState.value.hasLoadedConnections)
        assertNull(viewModel.uiState.value.connectionsLoadErrorMessage)
        assertNull(viewModel.uiState.value.errorMessage)
    }

    @Test
    fun blockingUserRemovesConnectionsAndSearchMatchesThenUnblockRemovesPrivacyEntry() {
        val target = user(5L, "target", "Target")
        val me = user(1L, "me", "Me")
        val repository = FakeContactsRepository().apply {
            friends = listOf(target)
            requests[FriendRequestDirection.INCOMING] = listOf(request("in-target", sender = target, recipient = me))
            requests[FriendRequestDirection.OUTGOING] = listOf(
                request("out-target", sender = me, recipient = target),
                request("rejected-history", sender = me, recipient = target, status = FriendRequestStatus.REJECTED)
            )
            searchResult = UserSearchPage(listOf(target), null, false)
        }
        val viewModel = ContactsViewModel(repository, Dispatchers.Unconfined)
        viewModel.loadConnections()
        viewModel.onQueryChanged("tar")
        viewModel.searchUsers()
        assertEquals(listOf(target), viewModel.uiState.value.users)

        viewModel.blockUser(target)

        assertEquals(listOf(target.id), repository.blockedUserIds)
        assertEquals(listOf(target), viewModel.uiState.value.blockedUsers)
        assertTrue(viewModel.uiState.value.friends.isEmpty())
        assertTrue(viewModel.uiState.value.incomingRequests.isEmpty())
        assertTrue(viewModel.uiState.value.outgoingRequests.isEmpty())
        assertTrue(repository.requests.values.flatten().any { it.id == "out-target" && it.status == FriendRequestStatus.CANCELED })
        assertTrue(repository.requests.values.flatten().any { it.id == "rejected-history" && it.status == FriendRequestStatus.REJECTED })
        assertTrue(viewModel.uiState.value.users.isEmpty())
        assertNull(viewModel.uiState.value.errorMessage)

        viewModel.unblockUser(target.id)

        assertEquals(listOf(target.id), repository.unblockedUserIds)
        assertTrue(viewModel.uiState.value.blockedUsers.isEmpty())
        assertEquals(listOf(target), viewModel.uiState.value.friends)
        assertTrue(viewModel.uiState.value.incomingRequests.isEmpty())
        assertTrue(viewModel.uiState.value.outgoingRequests.isEmpty())
        assertTrue(viewModel.uiState.value.incomingRequests.all { it.status == FriendRequestStatus.PENDING })
        assertTrue(viewModel.uiState.value.outgoingRequests.all { it.status == FriendRequestStatus.PENDING })
        assertNull(viewModel.uiState.value.errorMessage)
    }

    @Test
    fun friendRequestActionsUpdateTheConnectionState() {
        val me = user(1L, "me", "Me")
        val sender = user(2L, "sender", "Sender")
        val recipient = user(3L, "recipient", "Recipient")
        val incoming = request("incoming-1", sender = sender, recipient = me)
        val outgoing = request("outgoing-1", sender = me, recipient = recipient)
        val repository = FakeContactsRepository().apply {
            requests[FriendRequestDirection.INCOMING] = listOf(incoming)
            requests[FriendRequestDirection.OUTGOING] = listOf(outgoing)
            sendRequestResult = request("new-1", sender = me, recipient = recipient)
            updatedRequest = incoming.copy(status = FriendRequestStatus.ACCEPTED, respondedAt = "2026-11-14T00:00:00Z")
        }
        val viewModel = ContactsViewModel(repository, Dispatchers.Unconfined)
        viewModel.loadConnections()

        viewModel.sendFriendRequest(recipient.id)
        assertTrue(viewModel.uiState.value.outgoingRequests.any { it.id == "new-1" })

        viewModel.acceptRequest("incoming-1")
        assertTrue(viewModel.uiState.value.incomingRequests.isEmpty())
        assertTrue(viewModel.uiState.value.friends.any { it.id == sender.id })

        val secondIncoming = request("incoming-2", sender = recipient, recipient = me)
        repository.requests[FriendRequestDirection.INCOMING] = listOf(secondIncoming)
        viewModel.loadConnections()
        repository.updatedRequest = secondIncoming.copy(status = FriendRequestStatus.REJECTED)
        viewModel.rejectRequest("incoming-2")
        assertTrue(viewModel.uiState.value.incomingRequests.isEmpty())

        viewModel.cancelRequest("outgoing-1")
        assertFalse(viewModel.uiState.value.outgoingRequests.any { it.id == "outgoing-1" })
        assertEquals(listOf(recipient.id), repository.sentTargetIds)
        assertEquals(listOf("incoming-1"), repository.acceptedIds)
        assertEquals(listOf("incoming-2"), repository.rejectedIds)
        assertEquals(listOf("outgoing-1"), repository.canceledIds)
    }

    @Test
    fun friendRequestRejectsInvalidTargetWithoutCallingRepository() {
        val repository = FakeContactsRepository()
        val viewModel = ContactsViewModel(repository, Dispatchers.Unconfined)

        viewModel.sendFriendRequest(0L)

        assertTrue(repository.sentTargetIds.isEmpty())
        assertEquals("invalid_friend_request_target", viewModel.uiState.value.errorMessage)
    }

    @Test
    fun unverifiedPhoneCannotBeMadeDiscoverable() {
        val repository = FakeContactsRepository().apply {
            phoneDiscoverySettings = PhoneDiscoverySettings(phoneVerified = false, discoverable = false)
        }
        val viewModel = ContactsViewModel(repository, Dispatchers.Unconfined)
        viewModel.loadConnections()

        viewModel.setPhoneDiscoverable(true)

        assertEquals(0, repository.phoneDiscoveryUpdateCalls)
        assertEquals("phone_not_verified", viewModel.uiState.value.errorMessage)
        viewModel.setPhoneDiscoverable(false)
        assertEquals(1, repository.phoneDiscoveryUpdateCalls)
        assertFalse(viewModel.uiState.value.phoneDiscovery!!.discoverable)
    }

    @Test
    fun phoneVerificationNormalizesPhoneAndUpdatesPrivacyStateOnlyAfterCodeIsAccepted() {
        val repository = FakeContactsRepository().apply {
            phoneDiscoverySettings = PhoneDiscoverySettings(phoneVerified = false, discoverable = false)
        }
        val viewModel = ContactsViewModel(repository, Dispatchers.Unconfined)

        viewModel.onVerificationPhoneChanged("0912 345 678")
        viewModel.requestPhoneVerification()
        assertEquals(listOf("+84912345678"), repository.phoneVerificationRequests)
        assertTrue(viewModel.uiState.value.phoneVerificationCodeRequested)
        assertEquals("123456", viewModel.uiState.value.developmentPhoneVerificationCode)
        assertFalse(viewModel.uiState.value.phoneDiscovery?.phoneVerified == true)

        viewModel.onVerificationCodeChanged("123")
        viewModel.verifyPhone()
        assertTrue(repository.phoneVerificationCodes.isEmpty())
        assertEquals("phone_verification_invalid_code", viewModel.uiState.value.errorMessage)

        viewModel.onVerificationCodeChanged("123456")
        viewModel.verifyPhone()
        assertEquals(listOf("+84912345678" to "123456"), repository.phoneVerificationCodes)
        assertTrue(viewModel.uiState.value.phoneDiscovery!!.phoneVerified)
        assertFalse(viewModel.uiState.value.phoneDiscovery!!.discoverable)
        assertFalse(viewModel.uiState.value.phoneVerificationCodeRequested)
    }

    @Test
    fun phoneContactSyncRequiresOneShotConsentNormalizesAndDeduplicatesBeforeRequests() {
        val matched = user(7L, "found", "Found")
        val repository = FakeContactsRepository().apply {
            phoneLookupResults["+84912345678"] = matched
            phoneLookupResults["+84901234567"] = AuthHttpException(404)
        }
        val viewModel = ContactsViewModel(repository, Dispatchers.Unconfined)
        val contacts = listOf("0912 345 678", "+84912345678", "0901-234-567", "not a number")

        viewModel.syncPhoneContacts(contacts)
        assertTrue(repository.phoneLookupCalls.isEmpty())
        assertEquals("contacts_consent_required", viewModel.uiState.value.errorMessage)

        viewModel.grantPhoneContactsSyncConsent(inAppConsentGranted = true, contactsPermissionGranted = false)
        assertEquals("contacts_permission_required", viewModel.uiState.value.errorMessage)
        viewModel.syncPhoneContacts(contacts)
        assertTrue(repository.phoneLookupCalls.isEmpty())
        assertEquals("contacts_consent_required", viewModel.uiState.value.errorMessage)

        viewModel.grantPhoneContactsSyncConsent(inAppConsentGranted = true, contactsPermissionGranted = true)
        viewModel.syncPhoneContacts(contacts)

        assertEquals(listOf("+84912345678", "+84901234567"), repository.phoneLookupCalls)
        assertEquals(listOf(matched), viewModel.uiState.value.phoneContactMatches)
        assertEquals(2, viewModel.uiState.value.phoneContactsProcessedCount)
        assertEquals(2, viewModel.uiState.value.phoneContactsTotalCount)
        assertEquals(1, viewModel.uiState.value.phoneContactsInvalidCount)
        assertTrue(viewModel.uiState.value.hasSyncedPhoneContacts)
        assertFalse(viewModel.uiState.value.phoneContactsSyncConsentGranted)
        assertFalse(viewModel.uiState.value.isSyncingPhoneContacts)

        viewModel.syncPhoneContacts(contacts)
        assertEquals(2, repository.phoneLookupCalls.size)
        assertEquals("contacts_consent_required", viewModel.uiState.value.errorMessage)
    }

    @Test
    fun phoneContactSyncFailureKeepsPartialResultsRetryableAndConsumesConsent() {
        val repository = FakeContactsRepository().apply {
            phoneLookupResults["+84912345678"] = AuthHttpException(500)
        }
        val viewModel = ContactsViewModel(repository, Dispatchers.Unconfined)
        val numbers = listOf("0912 345 678")

        viewModel.grantPhoneContactsSyncConsent(inAppConsentGranted = true, contactsPermissionGranted = true)
        viewModel.syncPhoneContacts(numbers)

        assertEquals(listOf("+84912345678"), repository.phoneLookupCalls)
        assertFalse(viewModel.uiState.value.phoneContactsSyncConsentGranted)
        assertFalse(viewModel.uiState.value.isSyncingPhoneContacts)
        assertFalse(viewModel.uiState.value.hasSyncedPhoneContacts)
        assertEquals("contacts_sync_failed", viewModel.uiState.value.errorMessage)

        repository.phoneLookupResults["+84912345678"] = user(7L, "found", "Found")
        viewModel.grantPhoneContactsSyncConsent(inAppConsentGranted = true, contactsPermissionGranted = true)
        viewModel.syncPhoneContacts(numbers)

        assertEquals(listOf("+84912345678", "+84912345678"), repository.phoneLookupCalls)
        assertEquals(listOf(user(7L, "found", "Found")), viewModel.uiState.value.phoneContactMatches)
        assertTrue(viewModel.uiState.value.hasSyncedPhoneContacts)
        assertNull(viewModel.uiState.value.errorMessage)
    }

    @Test
    fun emptyPhoneContactsCompleteWithoutNetworkOrPermissionLeak() {
        val repository = FakeContactsRepository()
        val viewModel = ContactsViewModel(repository, Dispatchers.Unconfined)

        viewModel.grantPhoneContactsSyncConsent(inAppConsentGranted = true, contactsPermissionGranted = true)
        viewModel.syncPhoneContacts(emptyList())

        assertTrue(viewModel.uiState.value.hasSyncedPhoneContacts)
        assertEquals(0, viewModel.uiState.value.phoneContactsTotalCount)
        assertEquals(0, viewModel.uiState.value.phoneContactsProcessedCount)
        assertFalse(viewModel.uiState.value.phoneContactsSyncConsentGranted)
        assertTrue(repository.phoneLookupCalls.isEmpty())
        assertNull(viewModel.uiState.value.errorMessage)
    }

    @Test fun historyWriteFailureDoesNotPreventAllowedUserNavigation() {
        val user=user(3,"demo03","Three")
        val repo=FakeContactsRepository().apply { searchResult=UserSearchPage(listOf(user),null,false) }
        val history=MemoryRecentHistory().apply { failWrites=true }
        val vm=ContactsViewModel(repo,Dispatchers.Unconfined,17,history)
        var opened=false;vm.visitSearchedUser(user) { opened=true }
        assertTrue(opened);assertTrue(vm.uiState.value.recentSaveFailed)
        assertFalse(vm.uiState.value.isSelectingUser)
    }

    @Test fun historyRemovalFailureDoesNotMaskSuccessfulBlock() {
        val user=user(3,"demo03","Three")
        val repo=FakeContactsRepository().apply { friends=listOf(user) }
        val vm=ContactsViewModel(repo,Dispatchers.Unconfined,17,MemoryRecentHistory().apply { failWrites=true })
        vm.loadConnections();vm.blockUser(user)
        assertTrue(vm.uiState.value.friends.isEmpty());assertTrue(vm.uiState.value.blockedUsers.any { it.id==3L })
        assertNull(vm.uiState.value.errorMessage);assertTrue(vm.uiState.value.recentSaveFailed)
    }

    @Test fun recentReferencesAreBoundedDistinctAndNewestFirst() {
        var refs = emptyList<RecentContactRef>()
        for (i in 1L..20L) refs = visitedContacts(refs, RecentContactRef(i,"user_$i"))
        assertEquals(12, refs.size); assertEquals(20L, refs.first().id)
        refs = visitedContacts(refs, RecentContactRef(15,"user_15"))
        assertEquals(15L, refs.first().id); assertEquals(12, refs.map { it.id }.distinct().size)
        assertEquals(refs, visitedContacts(refs, RecentContactRef(-1,"invalid")))
    }

    @Test fun resultsDoNotBecomeHistoryUntilExplicitlySelectedAndOwnerListsAreSeparate() = runBlocking {
        val a = user(3,"demo03","Demo Three")
        val b = user(4,"demo04","Demo Four")
        val repo = FakeContactsRepository().apply { searchResult = UserSearchPage(listOf(a),null,false) }
        val history = MemoryRecentHistory()
        val vm = ContactsViewModel(repo,Dispatchers.Unconfined,17,history)
        vm.onQueryChanged("demo03");vm.searchUsers()
        assertTrue(history.read(17).isEmpty())
        var selected: Long? = null
        vm.visitSearchedUser(a) { selected=it.id }
        assertEquals(3L,selected)
        vm.visitSearchedUser(a) { }
        assertEquals(listOf(3L),history.read(17).map { it.id })
        repo.searchResult=UserSearchPage(listOf(b),null,false)
        vm.visitSearchedUser(b) { }
        assertEquals(listOf(4L,3L),history.read(17).map { it.id })
        assertTrue(history.read(18).isEmpty())
    }

    @Test fun recentsRefreshMetadataAndRemoveNoLongerPublicUsers() = runBlocking {
        val history=MemoryRecentHistory();history.visit(17,RecentContactRef(3,"demo03"))
        val fresh=user(3,"demo03","New public name").copy(avatarUrl="/new-avatar")
        val repo=FakeContactsRepository().apply { searchResult=UserSearchPage(listOf(fresh),null,false) }
        val vm=ContactsViewModel(repo,Dispatchers.Unconfined,17,history)
        vm.loadRecentContacts()
        assertEquals(listOf(fresh),vm.uiState.value.recentContacts)
        repo.searchResult=UserSearchPage(emptyList(),null,false)
        vm.loadRecentContacts()
        assertTrue(vm.uiState.value.recentContacts.isEmpty());assertTrue(history.read(17).isEmpty())
    }

    @Test fun selectingNoLongerPublicRecentDoesNotNavigateOrSubstituteAnotherMatch() = runBlocking {
        val history=MemoryRecentHistory();history.visit(17,RecentContactRef(3,"demo03"))
        val repo=FakeContactsRepository().apply { searchResult=UserSearchPage(listOf(user(4,"demo03_other","Other public match")),null,false) }
        val vm=ContactsViewModel(repo,Dispatchers.Unconfined,17,history)
        var opened=false
        vm.visitSearchedUser(user(3,"demo03","Previously visible")) { opened=true }
        assertFalse(opened);assertTrue(history.read(17).isEmpty())
        assertEquals("user_not_found",vm.uiState.value.errorMessage)
    }

    @Test fun recentNetworkFailureHidesStaleMetadataButDoesNotEraseReferences() = runBlocking {
        val history=MemoryRecentHistory();history.visit(17,RecentContactRef(3,"demo03"))
        val repo=FakeContactsRepository().apply { searchResult=UserSearchPage(listOf(user(3,"demo03","Name")),null,false) }
        val vm=ContactsViewModel(repo,Dispatchers.Unconfined,17,history)
        vm.loadRecentContacts();assertEquals(1,vm.uiState.value.recentContacts.size)
        repo.searchFailure=AuthHttpException(503);vm.loadRecentContacts()
        assertTrue(vm.uiState.value.recentLoadError);assertTrue(vm.uiState.value.recentContacts.isEmpty())
        assertEquals(1,history.read(17).size)
    }

    @Test fun changedQueryCancelsOldSelectionWithoutRecordingOrNavigating() = runBlocking {
        val late=CompletableDeferred<UserSearchPage>()
        val repo=FakeContactsRepository().apply { searchDeferred=late }
        val history=MemoryRecentHistory();val vm=ContactsViewModel(repo,Dispatchers.Unconfined,17,history)
        var opened=false
        vm.visitSearchedUser(user(3,"demo03","Three")) { opened=true }
        vm.onQueryChanged("")
        late.complete(UserSearchPage(listOf(user(3,"demo03","Three")),null,false))
        assertFalse(opened);assertTrue(history.read(17).isEmpty())
    }

    @Test fun lateRecentResponseFromClearedSessionCannotAppearInAnotherAccount() = runBlocking<Unit> {
        val history=MemoryRecentHistory();history.visit(17,RecentContactRef(3,"demo03"))
        val late=CompletableDeferred<UserSearchPage>();val repo=FakeContactsRepository().apply { searchDeferred=late }
        val sessions=SessionViewModels()
        fun factory(id:Long)=object:ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST") override fun <T:ViewModel> create(modelClass:Class<T>):T = ContactsViewModel(repo,Dispatchers.Unconfined,id,history) as T
        }
        sessions.bind("a",17);val a=sessions.get(ContactsViewModel::class.java){factory(17)}
        a.loadRecentContacts();assertTrue(a.uiState.value.isLoadingRecent)
        sessions.bind("b",18);val b=sessions.get(ContactsViewModel::class.java){factory(18)}
        b.loadRecentContacts()
        late.complete(UserSearchPage(listOf(user(3,"demo03","Three")),null,false))
        assertTrue(b.uiState.value.recentContacts.isEmpty());assertEquals("",b.uiState.value.query)
        sessions.bind(null,null)
    }

    @Test fun inFlightRefreshCannotReinsertAnUnfriendedUser() {
        val peer = user(2,"peer","Peer")
        val repo = FakeContactsRepository().apply { friends = listOf(peer) }
        val vm = ContactsViewModel(repo, Dispatchers.Unconfined)
        vm.loadConnections()
        val old = CompletableDeferred<List<User>>()
        repo.friendsDeferred = old; vm.loadConnections()
        assertTrue(vm.uiState.value.isLoadingConnections)
        vm.unfriend(peer.id)
        old.complete(listOf(peer))
        assertTrue(vm.uiState.value.friends.isEmpty())
        assertFalse(vm.uiState.value.isLoadingConnections)
    }

    @Test fun unfriendFailureKeepsFriendThenRetryRemovesOnlyTarget() {
        val peer = user(2, "peer", "Peer")
        val other = user(3, "other", "Other")
        val repo = FakeContactsRepository().apply { friends = listOf(peer, other); unfriendFailure = AuthHttpException(503) }
        val vm = ContactsViewModel(repo, Dispatchers.Unconfined)
        vm.loadConnections(); vm.unfriend(peer.id)
        assertEquals(listOf(peer, other), vm.uiState.value.friends)
        assertEquals("service_unavailable", vm.uiState.value.errorMessage)
        repo.unfriendFailure = null; vm.unfriend(peer.id)
        assertEquals(listOf(other), vm.uiState.value.friends)
        assertTrue(repo.blockedUserIds.isEmpty())
    }

    @Test fun sessionBoundaryCancelsOldWorkAndDoesNotReuseStateEvenForSameUser() = runBlocking<Unit> {
        val late = CompletableDeferred<UserSearchPage>()
        val repo = FakeContactsRepository().apply { searchDeferred = late }
        val sessions = SessionViewModels()
        fun factory(repository: FakeContactsRepository) = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST") override fun <T : ViewModel> create(c: Class<T>): T = ContactsViewModel(repository, Dispatchers.Unconfined) as T
        }
        sessions.bind("session-a", 17)
        val a = sessions.get(ContactsViewModel::class.java) { factory(repo) }
        a.onQueryChanged("demo10"); a.searchUsers()
        assertTrue(a.uiState.value.isLoading)
        sessions.bind(null, null); sessions.bind("session-b", 18)
        val b = sessions.get(ContactsViewModel::class.java) { factory(FakeContactsRepository()) }
        assertEquals("", b.uiState.value.query)
        assertTrue(b.uiState.value.users.isEmpty()); assertTrue(b.uiState.value.friends.isEmpty())
        late.complete(UserSearchPage(listOf(user(26, "demo10", "Old account result")), null, false))
        assertTrue(b.uiState.value.users.isEmpty())
        sessions.bind("session-c", 17)
        val aAgain = sessions.get(ContactsViewModel::class.java) { factory(FakeContactsRepository()) }
        assertEquals("", aAgain.uiState.value.query)
        assertTrue(aAgain !== a)
        sessions.bind(null, null)
    }

    @Test fun changedQueryRejectsLateNonCancellableResponse() = runBlocking {
        val late = CompletableDeferred<UserSearchPage>()
        val repo = FakeContactsRepository().apply { searchDeferred = late }
        val vm = ContactsViewModel(repo, Dispatchers.Unconfined)
        vm.onQueryChanged("old"); vm.searchUsers()
        repo.searchDeferred = null
        vm.onQueryChanged("new"); vm.searchUsers()
        late.complete(UserSearchPage(listOf(user(4, "old", "Old")), null, false))
        assertEquals("new", vm.uiState.value.query); assertTrue(vm.uiState.value.users.isEmpty())
        assertFalse(vm.uiState.value.isLoading)
    }

    @Test fun unifiedSearchUsesPrivacyCheckedPhoneEndpointAndDeduplicatesNames() {
        val repo = FakeContactsRepository()
        val vm = ContactsViewModel(repo, Dispatchers.Unconfined)
        repo.phoneLookupResults["+84912345678"] = AuthHttpException(404)
        vm.onQueryChanged("0912345678"); vm.searchUsers()
        assertTrue(vm.uiState.value.users.isEmpty()); assertEquals(0, repo.searchCalls)
        assertEquals(listOf("+84912345678"), repo.phoneLookupCalls)
        val peer = user(2, "peer", "Peer")
        repo.searchResult = UserSearchPage(listOf(peer, peer), null, false)
        vm.onQueryChanged("peer"); vm.searchUsers()
        assertEquals(listOf(peer), vm.uiState.value.users)
    }

    @Test fun vietnameseFriendOrderHasStableUsernameAndIdTieBreakersAndFallback() {
        val users = listOf(user(4,"z","Zoe"),user(2,"b","An"),user(3,"a","an"),user(5,"binh",""),user(6,"d","Đạt"))
        assertEquals(listOf(3L,2L,5L,6L,4L), orderedFriends(users).map { it.id })
        assertEquals(orderedFriends(users), orderedFriends(users.reversed()))
    }

    @Test
    fun invalidPhoneSearchDoesNotReachRepository() {
        val repository = FakeContactsRepository()
        val viewModel = ContactsViewModel(repository, Dispatchers.Unconfined)
        viewModel.onPhoneChanged("1234")

        viewModel.findByPhone()

        assertTrue(repository.phoneLookupCalls.isEmpty())
        assertEquals("invalid_phone", viewModel.uiState.value.errorMessage)
    }
}

private class FakeContactsRepository : ContactsRepository {
    var lastDiscoveryProof:String?=null
    override suspend fun sendDiscoveredFriendRequest(targetUserId:Long,proof:String?):FriendRequest {lastDiscoveryProof=proof;return sendFriendRequest(targetUserId)}
    var searchDeferred: CompletableDeferred<UserSearchPage>? = null
    var unfriendFailure: Exception? = null
    var searchFailure: Exception? = null
    var searchCalls = 0
    var searchResult = UserSearchPage(emptyList(), null, false)
    var friends: List<User> = emptyList()
    var friendsFailure: Exception? = null
    var friendsDeferred: CompletableDeferred<List<User>>? = null
    var blockedUsers: List<User> = emptyList()
    val blockedUserIds = mutableListOf<Long>()
    val unblockedUserIds = mutableListOf<Long>()
    val requests = mutableMapOf<FriendRequestDirection, List<FriendRequest>>()
    var phoneDiscoverySettings = PhoneDiscoverySettings(phoneVerified = true, discoverable = false)
    var phoneDiscoveryUpdateCalls = 0
    val phoneVerificationRequests = mutableListOf<String>()
    val phoneVerificationCodes = mutableListOf<Pair<String, String>>()
    var sendRequestResult = request("sent", user(1L, "me", "Me"), user(2L, "target", "Target"))
    var updatedRequest = request("updated", user(2L, "sender", "Sender"))
    val sentTargetIds = mutableListOf<Long>()
    val acceptedIds = mutableListOf<String>()
    val rejectedIds = mutableListOf<String>()
    val canceledIds = mutableListOf<String>()
    val phoneLookupCalls = mutableListOf<String>()
    val phoneLookupResults = mutableMapOf<String, Any>()
    val pages = ArrayDeque<UserSearchPage>()
    val cursors = mutableListOf<String?>()

    override suspend fun searchUsers(query: String, cursor: String?, limit: Int): UserSearchPage {
        searchFailure?.let { throw it }
        searchDeferred?.let { return withContext(NonCancellable) { it.await() } }
        searchCalls += 1
        cursors += cursor
        return if (pages.isEmpty()) searchResult else pages.removeFirst()
    }

    override suspend fun findUserByPhone(phone: String): User {
        phoneLookupCalls += phone
        return when (val result = phoneLookupResults[phone]) {
            is User -> result
            is Exception -> throw result
            else -> user(4L, "found_user", "Found User")
        }
    }

    override suspend fun getPhoneDiscoverySettings() = phoneDiscoverySettings

    override suspend fun setPhoneDiscoverable(discoverable: Boolean): PhoneDiscoverySettings {
        phoneDiscoveryUpdateCalls += 1
        return phoneDiscoverySettings.copy(discoverable = discoverable).also { phoneDiscoverySettings = it }
    }

    override suspend fun requestPhoneVerification(phone: String): String? {
        phoneVerificationRequests += phone
        return "123456"
    }

    override suspend fun verifyPhone(phone: String, code: String): PhoneDiscoverySettings {
        phoneVerificationCodes += phone to code
        return PhoneDiscoverySettings(phoneVerified = true, discoverable = false).also { phoneDiscoverySettings = it }
    }

    override suspend fun sendFriendRequest(targetUserId: Long): FriendRequest {
        sentTargetIds += targetUserId
        return sendRequestResult
    }

    override suspend fun loadFriendRequests(direction: FriendRequestDirection) = requests[direction].orEmpty()

    override suspend fun acceptRequest(requestId: String): FriendRequest {
        acceptedIds += requestId
        return updatedRequest
    }

    override suspend fun rejectRequest(requestId: String): FriendRequest {
        rejectedIds += requestId
        return updatedRequest
    }

    override suspend fun cancelRequest(requestId: String) {
        canceledIds += requestId
    }

    override suspend fun unfriendUser(userId: Long) { unfriendFailure?.let { throw it }; friends = friends.filterNot { it.id == userId } }
        override suspend fun loadFriends(): List<User> {
        friendsFailure?.let { failure ->
            friendsFailure = null
            throw failure
        }
        friendsDeferred?.let { deferred -> return deferred.await() }
        return friends.filterNot { friend -> blockedUsers.any { it.id == friend.id } }
    }

    override suspend fun loadBlockedUsers() = blockedUsers

    override suspend fun blockUser(userId: Long) {
        blockedUserIds += userId
        val blockedProfile = listOfNotNull(
            friends.firstOrNull { it.id == userId },
            sendRequestResult.sender,
            sendRequestResult.recipient
        ).firstOrNull { it.id == userId }
            ?: user(userId, "blocked_$userId", "Blocked $userId")
        blockedUsers = blockedUsers.filterNot { it.id == userId } + blockedProfile
        requests.keys.toList().forEach { direction ->
            requests[direction] = requests[direction].orEmpty().map { request ->
                if (
                    request.status == FriendRequestStatus.PENDING &&
                    (request.sender.id == userId || request.recipient.id == userId)
                ) {
                    request.copy(
                        status = FriendRequestStatus.CANCELED,
                        respondedAt = "2026-11-14T00:10:00Z"
                    )
                } else {
                    request
                }
            }
        }
    }

    override suspend fun unblockUser(userId: Long) {
        unblockedUserIds += userId
        blockedUsers = blockedUsers.filterNot { it.id == userId }
    }
}

private fun user(id: Long, username: String, displayName: String) =
    User(id = id, email = null, username = username, displayName = displayName)

private fun request(
    id: String,
    sender: User = user(2L, "sender", "Sender"),
    recipient: User = user(1L, "recipient", "Recipient"),
    status: FriendRequestStatus = FriendRequestStatus.PENDING
) = FriendRequest(
    id = id,
    sender = sender,
    recipient = recipient,
    status = status,
    createdAt = "2026-11-14T00:00:00Z",
    respondedAt = null
)

private class MemoryRecentHistory : RecentContactHistory {
    var failWrites=false
    private val refs=mutableMapOf<Long,List<RecentContactRef>>()
    override suspend fun read(ownerUserId:Long)=refs[ownerUserId].orEmpty()
    override suspend fun visit(ownerUserId:Long,selected:RecentContactRef) { if(failWrites)throw java.io.IOException("fixture storage full");refs[ownerUserId]=visitedContacts(read(ownerUserId),selected) }
    override suspend fun remove(ownerUserId:Long,targetUserId:Long) { if(failWrites)throw java.io.IOException("fixture storage full");refs[ownerUserId]=read(ownerUserId).filterNot { it.id==targetUserId } }
}
