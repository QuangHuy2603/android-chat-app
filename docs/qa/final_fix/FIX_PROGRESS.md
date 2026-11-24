> **Cập nhật mới nhất 16/11/2026:** Port 55484 đã được duyệt và QA PostgreSQL chạy thành công. Migrations PASS;15 tables,33 indexes,15 FKs. 43 live API/WS checks +11 persistence/oversize checks PASS. READY FOR FULL MANUAL QA; chưa production/submission. Các dòng BLOCKED do Docker/port bên dưới là lịch sử và được thay thế bởi POSTGRESQL_INTEGRATION_RESULTS.md / LIVE_API_TEST_RESULTS.md / FINAL_RUBRIC_GAP_ANALYSIS.md. Không sửa production source trong lượt này.

# Tiến độ sửa lỗi — kết quả bàn giao

Ngày chốt: 16/11/2026. Trạng thái chỉ phản ánh bằng chứng source/automated; không đại diện cho manual/device/production verification.

| ID | Nguyên nhân gốc / mức | Thay đổi chính | Kiểm chứng | Trạng thái |
|---|---|---|---|---|
| IND-01 | Backend thiếu kiểm tra block ở direct WS/forward; HIGH | Thêm kiểm tra quyền hai chiều ở repository/service/routes và WS; không áp vào group | `BlockedDirectMessagingTest`: REST direct/forward/WS bị từ chối, chiều ngược, unblock, group vẫn hoạt động | VERIFIED (automated, in-memory) |
| IND-02 | Có phone lookup/discoverability nhưng không có bước chứng minh sở hữu số; HIGH | Endpoint OTP E.164, cờ dev/test tường minh, UI Contacts; production không giả lập SMS | `PhoneVerificationRoutesTest`, config tests, Android Contacts tests; privacy response không tiết lộ số; request/attempt limits | PARTIAL — SMS thật chưa cấu hình |
| IND-03 | `java.time` dùng ở minSdk 24 nhưng thiếu desugaring; HIGH | Bật core library desugaring và dependency; formatter tạo locale theo thời điểm gọi | lint 0 errors; Android unit tests pass | FIXED / AUTOMATED VERIFIED; API 24/25 cần máy thật |
| IND-04 | Reconnect có thể tái sử dụng access token cũ; MEDIUM | Suspend token resolver, refresh 1 lần khi 401, tối đa 8 lần reconnect; không fallback token cũ | `WebSocketReconnectTokenResolverTest`, `OkHttpChatWebSocketClientTest` fake transport | VERIFIED (automated transport mock) |
| IND-05 | WS server dùng frame limit không thực tế; MEDIUM | Giới hạn frame 256 KiB, media tiếp tục đi HTTP upload | Backend full tests/build; không có fuzz/DoS benchmark | FIXED; giới hạn chưa fuzz/benchmark |
| IND-06 | `tokenAccessor` dùng `runBlocking`, có thể block caller/UI; MEDIUM | Chuyển token callback sang suspend; push/media lấy token trong IO path | Android test suite và assemble pass; không có ANR/device measurement | FIXED / AUTOMATED VERIFIED; manual performance pending |
| IND-07 / BUG-05 | Một số thông báo/notification/fallback hardcoded; MEDIUM | Resources English/Vietnamese cho MainActivity, previews, attachments/location | lint 0 errors; Android build/test pass | FIXED / AUTOMATED VERIFIED |
| IND-08 | README nói thiếu migration V005/V006; MEDIUM | Đồng bộ hướng dẫn migrations V001–V006 và trạng thái thủ công | Source/docs review; không áp migration | FIXED (documentation); schema application chưa xác minh |
| IND-09 | Android backup policy có thể chứa dữ liệu cache; MEDIUM | Chưa đổi chính sách vì chưa có thiết bị/backup evidence | Không chạy backup/restore | PARTIAL — cần quyết định privacy và xác minh thiết bị |
| IND-10 | Cấu hình secret fallback phụ thuộc APP_ENV; MEDIUM | Production session validation fail-closed khi DB unavailable; OTP dev flag bị chặn ở production | `AppConfigTest`, production-no-DB regression test | PARTIAL — cần rà deployment secret/config thật |
| BUG-01 / BUG-10 | `mobile-main` không có `.git`, lịch sử đóng góp không thể xác minh; CRITICAL (submission) | Không tạo/chép history; so sánh path với refs local của `android-chat-app` | So sánh tên file với các ref local/tracking hiện có; không có content provenance/remote fetch | BLOCKED — nhóm tích hợp vào canonical repo |
| BUG-02 | Cleartext debug chỉ cho loopback, USB reverse chưa kiểm trên máy; HIGH | Không mở rộng quyền mạng khi chưa cần; hướng dẫn ADB reverse cho manual | Source review; ADB server không chạy, thiết bị không truy cập | PARTIAL — pending A71 |
| BUG-03 | DB/backend runtime cần xác minh; HIGH | Hỗ trợ test/dev in-memory; production auth checks fail-closed nếu DB thiếu | PostgreSQL read-only ready; backend health không phản hồi; full tests dùng fixture | PARTIAL — chưa live API/PostgreSQL integration |
| BUG-04 | Chỉ thấy Word AUTH, chưa thấy báo cáo Word hợp nhất; HIGH (submission) | Không tự bịa báo cáo/đóng gói thay nhóm | Inventory: 1 DOCX AUTH, 1 PPTX, 66 screenshots, debug APK; không thấy ZIP tổng | BLOCKED — SUBMISSION PENDING |
| BUG-07 | Android Studio Preview cause chưa chứng minh; LOW | Không thay cấu hình chỉ để xử lý giả định | Không chạy Android Studio UI preview | NOT TESTED |
| BUG-08 | Lint warnings/API deprecation còn; LOW–MEDIUM | Sửa lỗi lint và các nguyên nhân trực tiếp; không suppress hàng loạt | 0 errors, 59 warnings, 2 hints | PARTIAL — backlog warning |
| BUG-09 | Báo cáo bàn phím Samsung Pass/Laban chưa tái hiện; MEDIUM | Không thay input/security policy nếu chưa có reproduce | Không thao tác A71 | NOT TESTED |
| BUG-11 | PostgreSQL chưa có migration ledger; HIGH | Không tạo ledger/không chạy DDL trên DB hiện hữu | Phase 4 catalog ghi 14 bảng, audit trước đó liệt kê 15; QA migration source định nghĩa 15. Phase 5 dừng do port conflict, chưa query live catalog | BLOCKED — requested port reserved; QA DB đã được cho phép |
| BUG-12 | Activity/Compose rotation chưa có manual regression hiện hành; MEDIUM | Giữ `activeSessionId`/`rememberSaveable` logic hiện hữu; test logic gần production đã có | Automated nav tests/build; không chạy Activity instrumentation/device | PARTIAL — `PENDING MANUAL QA` |
| BUG-13 | Cần xác minh session revoke khi DB/auth validation bật; HIGH | Production middleware luôn yêu cầu session validation; DB unavailable fail-closed | Backend auth/session tests + production no-DB test | VERIFIED ở test path; live PostgreSQL session path pending |
| MEDIA/CALL | Không thể chứng minh upload/file/audio/WebRTC end-to-end trên thiết bị; HIGH feature evidence | Không tuyên bố live completion; giữ source/test; hướng dẫn test chủ động | Backend/media + Android unit tests; không dùng camera/mic/audio/peer | PARTIAL; WebRTC hai chiều BLOCKED |
| QA-TEST-HANG | `DevServerTest` từng dùng Netty `start(wait=true)`; MEDIUM | Thay bằng `testApplication` và fixture in-memory | Full backend `build` kết thúc hữu hạn | FIXED / VERIFIED |

## Build và regression cuối

- Android: `./gradlew testDebugUnitTest lintDebug assembleDebug` — `BUILD SUCCESSFUL`; 23 suites, 133 tests, 0 failures, 0 errors, 0 skipped.
- Backend: `./gradlew.bat build` — `BUILD SUCCESSFUL`; 12 suites, 72 tests, 0 failures, 0 errors, 0 skipped.
- Android lint: 0 errors, 59 warnings, 2 hints.
- APK debug: `android-app/app/build/outputs/apk/debug/app-debug.apk` (~66.2 MB).
- PostgreSQL integration: BLOCKED vì requested port 55432 nằm trong excluded range; QA DB đã được cho phép, nhưng resources failed-start đã rollback. Không có ghi dữ liệu hoặc migration.

Chi tiết bằng chứng: [REGRESSION_TEST_REPORT.md](REGRESSION_TEST_REPORT.md), [FINAL_LINT_REPORT.md](FINAL_LINT_REPORT.md), [BACKEND_INTEGRATION_REPORT.md](BACKEND_INTEGRATION_REPORT.md).

## Phase 5 — Backend integration và readiness

| Hạng mục | Expected | Actual | Trạng thái |
|---|---|---|---|
| QA Docker preflight | Đọc collision container/volume và cổng 55432 trước khi tạo | Client/API hoạt động; exact names không trùng; 55432 nằm trong Windows excluded range 55384–55483; failed-start container/volume đã rollback, không chạy PostgreSQL | BLOCKED — port conflict |
| SQL migrations V001–V006 | Chạy trên DB QA mới, 15 tables + constraints/indexes verify | Static review: 15 bảng dự kiến. SQL execution/catalog verify dừng vì port conflict | BLOCKED |
| Backend live `/health` + API | Ktor chạy với PostgreSQL QA thật | Backend chưa chạy; port 8080 không phản hồi | BLOCKED |
| Live security/persistence | REST/WS/media ACL và restart persistence PASS | Không gửi request, không restart DB/backend | BLOCKED |
| Full Android regression | Fresh run, test/lint/debug build PASS | `--rerun-tasks`: 23 suites/133 tests PASS, 0 fail/error/skip; lint 0 errors, 59 warnings, 2 hints; build PASS | VERIFIED |
| Full backend regression | Fresh run, all tests/build PASS | `--rerun-tasks`: 12 suites/72 tests PASS, 0 fail/error/skip; build PASS. Logs confirm DB_URL absent | VERIFIED (fixture) |
| Manual QA start gate | Bắt đầu chỉ sau integration hoàn tất | User yêu cầu chờ integration; chưa cài app/đụng A71 | NOT READY |

Docker confirmation: Agent terminal trả Docker 29.8.0/Desktop 4.92.0, `postgres-android-chat` vẫn running trên `pgdata_android_chat`. Docker run bị từ chối bind 55432; `netsh` xác nhận exclusion. Không tự chọn port khác theo chỉ thị dừng khi có conflict.

Chi tiết Phase 5: [POSTGRESQL_INTEGRATION_RESULTS.md](POSTGRESQL_INTEGRATION_RESULTS.md), [LIVE_API_TEST_RESULTS.md](LIVE_API_TEST_RESULTS.md), [SECURITY_INTEGRATION_RESULTS.md](SECURITY_INTEGRATION_RESULTS.md), [FULL_REGRESSION_RESULTS.md](FULL_REGRESSION_RESULTS.md), [FINAL_RUBRIC_GAP_ANALYSIS.md](FINAL_RUBRIC_GAP_ANALYSIS.md), [PRE_MANUAL_QA_CHECKLIST.md](PRE_MANUAL_QA_CHECKLIST.md).
