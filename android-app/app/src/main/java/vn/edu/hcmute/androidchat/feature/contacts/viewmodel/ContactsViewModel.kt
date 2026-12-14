package vn.edu.hcmute.androidchat.feature.contacts.viewmodel

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import vn.edu.hcmute.androidchat.feature.contacts.sync.PhoneLookupPacer
import vn.edu.hcmute.androidchat.feature.contacts.model.UserSearchPage
import vn.edu.hcmute.androidchat.feature.auth.data.AuthHttpException
import vn.edu.hcmute.androidchat.feature.auth.data.AuthNetworkException
import vn.edu.hcmute.androidchat.feature.auth.model.User
import vn.edu.hcmute.androidchat.feature.contacts.data.ContactsRepository
import vn.edu.hcmute.androidchat.feature.contacts.data.RecentContactHistory
import vn.edu.hcmute.androidchat.feature.contacts.data.RecentContactRef
import vn.edu.hcmute.androidchat.feature.contacts.data.MAX_RECENT_CONTACTS
import vn.edu.hcmute.androidchat.feature.contacts.model.FriendRequest
import vn.edu.hcmute.androidchat.feature.contacts.model.FriendRequestDirection
import vn.edu.hcmute.androidchat.feature.contacts.model.FriendRequestStatus
import vn.edu.hcmute.androidchat.feature.contacts.model.PhoneDiscoverySettings
import vn.edu.hcmute.androidchat.feature.contacts.model.PhoneNumberNormalizer

data class ContactsUiState(
    val recentContacts: List<User> = emptyList(),
    val isLoadingRecent: Boolean = false,
    val recentLoadError: Boolean = false,
    val recentSaveFailed: Boolean = false,
    val isSelectingUser: Boolean = false,
    val query: String = "",
    val phone: String = "",
    val users: List<User> = emptyList(),
    val phoneResult: User? = null,
    val isLoading: Boolean = false,
    val hasSearched: Boolean = false,
    val phoneSearchCompleted: Boolean = false,
    val nextCursor: String? = null,
    val hasMore: Boolean = false,
    val friends: List<User> = emptyList(),
    val incomingRequests: List<FriendRequest> = emptyList(),
    val outgoingRequests: List<FriendRequest> = emptyList(),
    val blockedUsers: List<User> = emptyList(),
    val phoneDiscovery: PhoneDiscoverySettings? = null,
    val verificationPhone: String = "",
    val verificationCode: String = "",
    val phoneVerificationCodeRequested: Boolean = false,
    val developmentPhoneVerificationCode: String? = null,
    val phoneVerificationDemoMode: Boolean = false,
    val hasLoadedConnections: Boolean = false,
    val isLoadingConnections: Boolean = false,
    val connectionsLoadErrorMessage: String? = null,
    val isUpdatingPhoneDiscovery: Boolean = false,
    val isRequestingPhoneVerification: Boolean = false,
    val isVerifyingPhone: Boolean = false,
    val isFriendRequestLoading: Boolean = false,
    val friendRequestInProgressId: String? = null,
    val isSendingFriendRequest: Boolean = false,
    val unfriendInProgressId: Long? = null,
    val blockedUserInProgressId: Long? = null,
    val phoneContactMatches: List<User> = emptyList(),
    val phoneContactsProcessedCount: Int = 0,
    val phoneContactsTotalCount: Int = 0,
    val phoneContactsInvalidCount: Int = 0,
    val hasSyncedPhoneContacts: Boolean = false,
    val isSyncingPhoneContacts: Boolean = false,
    val phoneContactsSyncConsentGranted: Boolean = false,
    val errorMessage: String? = null
)

class ContactsViewModel(
    private val repository: ContactsRepository,
    dispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
    private val ownerUserId: Long? = null,
    private val recentHistory: RecentContactHistory? = null,
    private val phoneLookupPacer: PhoneLookupPacer = PhoneLookupPacer()
) : ViewModel() {
    private val viewModelScope = CoroutineScope(SupervisorJob() + dispatcher)
    private val _uiState = MutableStateFlow(ContactsUiState())
    val uiState: StateFlow<ContactsUiState> = _uiState.asStateFlow()

    private var recentJob: Job? = null
    private var recentRevision = 0L
    private var selectionJob: Job? = null
    private var syncedNumbers = emptyList<String>()
    private val completedSyncNumbers = mutableSetOf<String>()
    private val syncedMatches = linkedMapOf<Long, User>()

    /** Never display persisted profile snapshots or blocked/deleted peers from old searches. */
    fun loadRecentContacts() {
        val owner = ownerUserId ?: return
        val history = recentHistory ?: return
        recentJob?.cancel()
        val revision = ++recentRevision
        recentJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoadingRecent = true, recentLoadError = false, recentContacts = emptyList()) }
            try {
                val users = mutableListOf<User>()
                for (ref in history.read(owner).take(MAX_RECENT_CONTACTS)) {
                    val found = resolvePublicUser(ref)
                    currentCoroutineContext().ensureActive()
                    if (revision != recentRevision) return@launch
                    if (found == null) history.remove(owner, ref.id) else users += found
                }
                currentCoroutineContext().ensureActive()
                if (revision == recentRevision) _uiState.update { it.copy(recentContacts = users.distinctBy(User::id), isLoadingRecent = false) }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) {
                if (revision == recentRevision) _uiState.update { it.copy(recentContacts = emptyList(), isLoadingRecent = false, recentLoadError = true) }
            }
        }
    }
    private suspend fun saveRecentBestEffort(action: suspend () -> Unit) {
        try { action(); _uiState.update { it.copy(recentSaveFailed = false) } }
        catch (e: CancellationException) { throw e }
        catch (_: Exception) { _uiState.update { it.copy(recentSaveFailed = true) } }
    }
    private suspend fun resolvePublicUser(ref: RecentContactRef): User? =
        repository.searchUsers(ref.username, limit = 100).items.firstOrNull { it.id == ref.id }

    /** Explicit selection only. Recheck public visibility before adding history or navigating. */
    fun visitSearchedUser(user: User, onReady: (User) -> Unit) {
        if (_uiState.value.isSelectingUser) return
        selectionJob = viewModelScope.launch {
            _uiState.update { it.copy(isSelectingUser = true, errorMessage = null) }
            try {
                val fresh = resolvePublicUser(RecentContactRef(user.id, user.username))
                currentCoroutineContext().ensureActive()
                if (fresh == null) {
                    saveRecentBestEffort { ownerUserId?.let { recentHistory?.remove(it, user.id) } }
                    _uiState.update { it.copy(isSelectingUser = false, recentContacts = it.recentContacts.filterNot { u -> u.id == user.id }, users = it.users.filterNot { u -> u.id == user.id }, errorMessage = "user_not_found") }
                    return@launch
                }
                val freshFriends = repository.loadFriends()
                currentCoroutineContext().ensureActive()
                recentJob?.cancel(); recentRevision++
                saveRecentBestEffort { ownerUserId?.let { recentHistory?.visit(it, RecentContactRef(fresh.id, fresh.username)) } }
                currentCoroutineContext().ensureActive()
                _uiState.update { it.copy(isSelectingUser = false, isLoadingRecent = false, friends = freshFriends,
                    recentContacts = (listOf(fresh) + it.recentContacts).distinctBy(User::id).take(MAX_RECENT_CONTACTS)) }
                onReady(fresh)
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { _uiState.update { it.copy(isSelectingUser = false, errorMessage = e.toUiError()) } }
        }
    }
    fun cancelSearchSelection() {
        selectionJob?.cancel()
        _uiState.update { it.copy(isSelectingUser = false) }
    }

    private var connectionsJob: Job? = null
    private var connectionsRevision = 0L
    private fun invalidateConnectionLoad() {
        connectionsRevision++
        connectionsJob?.cancel()
        _uiState.update { it.copy(isLoadingConnections = false) }
    }
    private var searchJob: Job? = null
    private var searchRevision = 0L

    fun onQueryChanged(value: String) {
        cancelSearchSelection()
        searchJob?.cancel()
        searchRevision++
        _uiState.update { it.copy(query = value, users = emptyList(), phoneResult = null,
            phoneSearchCompleted = false, nextCursor = null, hasMore = false,
            hasSearched = false, isLoading = false, errorMessage = null) }
        if (value.trim().length in 2..80) {
            searchJob = viewModelScope.launch { delay(350); searchUsers() }
        }
    }

    fun onPhoneChanged(value: String) = _uiState.update {
        it.copy(phone = value, phoneResult = null, phoneSearchCompleted = false, errorMessage = null)
    }

    fun searchUsers() = searchPage(append = false)
    fun loadNextPage() = searchPage(append = true)

    private fun searchPage(append: Boolean) {
        val snapshot = _uiState.value
        val query = snapshot.query.trim()
        if (query.length !in 2..80) {
            _uiState.update { it.copy(errorMessage = "invalid_search_query", hasSearched = false) }
            return
        }
        if (append && (!snapshot.hasMore || snapshot.nextCursor == null || snapshot.isLoading)) return
        searchJob?.cancel()
        val revision = ++searchRevision
        searchJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null,
                users = if (append) it.users else emptyList(), hasSearched = false) }
            try {
                val phone = PhoneNumberNormalizer.toE164(query)
                val page = if (phone != null) {
                    val found = try { listOf(repository.findUserByPhone(phone)) }
                        catch (e: AuthHttpException) { if (e.statusCode == 404) emptyList() else throw e }
                    UserSearchPage(found, null, false)
                } else repository.searchUsers(query, if (append) snapshot.nextCursor else null)
                currentCoroutineContext().ensureActive()
                if (revision != searchRevision) return@launch
                _uiState.update { it.copy(users = ((if (append) it.users else emptyList()) + page.items).distinctBy(User::id),
                    nextCursor = page.nextCursor, hasMore = page.hasMore, hasSearched = true, isLoading = false) }
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                if (revision == searchRevision) _uiState.update { it.copy(isLoading = false, hasSearched = true, errorMessage = e.toUiError()) }
            }
        }
    }

    fun unfriend(userId: Long) {
        if (_uiState.value.unfriendInProgressId != null || _uiState.value.friends.none { it.id == userId }) return
        invalidateConnectionLoad()
        viewModelScope.launch {
            _uiState.update { it.copy(unfriendInProgressId = userId, errorMessage = null) }
            try {
                repository.unfriendUser(userId)
                currentCoroutineContext().ensureActive()
                _uiState.update { it.copy(friends = it.friends.filterNot { u -> u.id == userId }, unfriendInProgressId = null) }
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { _uiState.update { it.copy(unfriendInProgressId = null, errorMessage = e.toUiError()) } }
        }
    }

    fun findByPhone() {
        val phone = PhoneNumberNormalizer.toE164(_uiState.value.phone)
        if (phone == null) {
            _uiState.update { it.copy(errorMessage = "invalid_phone", phoneSearchCompleted = false) }
            return
        }
        if (_uiState.value.isLoading) return

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, phoneResult = null, phoneSearchCompleted = false, errorMessage = null) }
            try {
                val user = repository.findUserByPhone(phone)
                _uiState.update {
                    it.copy(phoneResult = user, phoneSearchCompleted = true, isLoading = false)
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                _uiState.update {
                    it.copy(
                        phoneSearchCompleted = true,
                        isLoading = false,
                        errorMessage = exception.toUiError()
                    )
                }
            }
        }
    }

    fun refreshConnections() {
        connectionsJob?.cancel()
        _uiState.update { it.copy(isLoadingConnections = false) }
        loadConnections()
    }

    fun loadConnections() {
        if (_uiState.value.isLoadingConnections) return
        val revision = ++connectionsRevision
        connectionsJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoadingConnections = true,
                    hasLoadedConnections = false,
                    connectionsLoadErrorMessage = null,
                    errorMessage = null
                )
            }
            try {
                val friends = repository.loadFriends()
                val incoming = repository.loadFriendRequests(FriendRequestDirection.INCOMING)
                    .filter { it.status == FriendRequestStatus.PENDING }
                val outgoing = repository.loadFriendRequests(FriendRequestDirection.OUTGOING)
                    .filter { it.status == FriendRequestStatus.PENDING }
                val blocked = repository.loadBlockedUsers()
                val phoneDiscovery = repository.getPhoneDiscoverySettings()
                currentCoroutineContext().ensureActive()
                if (revision != connectionsRevision) return@launch
                _uiState.update {
                    it.copy(
                        friends = friends,
                        incomingRequests = incoming,
                        outgoingRequests = outgoing,
                        blockedUsers = blocked,
                        phoneDiscovery = phoneDiscovery,
                        hasLoadedConnections = true,
                        isLoadingConnections = false
                    )
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                if (revision != connectionsRevision) return@launch
                _uiState.update {
                    it.copy(
                        isLoadingConnections = false,
                        connectionsLoadErrorMessage = exception.toUiError()
                    )
                }
            }
        }
    }

    fun sendFriendRequest(targetUserId: Long, discoveryToken: String? = null) {
        if (targetUserId <= 0L) {
            _uiState.update { it.copy(errorMessage = "invalid_friend_request_target") }
            return
        }
        if (_uiState.value.isSendingFriendRequest) return

        invalidateConnectionLoad()
        viewModelScope.launch {
            _uiState.update { it.copy(isSendingFriendRequest = true, errorMessage = null) }
            try {
                val found=(_uiState.value.users+_uiState.value.phoneContactMatches+listOfNotNull(_uiState.value.phoneResult)).firstOrNull {it.id==targetUserId}
                val request = repository.sendDiscoveredFriendRequest(targetUserId,discoveryToken ?: found?.discoveryToken)
                _uiState.update { current ->
                    current.copy(
                        outgoingRequests = current.outgoingRequests.upsert(request),
                        isSendingFriendRequest = false,
                        hasLoadedConnections = true
                    )
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                _uiState.update {
                    it.copy(isSendingFriendRequest = false, errorMessage = if(exception is AuthHttpException && exception.statusCode==400) "friend_request_invalid_source" else exception.toUiError())
                }
            }
        }
    }

    fun acceptRequest(requestId: String) {
        mutateFriendRequest(requestId, action = { repository.acceptRequest(requestId) }) { current, updated ->
            current.copy(
                incomingRequests = current.incomingRequests.filterNot { it.id == requestId },
                friends = if (updated?.status == FriendRequestStatus.ACCEPTED) {
                    current.friends.upsert(updated.sender)
                } else current.friends
            )
        }
    }

    fun rejectRequest(requestId: String) {
        mutateFriendRequest(requestId, action = { repository.rejectRequest(requestId) }) { current, _ ->
            current.copy(incomingRequests = current.incomingRequests.filterNot { it.id == requestId })
        }
    }

    fun cancelRequest(requestId: String) {
        mutateFriendRequest(requestId, action = {
            repository.cancelRequest(requestId)
            null
        }) { current, _ ->
            current.copy(outgoingRequests = current.outgoingRequests.filterNot { it.id == requestId })
        }
    }

    fun blockUser(user: User) {
        if (user.id <= 0L) {
            _uiState.update { it.copy(errorMessage = "invalid_block_target") }
            return
        }
        if (_uiState.value.blockedUserInProgressId != null) return

        invalidateConnectionLoad()
        viewModelScope.launch {
            _uiState.update {
                it.copy(blockedUserInProgressId = user.id, errorMessage = null)
            }
            try {
                repository.blockUser(user.id)
                saveRecentBestEffort { ownerUserId?.let { recentHistory?.remove(it, user.id) } }
                _uiState.update { current ->
                    current.copy(
                        recentContacts = current.recentContacts.filterNot { it.id == user.id },
                        users = current.users.filterNot { it.id == user.id },
                        phoneResult = current.phoneResult?.takeUnless { it.id == user.id },
                        phoneSearchCompleted = current.phoneSearchCompleted && current.phoneResult?.id != user.id,
                        friends = current.friends.filterNot { it.id == user.id },
                        incomingRequests = current.incomingRequests.filterNot {
                            it.sender.id == user.id || it.recipient.id == user.id
                        },
                        outgoingRequests = current.outgoingRequests.filterNot {
                            it.sender.id == user.id || it.recipient.id == user.id
                        },
                        phoneContactMatches = current.phoneContactMatches.filterNot { it.id == user.id },
                        blockedUsers = current.blockedUsers.upsert(user),
                        blockedUserInProgressId = null
                    )
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                _uiState.update {
                    it.copy(
                        blockedUserInProgressId = null,
                        errorMessage = exception.toBlockUiError()
                    )
                }
            }
        }
    }

    fun unblockUser(userId: Long) {
        if (userId <= 0L) {
            _uiState.update { it.copy(errorMessage = "invalid_block_target") }
            return
        }
        if (_uiState.value.blockedUserInProgressId != null) return

        invalidateConnectionLoad()
        viewModelScope.launch {
            _uiState.update {
                it.copy(blockedUserInProgressId = userId, errorMessage = null)
            }
            try {
                repository.unblockUser(userId)
                _uiState.update { current ->
                    current.copy(
                        blockedUsers = current.blockedUsers.filterNot { it.id == userId },
                        blockedUserInProgressId = null
                    )
                }
                // An accepted friendship is retained by the backend while blocked and becomes visible again after unblock.
                loadConnections()
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                _uiState.update {
                    it.copy(
                        blockedUserInProgressId = null,
                        errorMessage = exception.toBlockUiError()
                    )
                }
            }
        }
    }

    fun setPhoneDiscoverable(discoverable: Boolean) {
        val settings = _uiState.value.phoneDiscovery
        if (discoverable && settings?.phoneVerified == false) {
            _uiState.update { it.copy(errorMessage = "phone_not_verified") }
            return
        }
        if (_uiState.value.isUpdatingPhoneDiscovery) return

        viewModelScope.launch {
            _uiState.update { it.copy(isUpdatingPhoneDiscovery = true, errorMessage = null) }
            try {
                val updated = repository.setPhoneDiscoverable(discoverable)
                _uiState.update {
                    it.copy(phoneDiscovery = updated, isUpdatingPhoneDiscovery = false)
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                _uiState.update {
                    it.copy(isUpdatingPhoneDiscovery = false, errorMessage = exception.toUiError())
                }
            }
        }
    }

    fun onVerificationPhoneChanged(value: String) = _uiState.update {
        it.copy(verificationPhone = value, developmentPhoneVerificationCode = null, phoneVerificationDemoMode = false, phoneVerificationCodeRequested = false, errorMessage = null)
    }

    fun onVerificationCodeChanged(value: String) = _uiState.update {
        it.copy(verificationCode = value.filter(Char::isDigit).take(6), errorMessage = null)
    }

    fun requestPhoneVerification() {
        val phone = PhoneNumberNormalizer.toE164(_uiState.value.verificationPhone)
        if (phone == null) {
            _uiState.update { it.copy(errorMessage = "invalid_phone") }
            return
        }
        if (_uiState.value.isRequestingPhoneVerification || _uiState.value.isVerifyingPhone) return
        viewModelScope.launch {
            _uiState.update { it.copy(isRequestingPhoneVerification = true, errorMessage = null) }
            try {
                val challenge = repository.requestPhoneVerificationChallenge(phone)
                _uiState.update {
                    it.copy(
                        verificationPhone = phone,
                        verificationCode = "",
                        phoneVerificationCodeRequested = true,
                        developmentPhoneVerificationCode = challenge.developmentCode,
                        phoneVerificationDemoMode = challenge.demoMode,
                        isRequestingPhoneVerification = false
                    )
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                _uiState.update { it.copy(isRequestingPhoneVerification = false, errorMessage = exception.toPhoneVerificationRequestUiError()) }
            }
        }
    }

    fun verifyPhone() {
        val snapshot = _uiState.value
        val phone = PhoneNumberNormalizer.toE164(snapshot.verificationPhone)
        if (phone == null) {
            _uiState.update { it.copy(errorMessage = "invalid_phone") }
            return
        }
        if (!snapshot.phoneVerificationCodeRequested || snapshot.verificationCode.length != 6) {
            _uiState.update { it.copy(errorMessage = "phone_verification_invalid_code") }
            return
        }
        if (snapshot.isRequestingPhoneVerification || snapshot.isVerifyingPhone) return
        viewModelScope.launch {
            _uiState.update { it.copy(isVerifyingPhone = true, errorMessage = null) }
            try {
                val settings = repository.verifyPhone(phone, snapshot.verificationCode)
                _uiState.update {
                    it.copy(
                        phoneDiscovery = settings,
                        verificationPhone = phone,
                        verificationCode = "",
                        phoneVerificationCodeRequested = false,
                        developmentPhoneVerificationCode = null,
                        isVerifyingPhone = false
                    )
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                _uiState.update { it.copy(isVerifyingPhone = false, errorMessage = exception.toPhoneVerificationUiError()) }
            }
        }
    }

    /** Grants one sync attempt only when both the disclosure and Android permission were accepted. */
    fun grantPhoneContactsSyncConsent(inAppConsentGranted: Boolean, contactsPermissionGranted: Boolean) {
        if (!inAppConsentGranted || !contactsPermissionGranted) {
            _uiState.update {
                it.copy(
                    phoneContactsSyncConsentGranted = false,
                    errorMessage = if (!contactsPermissionGranted) {
                        "contacts_permission_required"
                    } else {
                        "contacts_consent_required"
                    }
                )
            }
            return
        }
        _uiState.update { it.copy(phoneContactsSyncConsentGranted = true, errorMessage = null) }
    }

    fun revokePhoneContactsSyncConsent() = _uiState.update {
        it.copy(phoneContactsSyncConsentGranted = false)
    }

    /** Matches contacts against the existing by-phone API after consuming a one-shot consent grant. */
    fun syncPhoneContacts(phoneNumbers: List<String>) {
        val snapshot = _uiState.value
        if (!snapshot.phoneContactsSyncConsentGranted) {
            _uiState.update { it.copy(errorMessage = "contacts_consent_required") }
            return
        }
        if (snapshot.isSyncingPhoneContacts) return

        val validNumbers = phoneNumbers.mapNotNull(PhoneNumberNormalizer::toE164)
        val uniqueNumbers = validNumbers.distinct()
        val invalidCount = phoneNumbers.size - validNumbers.size
        if (syncedNumbers != uniqueNumbers) {
            syncedNumbers = uniqueNumbers
            completedSyncNumbers.clear()
            syncedMatches.clear()
        }
        _uiState.update {
            it.copy(
                phoneContactsSyncConsentGranted = false,
                isSyncingPhoneContacts = uniqueNumbers.isNotEmpty(),
                phoneContactMatches = syncedMatches.values.toList(),
                phoneContactsProcessedCount = completedSyncNumbers.size,
                phoneContactsTotalCount = uniqueNumbers.size,
                phoneContactsInvalidCount = invalidCount,
                hasSyncedPhoneContacts = false,
                errorMessage = null
            )
        }
        if (uniqueNumbers.isEmpty()) {
            _uiState.update { it.copy(hasSyncedPhoneContacts = true,
                errorMessage = if (phoneNumbers.isEmpty()) null else "contacts_no_valid_phone_numbers") }
            return
        }
        viewModelScope.launch {
            try {
                for (phone in uniqueNumbers.filterNot { it in completedSyncNumbers }) {
                    var retries = 0
                    while (true) {
                        phoneLookupPacer.acquire()
                        try {
                            val matched = repository.findUserByPhone(phone)
                            syncedMatches[matched.id] = matched
                            break
                        } catch (exception: AuthHttpException) {
                            if (exception.statusCode == 404) break
                            if (exception.statusCode != 429 || retries++ >= 3) throw exception
                            phoneLookupPacer.rateLimited(exception.retryAfterSeconds)
                        }
                    }
                    completedSyncNumbers.add(phone)
                    _uiState.update { it.copy(phoneContactMatches = syncedMatches.values.toList(),
                        phoneContactsProcessedCount = completedSyncNumbers.size) }
                }
                _uiState.update { it.copy(hasSyncedPhoneContacts = true, isSyncingPhoneContacts = false) }
            } catch (exception: CancellationException) {
                _uiState.update { it.copy(isSyncingPhoneContacts = false) }
                throw exception
            } catch (exception: Exception) {
                _uiState.update { it.copy(hasSyncedPhoneContacts = false, isSyncingPhoneContacts = false,
                    errorMessage = exception.toContactSyncUiError()) }
            }
        }
    }

    override fun onCleared() {
        viewModelScope.cancel()
        super.onCleared()
    }

    private fun mutateFriendRequest(
        requestId: String,
        action: suspend () -> FriendRequest?,
        onSuccess: (ContactsUiState, FriendRequest?) -> ContactsUiState
    ) {
        if (requestId.isBlank()) {
            _uiState.update { it.copy(errorMessage = "invalid_friend_request_id") }
            return
        }
        if (_uiState.value.isFriendRequestLoading) return

        invalidateConnectionLoad()
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isFriendRequestLoading = true,
                    friendRequestInProgressId = requestId,
                    errorMessage = null
                )
            }
            try {
                val updated = action()
                _uiState.update { current ->
                    onSuccess(current, updated).copy(
                        isFriendRequestLoading = false,
                        friendRequestInProgressId = null
                    )
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                _uiState.update {
                    it.copy(
                        isFriendRequestLoading = false,
                        friendRequestInProgressId = null,
                        errorMessage = exception.toUiError()
                    )
                }
            }
        }
    }

    private fun Exception.toUiError(): String = when (this) {
        is AuthHttpException -> when (statusCode) {
            400 -> "invalid_phone"
            401 -> "session_expired"
            403 -> "friend_request_forbidden"
            404 -> "user_not_found"
            409 -> "friend_request_conflict"
            503 -> "service_unavailable"
            else -> "request_failed"
        }
        is AuthNetworkException -> "network_unavailable"
        else -> "request_failed"
    }

    private fun Exception.toPhoneVerificationRequestUiError(): String = when (this) {
        is AuthHttpException -> when (statusCode) {
            400 -> "invalid_phone"
            401 -> "session_expired"
            429 -> "phone_verification_rate_limited"
            503 -> "phone_verification_unavailable"
            else -> "request_failed"
        }
        is AuthNetworkException -> "network_unavailable"
        else -> "request_failed"
    }

    private fun Exception.toPhoneVerificationUiError(): String = when (this) {
        is AuthHttpException -> when (statusCode) {
            400 -> "phone_verification_invalid_code"
            401 -> "session_expired"
            409 -> "phone_verification_phone_in_use"
            429 -> "phone_verification_rate_limited"
            503 -> "phone_verification_unavailable"
            else -> "request_failed"
        }
        is AuthNetworkException -> "network_unavailable"
        else -> "request_failed"
    }

    private fun Exception.toBlockUiError(): String = when (this) {
        is AuthHttpException -> when (statusCode) {
            401 -> "session_expired"
            404 -> "user_not_found"
            409 -> "contacts_block_conflict"
            503 -> "service_unavailable"
            else -> "contacts_block_failed"
        }
        is AuthNetworkException -> "network_unavailable"
        else -> "contacts_block_failed"
    }

    private fun Exception.toContactSyncUiError(): String = when (this) {
        is AuthHttpException -> when (statusCode) {
            401 -> "session_expired"
            503 -> "service_unavailable"
            else -> "contacts_sync_failed"
        }
        is AuthNetworkException -> "network_unavailable"
        else -> "contacts_sync_failed"
    }

    private fun List<FriendRequest>.upsert(request: FriendRequest): List<FriendRequest> =
        filterNot { it.id == request.id } + request

    private fun List<User>.upsert(user: User): List<User> =
        filterNot { it.id == user.id } + user
}


enum class ContactRelationship { UNKNOWN, STRANGER, INCOMING, OUTGOING, FRIEND, BLOCKED }

fun ContactsUiState.relationshipTo(userId: Long): ContactRelationship = when {
    blockedUsers.any { it.id == userId } -> ContactRelationship.BLOCKED
    !hasLoadedConnections || isLoadingConnections || connectionsLoadErrorMessage != null -> ContactRelationship.UNKNOWN
    friends.any { it.id == userId } -> ContactRelationship.FRIEND
    incomingRequests.any { it.sender.id == userId } -> ContactRelationship.INCOMING
    outgoingRequests.any { it.recipient.id == userId } -> ContactRelationship.OUTGOING
    else -> ContactRelationship.STRANGER
}
