# UI-15 — Navigation

Direct chat → chạm vùng title (gồm khoảng trống trong title slot) → OTHER_USER_PROFILE → Back → CHAT_ROOM. Lấy peerUserId trực tiếp từ roomState của conversation đang mở, kiểm >0 và khác authenticated user. Không lấy từ tên/avatar, không dùng group ID hay fallback sang chính chủ. Metadata thiếu hoặc sai thì không bật entry.

Vùng title dùng Box fillMaxWidth, min height 48dp, Role.Button và click label VI/EN. Bốn IconButton vẫn là sibling bên ngoài title slot, mỗi icon 48dp và callback riêng. Tên dài ellipsis một dòng. Group giữ topbar cũ, không truyền hành vi profile.

Navigation dùng route duy nhất; guard CHAT_ROOM ngăn nhiều lần mở chồng. Không gọi create-direct/send. Giữ ChatRoomViewModel và SaveableStateProvider hiện có nên draft/messages/scroll state không bị clear khi đi Profile; Back không gọi clearActiveConversation. Bottom navigation chỉ cho main tabs, không xuất hiện ở detail.

OtherUserProfileViewModel thuộc SessionViewModels, thay session clear store; đổi target/Back clear state và cancel job. Generation + ensureActive ngăn noncooperative late response ghi lại dữ liệu cũ. Không có global cache. Re-enter và lifecycle resume refetch để áp dụng friendship/block hiện hành.
