# UI-07 — Navigation và files

Production dưới android-app/app/src/main/java/vn/edu/hcmute/androidchat/:

- core/session/MainTabScaffold.kt mới: một Scaffold/NavigationBar dùng icons ChatBubble/People/Call/Person hiện có. Only selected current tab; bấm lại selected tab no-op. Padding bottom được consume trước nested screen Scaffold; không nhân đôi system insets. Khi IME mở ở main form/search call, bar ẩn để không chồng keyboard; hiện lại khi đóng IME.
- MainActivity.kt: thêm CALL_HISTORY/CALL_HISTORY_DETAILS; render cả bốn main routes trong Scaffold chung. Existing currentRoute + SaveableStateHolder tiếp tục dùng, không có stack duplicate. VM history được tạo trong SessionViewModels store, bị clear/cancel khi đổi user/session. Back main tabs về Chats (hoặc đóng IME trước); details về Calls; Search vẫn về origin; room vẫn về roomReturnRoute. Auth logout trả Login ngoài main scaffold.
- feature/chat/ui/ChatListScreen.kt: bỏ bottomBar riêng và callbacks Contacts/Profile cũ. Giữ header/filter/SearchEntry/FAB/conversation UI.
- feature/contacts/ui/ContactsSearchScreen.kt và feature/settings/ui/ProfileSettingsScreen.kt: showBack mặc định true để giữ tương thích standalone/test; Main truyền false vì đây là tab chính. Giữ Friends A–Z/requests/privacy/phone verification và profile/settings form hiện có. Không thêm edit-profile route giả; profile editor vẫn là form hiện hữu.
- feature/calls/history/CallHistoryRepository.kt, CallHistoryViewModel.kt, CallHistoryScreen.kt mới: read-only history/detail, scoped state, retry/paging/search/filter; không gọi CallViewModel/WebRtcCallClient hoặc permissions.
- res/values/calls_history_strings.xml và values-vi/calls_history_strings.xml: localized VI/EN, MaterialTheme semantic colors.

Backend: media/CallHistory.kt mới và media/CallRoutes.kt bổ sung GET history/detail. Không đổi signaling POST hoặc schema.

Tests: CallHistoryViewModelTest mới, CallHistoryRoutesTest mới, PostgresCallHistoryTest mới, Ui07CallHistoryRenderTest mới. Ui05HeaderRenderTest host ChatListScreen trong MainTabScaffold chung, giữ assertions; Ui06UnifiedSearchLiveTest đổi selectors sang main tab tags vì screen title và tab label nay cùng tồn tại; giữ assertions dữ liệu/identity/keyboard/search và bổ sung 4-tab checks. Không làm yếu expected assertions.

AI hỗ trợ source/tests/docs được liệt kê; nhóm cần review và giải thích khi vấn đáp. Không sửa Auth behavior, messaging/media/voice/WebRTC hoặc DEV-03.
