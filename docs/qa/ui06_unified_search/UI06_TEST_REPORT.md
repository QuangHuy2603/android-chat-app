# UI-06 — Kiểm thử

Ngày 2026-11-17. Thiết bị Samsung Galaxy A71 R58N221253X, Android 11/API30. Production app dùng Backend QA :18080 và PostgreSQL android_chat_qa :55484. Không dùng emulator. APK cập nhật bằng install -r, không uninstall/clear data.

## Kết quả tự động

| Kiểm tra | Kết quả | Bằng chứng |
|---|---|---|
| assembleDebug + assembleDebugAndroidTest | PASS | android-regression.txt |
| Android unit | 164 tests, 26 suites, 0 failures/errors/skipped | regression-counts.json |
| Android lint | 0 errors, 60 warnings, 2 hints | android-regression.txt, app/build/reports/lint-results-debug.html |
| Backend auth/phone privacy unit | 15 tests, 2 suites, PASS | backend-auth-privacy-unit.txt |
| A71 instrumentation | 12 tests PASS | a71-final-tests.txt |

Lint baseline trước UI06: 59 warnings/2 hints. Một advisory UseKtx mới ở private preferences editor; commit trả Boolean được kiểm tra trên Dispatchers.IO. Không suppress lint. Backend tests dùng Ktor test repositories/fixtures; đây là UNIT, không thay cho PostgreSQL integration.

## Real-device/live API

Ui06UnifiedSearchLiveTest chạy MainActivity và production repositories, đăng nhập thật QA17/18. Kết quả chi tiết ui06-live-results.json:

- Hai entry mở đúng một screen, một TextField được focus, Samsung IME hiện; header/content không chồng nhau. Header Back về origin; hardware Back đóng IME rồi về origin. Filter Nhóm và Contacts section Lời mời giữ nguyên.
- Empty Recent thật, query không tự ghi history, demo03 username và Demo User 03 displayName trả đúng user19. Người bạn đã có mở lại direct57; conversation search mở cùng57. Không tạo conversation cặp mới.
- Nonfriend20 mở public sheet, không gửi request. Chọn20/19 cho Recent newest-first, không trùng; tap Recent đúng peer. A logout/B login không thấy query/history A; A login lại thấy history riêng.
- Verified/discoverable synthetic phone có sẵn từ UI04 trả đúng QA user, public results không trả email/phone. Không tạo hoặc thay phone/privacy fixture trong UI06.
- No-match empty state, rapid-query latest result, keyboard close, UI05 account header đều được assert.
- Snapshot đọc-only qa-demo-before.json/qa-demo-after.json xác nhận profiles, friends, requests, blocks và messages không đổi. Session thử đăng nhập/đăng xuất có lifecycle bình thường; digest không bao gồm last_seen/session timestamps.
- Original session active, theme/language và hai raw Recent keys được khôi phục trong finally; private credential input bị xóa. Không có credentials trong báo cáo.

## Instrumentation dùng dữ liệu kiểm soát

AuthEntryScreenTest 6, Ui04ContactsDeviceTest 2, Ui05HeaderRenderTest 1, Ui06SearchRenderTest 1, Ui06UnifiedSearchLiveTest 1, ThemeRootDeviceTest 1 = 12. Các render tests chạy trên A71 nhưng repository fixture không phải live Backend. Render search kiểm font1.3 cục bộ, tên dài ellipsis, ngang nhiều Recent, cuộn kết quả rồi Clear, Light/Dark. Không đổi font hệ thống.

Android unit bổ sung 9 ca về recent cap/dedup/order, explicit selection, owner isolation, public metadata/deleted visibility, network failure, canceled selection, stale owner response, local write/remove failure và exact ID match. Existing Contacts/search/relationship tests tiếp tục PASS. Friend request/accept/reject/block/unfriend không được thao tác live trong lượt UI06 vì task cấm tạo/đổi relationships; chỉ regression unit/controlled UI và live existing friend navigation.

## Ảnh thật và kiểm tra trực quan

Sáu ảnh bắt buộc trong screenshots/ được lấy từ MainActivity/live API: unified_search_from_chats.png, unified_search_from_contacts.png, unified_search_keyboard.png, unified_search_recent.png, unified_search_results.png, unified_search_dark.png. Recent populated là QA users20/19 được chủ động chọn, không hardcode production.

Hai ảnh font13_light/dark dùng controlled fixture, không gắn nhãn live. Đã xem ảnh để kiểm header, Recent, results, IME và theme. Review phát hiện scroll anchor cũ có thể che title khi vào từ Contacts: sửa reset outer scroll khi blank query/nạp Recent; bổ sung assertion title hiển thị vào live helper rồi chạy lại regression.

Historical a71-initial-recent-wait.txt chứa lần FAIL do test click trước async render; không tính PASS. Helper sau đó chờ Recent rows thực sự render. Không sửa production search semantics để che lỗi test.

Không có ba ảnh tham khảo gốc trong attachment hiện tại; bố cục triển khai theo mô tả, không tuyên bố so pixel với Zalo. Các giới hạn chưa kiểm live ghi trong UI06_REMAINING_ISSUES.md.
