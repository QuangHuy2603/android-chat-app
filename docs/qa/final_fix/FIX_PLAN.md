# Kế hoạch sửa lỗi và xác minh

Ngày thực hiện: 16/11/2026. Workspace được yêu cầu: `D:\HCMUTE\LapTrinhDiDong\mobile-main`.

## Mục tiêu

Sửa các lỗi có bằng chứng trong audit độc lập, chạy full Android/backend automated regression, đưa Android lint về 0 errors, giữ nguyên API tương thích, và bàn giao giới hạn xác minh rõ ràng theo rubric. Mục tiêu là technical handoff có bằng chứng; không tự tuyên bố đạt 60/60 khi còn cần PostgreSQL, Samsung A71, bộ hồ sơ nhóm hoặc peer WebRTC thật.

## Ranh giới an toàn

- Chỉ sửa source trong `mobile-main`; không sửa checkout `java-chat-app`.
- Không tạo hoặc sửa dữ liệu, schema, container hay volume PostgreSQL hiện hữu. PostgreSQL chỉ được kiểm tra trạng thái/catalog ở chế độ đọc.
- Không khởi động backend sống, ADB server, emulator; không cài app, reset thiết bị, phát/ghi âm hay khởi tạo cuộc gọi.
- Không tạo hoặc sửa Git history, attribution, branch, commit; không chép `.git`.
- Không đưa credential/secret/token vào source hoặc báo cáo. Không ghi mã OTP vào log.
- OTP dùng adapter in-memory dành cho dev/test, bật tường minh; production cần SMS provider thật.

## Thực hiện theo nhóm lỗi

1. **Authorization chat:** kiểm tra quan hệ block ở direct conversation creation, message forward/REST và WebSocket; group chat không dùng quy tắc block direct. Bổ sung test chặn hai chiều, unblock và group.
2. **Phone discovery:** thêm đăng ký/xác minh số E.164 bằng provider dev/test có giới hạn; mặc định/production từ chối khi thiếu SMS thật; kiểm tra privacy, giới hạn dò số và thử OTP.
3. **Compatibility/lint:** bật core-library desugaring cho `java.time`, sửa notification constant, locale/time formatter và chuỗi giao diện; không thêm lint baseline hoặc suppress hàng loạt.
4. **WebSocket:** token được resolve bất đồng bộ mỗi lần kết nối; 401 cho phép một refresh rồi dừng nếu vẫn unauthorized; reconnect có giới hạn; server frame giới hạn 256 KiB.
5. **Lifecycle/token access:** bỏ `runBlocking` ở đường lấy token của `MainActivity`; chuyển callback upload/push sang suspend provider.
6. **Harness/regression:** đổi `DevServerTest` thành `testApplication`, chạy toàn bộ backend và Android unit-test suites, lint và debug APK.
7. **Readiness:** đối chiếu rubric, Docker/DB chỉ đọc, Git provenance/submission và hướng dẫn A71. Mọi phụ thuộc bên ngoài được ghi PARTIAL/BLOCKED/PENDING.

## Điều kiện dừng an toàn

Phase 5 đã được người dùng cho phép tạo PostgreSQL QA riêng. Docker API truy cập được, exact container/volume names trống, nhưng host port 55432 thuộc Windows excluded range; failed-start container/volume đã rollback. Không trỏ test sang DB hiện hữu; chờ người dùng chọn/cho phép port khác. Device QA và WebRTC media hai chiều để chủ thiết bị/nhóm thực hiện. Không có `.git` trong snapshot chính, vì vậy báo cáo không tự gán nguồn gốc file.

## Kết quả

Kế hoạch đã thực hiện đến automated handoff. Kết quả, lệnh, số liệu và blocker được ghi trong [FIX_PROGRESS.md](FIX_PROGRESS.md), [REGRESSION_TEST_REPORT.md](REGRESSION_TEST_REPORT.md), [BACKEND_INTEGRATION_REPORT.md](BACKEND_INTEGRATION_REPORT.md) và [FINAL_TECHNICAL_READINESS.md](FINAL_TECHNICAL_READINESS.md).
