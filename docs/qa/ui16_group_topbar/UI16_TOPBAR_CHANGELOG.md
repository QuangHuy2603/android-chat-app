# UI-16 — Changelog

Production files:
- android-app/app/src/main/java/vn/edu/hcmute/androidchat/feature/chat/ui/DirectChatTopBar.kt: thêm ChatRoomTopBar dùng chung, DirectChatTopBar giữ wrapper tương thích. Một bộ layout Back/title/Phone/Video/Menu cho cả hai loại; theme blue/navy, min target 48dp, ellipsis, semantics VI/EN.
- android-app/app/src/main/java/vn/edu/hcmute/androidchat/feature/chat/ui/ChatRoomScreen.kt: bỏ nhánh topbar nhóm cũ; domain isGroup quyết định callback title/menu. Không đổi message list/composer.
- android-app/app/src/main/java/vn/edu/hcmute/androidchat/MainActivity.kt: guard CHAT_ROOM chống nhấn lặp và capture groupId trước loadMembers async. Handler Audio/Video/group-call giữ nguyên.
- android-app/app/src/main/res/values/ui16_strings.xml và values-vi/ui16_strings.xml: label Group information/Thông tin nhóm.

Tests mới: Ui16GroupTopBarRenderTest.kt và Ui16GroupNavigationLiveTest.kt. Ui12InfoRenderTest.kt cập nhật kỳ vọng Group theo yêu cầu mới: title/menu cùng callback; không Search/Wallpaper. Không giảm assertion để che lỗi: test đếm cả hai đường điều hướng.

Không sửa Group Backend, schema/database, permissions, WebRTC, Media/Voice, GroupMembersScreen hoặc GroupMembersViewModel. Không redesign Group Management, search, main tabs hoặc chat bubbles.
