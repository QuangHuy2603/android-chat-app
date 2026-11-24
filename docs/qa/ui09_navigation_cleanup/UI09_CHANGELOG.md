# UI-09 — Files và thay đổi

Production dưới android-app/app/src/main/java/vn/edu/hcmute/androidchat/:

- core/session/MainSearchTopBar.kt: đúng2DropdownMenuItems Tạo nhóm + Lời mời kết bạn, callback onFriendRequests riêng; bỏ action Tìm/thêm bạn. Idle blue/Search/+ styling UI081 không đổi, không QR.
- core/session/MainTabScaffold.kt: truyền callback Requests đến shared top bar. Main4tabs/chrome/insets không đổi.
- MainActivity.kt: FRIEND_REQUESTS/PRIVACY detail routes, requestsReturnRoute session-local và primary-route guard; Requests Back về origin, Privacy Back về Profile (hardware Back đóng IME trước nếu đang nhập). CONTACTS luôn FRIENDS. Profile privacy callback nối trực tiếp detail. Existing Search/CreateGroup logic giữ nguyên.
- feature/contacts/ui/ContactsSearchScreen.kt: bỏ LazyRow/FilterChip selection hoàn toàn, section là input cố định thay internal rememberSaveable selection. Title Requests là Lời mời kết bạn, title Privacy là Riêng tư. Giữ existing incoming/outgoing actions, error/loading/retry/empty, A–Z rows/direct/unfriend/block, phone verification/discoverability/contact-sync consent/blocked list/unblock. Thêm stable tags cho các mode/friend row/discoverability để kiểm thử, không đổi ViewModel business.
- feature/settings/ui/ProfileSettingsScreen.kt: thêm required callback và Surface navigation row Riêng tư ngay sau language options, divider/spacing/MaterialTheme, min48dp. Không thêm decorative icon hoặc đổi profile/theme/language/save/logout logic.
- res/values/main_search_strings.xml, values-vi/main_search_strings.xml: Friend requests/Lời mời kết bạn; remove old main_find_people menu label.

Tests: Ui04ContactsDeviceTest chuyển entry section cũ sang shared Plus detail trong controlled host, giữ friend ordering/direct/unfriend assertions. Ui05HeaderRenderTest/Ui07CallHistoryRenderTest/ThemeConsistencyDeviceTest cập nhật callback signatures, không bỏ assertions. Ui09RelocatedPanelsTest mới2cases: accept/reject/cancel/unblock callbacks trên fake repository, owner-specific requests/privacy/query/empty friends trong Light/Dark. Ui06UnifiedSearchLiveTest thêm Requests4origins, Privacy placement/header+hardware Back, Friends-only/no blank chip row và exact authenticated API snapshots cho A/B. Query/privacy/search business không thay.

AI hỗ trợ UI source/tests/reports trên; nhóm cần review và giải thích khi vấn đáp. Không có friend/group/user/message seed mới trong production, không mutation demo relationships từ tests.
