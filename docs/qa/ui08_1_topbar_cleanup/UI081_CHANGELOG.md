# UI-08.1 — Files và thay đổi

Production dưới android-app/app/src/main/java/vn/edu/hcmute/androidchat/:

- feature/search/ui/SearchEntry.kt: clickable Surface transparent, bỏ rounded white/surface pill; icon/label dùng contentColor được cung cấp bởi shared top bar. Giữ min48dp và Button semantics. Không disabled TextField hoặc focus target nhập liệu giả.
- core/session/MainSearchTopBar.kt: cùng ink cho Search/+ (Light OnBrandBlue, Dark onPrimaryContainer). Không đổi menu actions/route; vẫn một shared component trên4tabs, QR count0.
- feature/chat/ui/ChatListScreen.kt: bỏ hoàn toàn topBar account identity/connection row và FAB group trùng chức năng; bỏ UI-only callback/identity params không còn được render. Giữ conversation list/filter/pin/error/loading/row navigation. ChatListUiState.connectionState và WebSocket logic không bị xóa/sửa.
- feature/contacts/ui/ContactsSearchScreen.kt: whole TopAppBar conditional showBack. Main truyền false nên sections/friends bắt đầu ngay dưới Main bar. Thêm contacts_sections tag để đo content offset.
- feature/settings/ui/ProfileSettingsScreen.kt: whole TopAppBar conditional showBack. Avatar/email/displayName/bio/settings/logout thật giữ nguyên. Thêm actual_profile/profile_display_name semantics targets; không đổi Auth repository/viewmodel hoặc save-profile business.
- feature/calls/history/CallHistoryScreen.kt: chuyển Gần đây/Làm mới từ topBar sang content row; filters/loaded history/local search/details giữ nguyên.
- MainActivity.kt: không truyền params của header/FAB đã bỏ. Main plus vẫn dùng existing createGroupReturnRoute/CreateGroupScreen; không thêm destinations/framework/Activity. Không xóa authenticated user/session state.

Tests: Ui05HeaderRenderTest chuyển từ long chat-header identity sang profile identity/edit/long name Light-Dark, đồng thời assert Chat không còn header/status row. Repository của test là controlled fixture, không rename QA thật. Ui05LiveHeaderDeviceTest identity assertions cũng chuyển sang profile field, không bỏ owner checks. Ui06UnifiedSearchLiveTest thêm no-header/first-content-gap/flat blue pixel/one-plus/no editable idle và các ảnh ui081_ riêng. ThemeConsistencyDeviceTest cập nhật ChatList signature, các assertions màu/contrast giữ nguyên.

Source UnifiedSearchScreen/ContactsViewModel/search repositories, Backend/API/schema, Auth/session logic, Chat transport/WebSocket, media/voice/WebRTC và DocumentsUI không thay đổi. Palette UI08 giữ nguyên. AI hỗ trợ UI source/tests/reports được liệt kê; nhóm cần review và giải thích khi vấn đáp. Không sửa Git history.
