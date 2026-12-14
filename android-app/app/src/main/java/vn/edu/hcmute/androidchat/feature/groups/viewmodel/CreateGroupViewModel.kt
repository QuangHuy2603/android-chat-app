package vn.edu.hcmute.androidchat.feature.groups.viewmodel

import vn.edu.hcmute.androidchat.core.ui.UserErrors
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ensureActive
import kotlin.coroutines.coroutineContext
import vn.edu.hcmute.androidchat.feature.chat.data.ChatApiService
import vn.edu.hcmute.androidchat.feature.chat.model.ConversationUiModel
import vn.edu.hcmute.androidchat.feature.groups.model.GroupCreateUiState
import vn.edu.hcmute.androidchat.feature.groups.model.GroupMemberUiModel

/**
 * Manages group creation UI state (Sprint C, D11-D15).
 * Requires at least 2 selected peers (+ creator = 3 members minimum per plan DoD).
 */
class CreateGroupViewModel(
    private val apiService: ChatApiService? = null
) : ViewModel() {
    private val _uiState = MutableStateFlow(GroupCreateUiState())
    val uiState: StateFlow<GroupCreateUiState> = _uiState.asStateFlow()

    private var submission: Job? = null
    private var generation = 0L
    private val uncertainSubmissions = mutableSetOf<Pair<String, Set<Long>>>()

    fun discardDraft() {
        generation++
        submission?.cancel()
        submission = null
        _uiState.update { GroupCreateUiState(availableContacts = it.availableContacts) }
    }

    fun onGroupNameChanged(name: String) {
        _uiState.update { it.copy(groupName = name, errorMessage = null) }
    }

    fun setContacts(contacts: List<GroupMemberUiModel>) {
        _uiState.update { it.copy(availableContacts = contacts) }
    }

    fun toggleMemberSelection(userId: Long) {
        _uiState.update { state ->
            val updated = if (userId in state.selectedMemberIds) {
                state.selectedMemberIds - userId
            } else {
                state.selectedMemberIds + userId
            }
            state.copy(selectedMemberIds = updated, errorMessage = null)
        }
    }

    fun submitCreateGroup(
        baseUrl: String,
        accessToken: String,
        onCreated: (ConversationUiModel) -> Unit
    ) {
        val current = _uiState.value
        if (current.isSubmitting) return
        if (!current.canCreateGroup) {
            _uiState.update { it.copy(errorMessage = "error_group_validation") }
            return
        }
        val signature = current.groupName.trim() to current.selectedMemberIds.toSet()
        if (signature in uncertainSubmissions) {
            _uiState.update { it.copy(outcomeUncertain = true, errorMessage = "group_outcome_uncertain") }
            return
        }
        val service = apiService ?: return
        uncertainSubmissions.add(signature) // Retain ambiguity if leaving cancels an already dispatched request.
        val submittedGeneration = generation
        _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
        submission = viewModelScope.launch {
            service.createGroupConversation(
                baseUrl = baseUrl,
                accessToken = accessToken,
                name = current.groupName.trim(),
                memberIds = current.selectedMemberIds.toList()
            ).onSuccess { conversation ->
                uncertainSubmissions.remove(signature)
                coroutineContext.ensureActive()
                if (generation != submittedGeneration) return@onSuccess
                _uiState.update { GroupCreateUiState(availableContacts = it.availableContacts) }
                onCreated(conversation)
            }.onFailure { err ->
                if (err is CancellationException) throw err
                coroutineContext.ensureActive()
                if (generation != submittedGeneration) return@onFailure
                val uncertain = err !is vn.edu.hcmute.androidchat.feature.chat.data.ChatHttpException || err.statusCode >= 500
                if (!uncertain) uncertainSubmissions.remove(signature)
                _uiState.update {
                    it.copy(isSubmitting = false, outcomeUncertain = uncertain,
                        errorMessage = if (uncertain) "group_outcome_uncertain" else UserErrors.report("CreateGroupViewModel", "Failed to create group", err))
                }
            }
        }
    }
}
