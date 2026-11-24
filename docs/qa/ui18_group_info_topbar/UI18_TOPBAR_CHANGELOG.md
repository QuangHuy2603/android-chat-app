# UI18 — topbar ba icon

Direct/Group cùng ChatRoomTopBar: đúng Back, Phone, Video, 48dp; xóa Menu. Tên nằm sau Back, maxLines1/ellipsis; cả vùng trống còn lại thuộc title nhấn mở Info. Không avatar/status/Search/QR/additional icon trong room topbar. Blue/foreground palette giữ nguyên theo Light/Dark/System.

Tên Direct gọi ConversationInfo, tên Group gọi GroupInfo. Ba icon có callback riêng, vùng title không bao gồm action icons. Root guard currentRoute và enum navigation tránh double tap tạo thêm màn/requests mutation. Voice/video handlers cũ không bị đổi hoặc xóa.

Files: feature/chat/ui/DirectChatTopBar.kt; ChatRoomScreen.kt; MainActivity.kt. Source compatibility của legacy peer-profile callback không còn được dùng để mở profile từ title. Profile có entry hợp lệ trong Direct Info.

Tests: Ui18InfoRenderTest kiểm 4 click targets (tên + 3icons), gọi Phone/Video/Back qua counters, Light/Dark và font1.3/tên dài; Ui15ProfileRenderTest/Ui16GroupTopBarRenderTest được cập nhật theo yêu cầu UI18 thay thế UI15 cũ. A71 screenshots direct_topbar_three_icons/group_topbar_three_icons. Không thực hiện call/mic/camera/audio.
