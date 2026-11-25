# Báo cáo regression cuối

Ngày chạy: 16/11/2026 (Asia/Saigon). Báo cáo dùng XML do lượt chạy Gradle hiện tại tạo, không dùng lại số liệu từ audit cũ.

## Kết quả

| Bộ kiểm thử | Lệnh | Suites | Tests | Pass | Fail | Errors | Skipped |
|---|---|---:|---:|---:|---:|---:|---:|
| Android local unit | `./gradlew testDebugUnitTest lintDebug assembleDebug` trong `android-app` | 23 | 133 | 133 | 0 | 0 | 0 |
| Backend toàn bộ test task | `./gradlew.bat build` trong `backend` | 12 | 72 | 72 | 0 | 0 | 0 |

Không có test bị ignore/skip trong các XML được tổng hợp. Backend `build` bao gồm `test`, `check`, `assemble` và hoàn tất `BUILD SUCCESSFUL`. Android chạy unit test, lint và tạo APK debug trong cùng invocation, `BUILD SUCCESSFUL`.

## Regression được bao phủ

- **Block/direct chat:** tạo direct, forward và WS send bị từ chối khi hai user có block; chiều bị chặn ngược cũng bị từ chối; bỏ block cho phép lại; group chat không bị quy tắc direct làm hỏng.
- **Phone verification/privacy:** format E.164, code sai/đúng, discoverable mặc định OFF, lookup ẩn và số không tồn tại đều cùng phản hồi không tiết lộ tình trạng; public lookup không phát `phone`/`normalizedPhone`; giới hạn 3 request/15 phút và 5 lần thử; provider tắt trả unavailable; production thiếu DB fail-closed.
- **Session/config:** cờ OTP dev/test rõ ràng, không bật được trong production; test auth/session tồn tại cùng toàn bộ backend suite.
- **Realtime Android:** resolve token mới cho kết nối; refresh một lần với 401; refresh failure không gửi token cũ; reconnect bị giới hạn; socket cũ không được dùng để phát message state.
- **Contacts Android:** repository/viewmodel xử lý enrollment, verify, trạng thái lỗi và code dev.
- **Media/backend:** các test upload/download authorization, media storage, push token, call signaling, auth/chat regression hiện có đều chạy trong full suite; chúng không chứng minh upload thật từ A71 hay media WebRTC hai chiều.
- **Harness:** `DevServerTest` dùng `testApplication`; không gọi Netty `start(wait=true)` để giữ tiến trình hay chiếm cổng 8080.

## Artifact và nguồn bằng chứng

- Android JUnit XML: `android-app/app/build/test-results/testDebugUnitTest/TEST-*.xml`.
- Android lint: `android-app/app/build/reports/lint-results-debug.html`, `.sarif`, `.txt`, `.xml`.
- APK được tạo lại Phase 5: `android-app/app/build/outputs/apk/debug/app-debug.apk`, 66,008,175 bytes.
- Backend JUnit XML: `backend/build/test-results/test/TEST-*.xml`.
- Android fresh run `--rerun-tasks`: BUILD SUCCESSFUL sau khoảng 1m48; backend fresh run `--rerun-tasks`: BUILD SUCCESSFUL sau khoảng 50s, ngày 16/11/2026.

## Giới hạn

Backend route tests dùng Ktor `testApplication` và in-memory repositories; media tests dùng test storage/fixtures. Không có PostgreSQL test DB, server API sống, emulator, instrumentation test, ADB session, thiết bị A71 hay peer WebRTC thật. Do đó các test trên xác nhận logic tự động trong fixture, không xác nhận persistence/schema/network ngoài tiến trình.

Phase 5 regression chi tiết trong [FULL_REGRESSION_RESULTS.md](FULL_REGRESSION_RESULTS.md). Tất cả test tasks được thực thi lại; backend test logs xác nhận `DB_URL not set`, vì vậy vẫn chỉ là fixture tests.
