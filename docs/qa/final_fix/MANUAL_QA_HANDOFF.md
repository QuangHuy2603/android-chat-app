# Hướng dẫn Manual QA — Samsung Galaxy A71

## Phạm vi và an toàn

Hướng dẫn này dành cho chủ thiết bị thao tác. Trong lượt sửa, không có ADB session nào được khởi động, app nào được cài, hoặc âm thanh/cuộc gọi/ghi âm nào được kích hoạt. Dùng tài khoản và dữ liệu thử nghiệm; không đưa mật khẩu, JWT, refresh token, OTP thật hoặc dữ liệu cá nhân vào screenshot/log. Không reset thiết bị/ứng dụng và không chạy migration trên PostgreSQL nhóm.

APK debug mới: `android-app/app/build/outputs/apk/debug/app-debug.apk` (66,008,175 bytes, Phase 5 rebuild). Bản này dành cho QA, không phải release artifact.

## 0. Điều kiện trước khi bắt đầu

1. Xác nhận backend/API đang chạy bằng cấu hình dev/test đã review và DB test được nhóm cho phép dùng. Tại lần bàn giao này, backend `127.0.0.1:8080/health` chưa phản hồi; cần khởi động backend riêng trước test API.
2. **Không** trỏ thử nghiệm ghi dữ liệu vào DB/volume hiện hữu cho đến khi schema/migration được rà soát. Nếu cần persistence, tạo DB test disposable theo phê duyệt nhóm.
3. Cấp phát hai user thử nghiệm tổng hợp A/B và một nhóm; ghi lại phiên bản app, Android build/API level, backend build, thời gian bắt đầu. Không chia sẻ password.
4. Nếu dùng USB debugging, chính chủ thiết bị xác nhận lời nhắc RSA. Khi backend local sẵn sàng, lệnh tùy chọn từ Windows PowerShell:

   ```powershell
   & 'C:\Users\huy\AppData\Local\Android\Sdk\platform-tools\adb.exe' devices
   & 'C:\Users\huy\AppData\Local\Android\Sdk\platform-tools\adb.exe' reverse tcp:8080 tcp:8080
   & 'C:\Users\huy\AppData\Local\Android\Sdk\platform-tools\adb.exe' install -r 'D:\HCMUTE\LapTrinhDiDong\mobile-main\android-app\app\build\outputs\apk\debug\app-debug.apk'
   ```

   Lệnh cài đặt sẽ cập nhật app trên máy; chỉ chủ máy tự chạy khi sẵn sàng. Nếu không dùng USB, dùng Android Studio/luồng cài debug do nhóm lựa chọn. Kiểm tra API base URL/network security theo môi trường, không mở cleartext toàn mạng chỉ để test.

## 1. Cài đặt, khởi động và quyền (R01)

- Cài APK và mở app. Kỳ vọng: không crash; login/register hiển thị đúng locale mặc định.
- Xem runtime permission requests đúng thời điểm; từ chối quyền không cần thiết và kiểm app còn điều hướng được.
- Nếu UI/API lỗi, ghi màn hình, bước tái hiện và thời điểm; che thông tin nhận dạng trước khi lưu.

## 2. Đăng ký, đăng nhập và hồ sơ (R02)

- Tạo user A bằng dữ liệu thử; đăng xuất, đăng nhập lại với thông tin đúng.
- Thử dữ liệu sai/thiếu; kỳ vọng thông báo lỗi rõ, không treo và không lộ thông tin nhạy cảm.
- Sửa display name/avatar/bio/language nếu có; đóng/mở app và kiểm trạng thái đã lưu.

## 3. Session, refresh, logout và đổi tài khoản (R03)

- Để app hoạt động qua refresh token (hoặc cấu hình test token ngắn hạn), kiểm API/WS tiếp tục dùng được.
- Logout A; mở lại protected screen hoặc socket cũ. Kỳ vọng phiên cũ bị từ chối.
- Login B; kiểm chat list, profile, contacts, notification preview và local cache không hiện dữ liệu A.
- Không chụp/log bearer token để báo lỗi.

## 4. OTP/dev-only, discovery và privacy (R04)

- Endpoint test OTP chỉ hoạt động khi backend bật tường minh `APP_ENV=dev|test` và `PHONE_VERIFICATION_DEV_ENABLED=true`. Production chưa có SMS provider và sẽ trả unavailable; không coi developmentCode là SMS thật.
- Nhập số E.164 hợp lệ; nhận mã hiển thị dev, verify đúng mã, kỳ vọng số ở trạng thái verified nhưng discovery ban đầu OFF.
- Nhập mã sai 5 lần: các lần thử bị từ chối; xin code quá 3 lần/15 phút: bị rate-limit.
- Khi OFF, requester B tra số A và nhận cùng dạng not-found với số không tồn tại. Bật ON, tra số A, public response không được trả số thô.
- Tắt discovery, xác nhận lookup lại ẩn; kiểm user chưa verify không thể bật discoverability.

## 5. Tìm kiếm, kết bạn, block/unblock (R05)

- B tìm A theo username/điện thoại khi discoverable; gửi friend request, A chấp nhận; kiểm danh sách hai bên.
- A block B; B thử mở direct room, gửi tin qua UI và nếu có API/WS test client thì gọi trực tiếp. Kỳ vọng từ chối ở server, không chỉ ẩn nút.
- Kiểm cả hướng A→B/B→A theo contract; bỏ block rồi thử gửi lại.
- Thử group chung trong khi có block; group message phải tiếp tục theo policy group hiện hành.

## 6. Chat 1-1 và realtime (R06)

- A gửi plain text, B nhận; kiểm timestamp, ordering, ACK/delivered/read state theo contract.
- Kill/reopen app (không clear storage), kiểm reconnect và queue không tạo duplicate hoặc mất pending message.
- Tắt/bật Wi‑Fi hoặc tạm mất mạng do người dùng thao tác; kiểm trạng thái reconnect. Không đổi token/log thủ công.
- Để access token test hết hạn, thử reconnect; kỳ vọng provider lấy token hợp lệ, refresh tối đa một lần khi 401 và dừng nếu unauthorized tiếp tục.
- Gửi payload hợp lệ gần giới hạn; frame quá lớn phải bị server giới hạn an toàn.

## 7. Group chat (R07)

- Tạo group với A/B; gửi/nhận message; thêm/xóa thành viên theo quyền.
- User ngoài nhóm thử truy cập lịch sử/gửi message; server phải từ chối.
- Block giữa hai thành viên không làm hỏng group nếu contract không yêu cầu điều đó.

## 8. Rotation, draft và lifecycle (R08)

- Mở chat, nhập draft chưa gửi, xoay portrait ↔ landscape vài lần. Kỳ vọng vẫn ở đúng room và draft còn.
- Quay về chat list, background/foreground app, mở lại room; kiểm không duplicate request/message.
- Tạo draft ở A, logout/account switch sang B; nội dung A không rò sang B.
- Ghi phiên bản Android, kết quả xoay màn hình và screen recording nếu có thể (không gồm credentials).

## 9. English/Vietnamese và notifications (R09)

- Chuyển EN/VI trong app; kiểm Contacts, auth/chat error, media labels, toast/fallback title, notification preview.
- Nếu cài từ app bundle, kiểm ngôn ngữ có sẵn; lint còn `AppBundleLocaleChanges`, release bundle chưa xác minh.
- Kiểm notification permission trên Android hiện tại; notification không để lộ nội dung nhạy cảm theo cài đặt user.

## 10. Ảnh, video, tệp và PDF (R10)

- Dùng picker chủ động chọn một ảnh nhỏ, một video được hỗ trợ, tệp thường và PDF; gửi tới B.
- Kiểm tiến độ/lỗi upload, loại MIME/size, thumbnail/preview và download; mở file bằng ứng dụng phù hợp.
- Thử hủy picker/request hoặc mất mạng; app phải báo lỗi và không gửi trạng thái thành công giả.
- Test file bất hợp lệ/oversize chỉ trên môi trường test; xác nhận server từ chối mà không crash.
- Không dùng file cá nhân/nhạy cảm. Lưu media artifact chỉ khi được nhóm cho phép.

## 11. Voice message (R11)

- Chỉ khi chủ thiết bị sẵn sàng: cấp microphone permission, tự nhấn record, dừng, gửi, rồi tự nhấn play trên A/B.
- Kiểm cancel/permission denied/empty recording/network failure; waveform/duration/state không được báo thành công giả.
- Không tự động phát hoặc ghi âm; nếu không muốn kiểm audio, đánh dấu `NOT TESTED`.

## 12. Call/WebRTC (R12)

- Không đánh dấu media call PASS chỉ vì signaling hoặc UI chuyển trạng thái.
- Cần user chủ động bắt đầu cuộc gọi với peer thứ hai có WebRTC engine thật; kiểm audio/video hai chiều, accept/reject/end, permission, đổi mạng và cleanup.
- Nếu chỉ một thiết bị/không có peer thật, ghi `BLOCKED — SECOND WEBRTC PEER REQUIRED`; không dùng WebSocket-only client làm bằng chứng media.
- Không tự động mở mic/camera, phát âm thanh hoặc khởi chạy cuộc gọi.

## 13. Persistence/backend/API smoke (R13)

- Sau khi DB test riêng được chấp thuận và backend live, kiểm `/health`, register/login/logout, profile, contacts, direct/group, block, media upload/download, WS auth.
- Khởi động lại backend **chỉ trong môi trường DB test disposable**; xác nhận user/session/chat/file metadata persist theo contract.
- Không chạy restart/migration test trên container PostgreSQL hiện hữu.

## 14. Kết quả và đóng vòng (R14)

Cho mỗi bước, ghi `PASS`, `FAIL`, `BLOCKED` hoặc `NOT TESTED`, Android/API version, app build, backend/DB test build, bước tái hiện, expected/actual, screenshot/log đã loại secret. Lưu kết quả dưới `docs/qa/` theo tên mới có ngày; giữ nguyên audit cũ. Mở ticket cho mọi crash, auth bypass, data leak, persistence loss, duplicate message hoặc lỗi permissions.

## Test record template

```text
Test ID:
Status (PASS/FAIL/BLOCKED/NOT TESTED):
Date/time and tester:
Device / Android API:
App build / backend build:
Preconditions (no credentials):
Steps:
Expected:
Actual:
Evidence path (sanitized):
Notes / issue ID:
```
