package vn.edu.hcmute.androidchat.feature.media.call

import vn.edu.hcmute.androidchat.feature.chat.data.DirectConversationSettings

/** Muting invitations must not interrupt outgoing/accepted calls or terminal cleanup. */
fun shouldPresentCallSnapshot(
    snapshot: CallSessionSnapshot,
    currentUserId: Long,
    settings: DirectConversationSettings,
    isLocallyActive: Boolean
): Boolean = snapshot.isTerminal() || snapshot.callerId == currentUserId || isLocallyActive || settings.callsEnabled()
