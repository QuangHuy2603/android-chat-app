# UI-07 — Regression

Ngày2026-11-17. Android QA URL http://127.0.0.1:18080; DB android_chat_qa cổng55484. Không Emulator, microphone/camera/audio/calls, uninstall hoặc clear app data.

| Check | Kết quả |
|---|---|
| Android assembleDebug / assembleDebugAndroidTest | PASS |
| Android unit | 168 tests /27 suites,0 failures/errors/skipped |
| Android lint | 0 errors,60 warnings,2 hints; không suppress |
| Full Backend tests + installDist | PASS,75 tests /13 suites |
| PostgreSQL Call History integration | PASS,1 test với nhiều assertions; TEMP/rollback |
| Live QA API | PASS7 checks |
| A71 instrumentation/screenshots | PASS14/14 trong66.615s; 4/4 main tabs kiểm trực tiếp |

Log/counts: android-regression.txt, backend-regression.txt, regression-counts.json, live-api-results.json. Initial integration attempt phát hiện JUnit test method trả assertion exception thay Unit; sửa chữ ký runBlocking<Unit>, giữ nguyên assertions rồi PASS. backend-build-initial.txt là lịch sử lỗi, không tính là PASS.

Android unit mới4 ca: paging/dedup/name+username query+clear; filter Backend/error retry; details denied không giữ old record; session store clear loại non-cancellable late response. Backend route mới2 ca: JWT required/authenticated owner/404, limit/cursor/missed validation. PostgreSQL integration kiểm caller/callee identity, group membership metadata, outsider list/detail denial, paging no duplicates, inactive peer redaction và không infer missed.

Synthetic device render suite mới2 ca PASS, kiểm rows35+, pagination/dedup, username search/clear, correct detail/back/nav hidden/restored, font1.0/1.3 Light/Dark; error/retry/empty. Có log thực tế a71-tests.txt: OK (14 tests). MainActivity live suite bổ sung loop4tabs/selected/no-op repeat, screenshots, empty history, Back/search/room/Login và existing identity guards. Không tạo call/request/message để có ảnh.

QA read-only baseline có thêm digest call_sessions. before/after bằng nhau: profiles/friends/requests/blocks/messages/call_sessions không đổi. Backend/DB UP sau restart; không thay Windows/phone settings. ui06-live-results.json xác nhận original session active, exact theme/language và hai Recent keys khôi phục; private input bị xóa. final-environment.json xác nhận APK cài install-r, reverse18080 còn nguyên và MainActivity đã mở lại.

Real A71 MainActivity: Chats → Contacts → Profile → Calls → Chats, selected state/reselect no-op PASS; bottom bar ẩn ở Search/Room/Login, Search IME/header/hardware Back/Contacts section/Chat filter/identity guards PASS. QA17 empty history đúng live API/PostgreSQL, không seed cuộc gọi. Profile hiện là form tab sẵn có, không có route edit-profile riêng để claim kiểm một màn detail không tồn tại.

Có7 ảnh live: chat_tab.png, contacts_tab.png, calls_tab.png, profile_tab.png, calls_empty.png, calls_light.png, calls_dark.png. Bốn synthetic_calls_font*.png dùng controlled repository, font override cục bộ1.0/1.3, không phải populated production history. Đã xem ảnh4main tabs/Calls Light-Dark và synthetic font1.3: thanh nav không chồng system bar; timestamp wrap hợp lý, không bị cắt; keyboard thu gọn viewport và ẩn main bar theo thiết kế. Danh bạ có thể còn spinner tải connections dù các friend rows đã render; không mở rộng scope sửa request lifecycle.

Lượt device đầu13/14 PASS, test Ui05HeaderRenderTest vẫn host ChatListScreen standalone nên mất nhãn nav sau khi bar chuyển lên root. Sửa host test dùng production MainTabScaffold, giữ nguyên header/nav label assertions; chạy lại full14 PASS. a71-initial-tests.txt lưu lần fail lịch sử.

Call history populated account isolation/authorization kiểm bằng unit và TEMP PostgreSQL; live QA17/18 không có populated call history để claim ca populated cross-account live. Không claim full call recording/WebRTC E2E; khoảng trống WS persistence ghi riêng.
