# UI-16 — Root cause

ChatRoomScreen có hai nhánh topbar: Direct dùng DirectChatTopBar của UI12/UI15, còn Group vẫn là TopAppBar cũ với avatar, subtitle, Call/Video/Group/Search/Wallpaper. Group chưa có menu ba gạch theo chrome mới. Icon Group cũ gọi onGroupMembersClick và route GROUP_MEMBERS; không có GroupInfo destination khác cần tạo mới.

Conversation metadata đã có isGroup và conversationId. Không cần suy đoán type từ tên hoặc số thành viên. Màn GroupMembersScreen đã hiển thị tên nhóm, thành viên/role và các thao tác quản lý theo quyền hiện có. UI16 tái sử dụng nguyên màn này.
