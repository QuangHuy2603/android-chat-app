# UI-06.1 — Danh bạ có Search Entry trực tiếp

Ngày 2026-11-17. Phạm vi: Contacts UI và shared Search Entry; giữ nguyên UnifiedSearchScreen, MainActivity navigation, Auth, Backend/search repositories, PostgreSQL và messaging/media/calls.

## Thay đổi

| File dưới android-app/app/src/ | Thay đổi |
|---|---|
| main/java/vn/edu/hcmute/androidchat/feature/search/ui/SearchEntry.kt | Component mới tách từ ô entry Chat List: Surface clickable toàn vùng, border1dp, radius24dp, padding16/18dp, chiều cao tối thiểu56dp, Material3 surface/outline/onSurfaceVariant và ripple. Text dùng stringResource VI/EN. Button role rõ ràng, không disabled TextField và không có editable focus target. |
| main/java/vn/edu/hcmute/androidchat/feature/chat/ui/ChatListScreen.kt | Thay block Surface inline bằng SearchEntry; giữ margin, callback, tag chat_search_entry, header/filter/navigation. |
| main/java/vn/edu/hcmute/androidchat/feature/contacts/ui/ContactsSearchScreen.kt | SearchEntry là item đầu phía dưới header, trước ba chips Bạn bè/Lời mời/Riêng tư. Xóa enum SEARCH, chip Tìm bạn, legacy auto-forward và CTA Tìm bạn ở empty friends. Giữ empty text và toàn bộ phần friends/requests/privacy. |
| androidTest/java/vn/edu/hcmute/androidchat/Ui04ContactsDeviceTest.kt | Assert không còn Tìm bạn, entry có click/Button semantics, không có editable text trên Friends; kiểm callback search sau khi xem Privacy; giữ A–Z và các controlled relationship assertions. |
| androidTest/java/vn/edu/hcmute/androidchat/Ui06UnifiedSearchLiveTest.kt | Thêm username demo02, assert entry trực tiếp/không Tìm bạn/không TextField ở Contacts, ảnh Danh bạ Light/Dark; giữ toàn bộ live navigation/IME/recent/privacy/account-boundary assertions. |

Không có SearchScreen mới, không copy màn UI06 hoặc thêm button tìm kiếm riêng. Click của hai entry gọi nguyên callback UI06; chỉ màn tìm kiếm chung có TextField thật và autofocus. Chức năng friend A–Z, request/accept/reject, block/unblock/unfriend, phone verification/discoverability không được viết lại.

## Kiểm chứng

Build/test/lint ghi tại android-regression.txt và regression-counts.json. Device log: a71-tests.txt. Các ảnh trong screenshots/; ui061_contacts_light.png và ui061_contacts_dark.png là MainActivity thật trên Samsung A71/API30, không phải Preview hoặc fake repository.

Android assembleDebug/assembleDebugAndroidTest và 164 unit tests (26 suites) PASS. Lint 0 errors, 61 warnings/2 hints. So với UI06 thêm một UnusedResources advisory cho nhãn ui04_find_people sau khi xóa nút; resource cũ không còn hiển thị, không suppress lint. Không thay dependency hoặc policy production.

Live test dùng production repositories → Backend QA127.0.0.1:18080 → PostgreSQL android_chat_qa:55484. Đăng nhập QA17/18 từ private credentials ngoài repo, không in secrets. Kiểm:

1. Contacts mặc định hiện search entry, Bạn bè selected, friends đã nạp và không có Tìm bạn/ô nhập ngoài.
2. Chạm entry từ Lời mời mở đúng một UnifiedSearchScreen, một editable TextField focused và Samsung IME. Header/content bounds không chồng; Back về đúng Lời mời; hardware Back đóng IME rồi quay về Contacts.
3. Chat entry mở cùng screen và giữ filter Nhóm khi Back.
4. Username demo02/demo03, displayName Demo User03, verified/discoverable synthetic phone hiện hành, existing conversation/direct57, no-match/rapid-query hoạt động. Public phone result không trả email/phone. Không thay privacy fixture.
5. Chọn QA user mới ghi Recent; dedup/order/tap/relogin kiểm lại. Logout A → B không có query/history A; A login lại có Recent riêng.
6. Light/Dark ảnh thật. System preference/root retention dùng ThemeRootDeviceTest, không đổi theme hệ điều hành; original settings/session/recent keys được trả lại.

Bộ device PASS 12 tests trong55.739s, gồm live MainActivity test và controlled render tests Auth/Contacts/header/search/font/theme. Controlled relationship clicks chỉ chạy trên fixture repository, không thay quan hệ QA thật. Không dùng chúng để thay cho live API evidence. Kết quả cuối và restore flags xem a71-tests.txt/ui06-live-results.json; read-only demo digests xác nhận profiles/friends/requests/blocks/messages không đổi. Không uninstall/clear data.

## Giới hạn

Không rerun backend suite vì không sửa Backend. Hidden/unverified/blocked phone chưa tạo ca live mới; giữ coverage và giới hạn UI06. Không thao tác live accept/reject/block/unfriend, không kiểm ba máy hoặc TalkBack/audio. System mode kiểm preference/root, không đổi OS theme. Không tuyên bố đối chiếu Stitch: reference NOT VERIFIED; UI06.1 theo bố cục người dùng chỉ định và Search Entry Chat List hiện hữu đã được duyệt. AI hỗ trợ phần source/test/report nêu trên; thành viên cần review và giải thích khi vấn đáp.
