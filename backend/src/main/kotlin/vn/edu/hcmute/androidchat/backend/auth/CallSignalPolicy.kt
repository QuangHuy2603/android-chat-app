package vn.edu.hcmute.androidchat.backend.auth

import vn.edu.hcmute.androidchat.backend.chat.CallSignalPayload
import vn.edu.hcmute.androidchat.backend.common.DatabaseManager
import vn.edu.hcmute.androidchat.backend.media.CallSessionRegistry

internal class CallSignalPolicy(
    database: DatabaseManager,
    privacy: UserPrivacyService,
    private val registry: CallSessionRegistry = CallSessionRegistry(
        dataSource = database.dataSource,
        areFriends = { first,second -> privacy.areFriends(first,second) },
        isBlockedBetween = { actor, target -> !privacy.canGroupCall(actor, target) },
        isConversationMember = { conversationId, userId ->
            database.withConnection { connection ->
                connection.prepareStatement("SELECT 1 FROM conversation_members WHERE conversation_id=? AND user_id=? AND status='ACTIVE'").use { query ->
                    query.setLong(1, conversationId); query.setLong(2, userId)
                    query.executeQuery().use { it.next() }
                }
            }
        }
    )
) {
    suspend fun authorize(actor: Long, signal: CallSignalPayload, sessionId: String? = null): Boolean =
        registry.authorizeSignal(actor, signal, sessionId)
}
