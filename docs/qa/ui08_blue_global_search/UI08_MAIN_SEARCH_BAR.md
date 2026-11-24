# UI-08 — Shared persistent Main Search

MainTabScaffold.topBar render đúng một MainSearchTopBar cho selected CHATS/CONTACTS/CALLS/PROFILE. Component nằm ngoài route SaveableStateProvider và scroll content nên không cuộn theo nội dung. Một Main Scaffold chung, không tạo Main Scaffold/NavHost/Activity thứ hai; screen-local Scaffold hiện hữu chỉ render nội dung/header của screen.

MainSearchTopBar: statusBarsPadding, Row margin12dp/gap8dp; SearchEntry weight1 có min48dp, radius16dp, icon Search20dp + placeholder Tìm kiếm; icon + có target48dp. Không editable field/focus target ở Main bar. Toàn bộ SearchEntry Surface clickable, Button semantics, theme surface/onSurfaceVariant; không disabled TextField, không viền đen và không QR.

Bỏ per-screen SearchEntry khỏi ChatListScreen và ContactsSearchScreen, bỏ các callbacks cũ tại Main wiring. Giữ chat displayName/avatar/connection header ngay bên dưới global bar, filter/FAB/bottom nav giữ chức năng. Contacts giữ title/3sections/A–Z/privacy/requests. Profile editor và Settings hiện hữu giữ nguyên.

Call History: mặc định không hiện ô tìm thứ hai. Text action Lọc lịch sử cuộc gọi mở local filter có label riêng, hỗ trợ name/username trên history đã tải như UI07; Close clear query/ẩn field. Global bar trên Calls vẫn mở UnifiedSearchScreen tìm user/conversation. Không đổi CallHistoryRepository/ViewModel hoặc state machine.

Tap main Search ở bất kỳ tab gọi beginSearch(currentRoute). UnifiedSearchScreen hiện hữu tự focus/show IME; Back header quay đúng origin; hardware Back đóng IME trước. No second SearchScreen, history/revalidation/owner isolation giữ nguyên. Main bottom nav ẩn khi IME main form/filter mở để không chồng keyboard; trở lại khi đóng IME. Search/details ẩn main chrome như UI07.

Nút + mở DropdownMenu ngắn: Tạo nhóm gọi existing CreateGroupScreen, Tìm/thêm bạn gọi cùng UnifiedSearchScreen. Không submit group/request/call khi mở menu. createGroupReturnRoute lưu tab gốc cho header/hardware Back; existing FAB từ Chats lưu origin Chats. Create success dùng origin cho roomReturnRoute, không thay business API.

Production thêm MainSearchTopBar.kt, chỉnh MainTabScaffold.kt/SearchEntry.kt/MainActivity.kt; chỉnh ChatListScreen/ContactsSearchScreen và UI local filter của CallHistoryScreen. Profile/Contacts/Chat lists thêm test tags để đo pinned bar. Resources main_search_strings.xml VI/EN. Tests chuyển selectors sang main_search_entry, host shared Scaffold đúng kiến trúc, không xóa assertions cũ.
