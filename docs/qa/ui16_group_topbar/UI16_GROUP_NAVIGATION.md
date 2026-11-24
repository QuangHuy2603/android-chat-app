# UI-16 — Group navigation

ChatRoomTopBar nhận cùng layout cho Direct/Group. Trong ChatRoomScreen:

- Group: infoAction = onGroupMembersClick; cả onTitleClick và onInfo nhận chính infoAction.
- Direct: menu = onConversationInfoClick; title = onPeerProfileClick theo UI15.

Nhánh theo uiState.isGroup từ conversation model. Group không truyền peerUserId hoặc gọi OtherUserProfile. MainActivity kiểm route CHAT_ROOM, isGroup và conversationId>0; capture groupId rồi gọi GET listGroupMembers và chuyển duy nhất GROUP_MEMBERS. Các IconButton Back/Audio/Video nằm ngoài vùng title, callback độc lập.

GROUP_MEMBERS tái sử dụng GroupMembersScreen và state/session-scoped VM hiện có. Back về CHAT_ROOM, không gọi clearActiveConversation hoặc tạo conversation. SaveableStateProvider và ChatRoomViewModel giữ draft/message/scroll state theo vòng đời cũ. SessionViewModels giữ nguyên cơ chế clear ViewModelStore khi đổi session. Không bổ sung global group cache.

Group Audio/Video vẫn đi launchCallWithPermissions(PendingCallAction(...isGroup=roomState.isGroup,media=AUDIO/VIDEO,...)) như trước; không thay bằng Toast/callback giả trong production. Không thực hiện media call trong lượt này.
