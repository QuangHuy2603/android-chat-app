package vn.edu.hcmute.androidchat.feature.chat.data

import vn.edu.hcmute.androidchat.feature.chat.model.ConversationType
import vn.edu.hcmute.androidchat.feature.chat.model.ConversationUiModel

fun DirectConversationStore.visibleConversations(ownerId: Long?, conversations: List<ConversationUiModel>): List<ConversationUiModel> =
    conversations.mapNotNull { conversation ->
        if (ownerId == null) conversation else {
            val settings = get(ownerId, conversation.id)
            if (settings.hidden || settings.deleted) null
            else if (conversation.type == ConversationType.DIRECT) conversation.copy(title = settings.alias.ifBlank { conversation.title })
            else conversation
        }
    }

fun DirectConversationStore.hiddenConversationsMatching(ownerId: Long?, conversations: List<ConversationUiModel>, query: String): List<ConversationUiModel> {
    val term = query.trim()
    if (ownerId == null || term.length < 2) return emptyList()
    return conversations.mapNotNull { conversation ->
        val settings = get(ownerId, conversation.id)
        val alias = settings.alias.takeIf { conversation.type == ConversationType.DIRECT }.orEmpty()
        if ((settings.hidden || settings.deleted) && (conversation.title.contains(term, true) || alias.contains(term, true)))
            conversation.copy(title = alias.ifBlank { conversation.title }) else null
    }
}
