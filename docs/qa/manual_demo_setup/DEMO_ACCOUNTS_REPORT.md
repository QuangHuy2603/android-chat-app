> Cập nhật Phase 9B: mật khẩu đã đổi theo xác nhận của chính chủ; 10/10 login mới PASS và mật khẩu cũ 401. Phần mô tả mật khẩu Phase 9A bên dưới là lịch sử. Xem DEMO_PASSWORD_CHANGE_REPORT.md và file credentials riêng cho trạng thái hiện tại.

# Phase 9A — Demo accounts report

Ngày 16/11/2026 (Asia/Saigon). Kết quả **PASS: tạo mới 10/10, đăng nhập Auth thật 10/10**. Không có xung đột username/email trong kiểm tra trước tạo. Chỉ tạo đúng demo01–demo10 bằng POST /auth/register, không chèn/reset password bằng SQL.

| Username | Email | Display name | QA user ID | Tạo mới | Login |
|---|---|---|---:|---|---|
| demo01 | demo01@example.invalid | Demo User 01 | 17 | CREATED | PASS |
| demo02 | demo02@example.invalid | Demo User 02 | 18 | CREATED | PASS |
| demo03 | demo03@example.invalid | Demo User 03 | 19 | CREATED | PASS |
| demo04 | demo04@example.invalid | Demo User 04 | 20 | CREATED | PASS |
| demo05 | demo05@example.invalid | Demo User 05 | 21 | CREATED | PASS |
| demo06 | demo06@example.invalid | Demo User 06 | 22 | CREATED | PASS |
| demo07 | demo07@example.invalid | Demo User 07 | 23 | CREATED | PASS |
| demo08 | demo08@example.invalid | Demo User 08 | 24 | CREATED | PASS |
| demo09 | demo09@example.invalid | Demo User 09 | 25 | CREATED | PASS |
| demo10 | demo10@example.invalid | Demo User 10 | 26 | CREATED | PASS |

## Môi trường đã xác minh

- Backend http://127.0.0.1:18080/health: service UP, database UP.
- Tiến trình java nghe 18080 có Established TCP connections tới 127.0.0.1:55484. PostgreSQL QA thấy JDBC clients trong android_chat_qa; container android-chat-qa-postgres bind 127.0.0.1:55484→5432, persistent volume android_chat_qa_pgdata.
- Các profile API vừa đăng ký/login đối chiếu đúng user ID/username/email/display name trong chính DB android_chat_qa. Evidence: preflight-network.json, verification.json.
- Không chạy migration, không sửa production source, không truy cập ghi/restart/delete container, volume hoặc DB nhóm. Không sửa Git history.

## Credentials

File riêng: `C:\Users\huy\AppData\Local\AndroidChatQA\manual-demo-accounts\credentials.json`.

Mỗi tài khoản có mật khẩu ngẫu nhiên riêng 24 ký tự; không in trong report/log, không đặt trong source/repo. Directory ACL bỏ inheritance và chỉ cho current Windows user HUYPC\huy FullControl; file kế thừa duy nhất rule đó. File có username/email/displayName/password/userId/creationStatus/loginVerification/verifiedAt; không lưu access/refresh tokens.

Mở riêng bằng PowerShell:

```powershell
notepad.exe 'C:\Users\huy\AppData\Local\AndroidChatQA\manual-demo-accounts\credentials.json'
```

Không copy file này vào docs/Git, không đính kèm chat, không chụp hoặc quay màn hình đang hiển thị mật khẩu. Không chạy lệnh in credentials trong một transcript/log dùng làm evidence.

## Trạng thái ban đầu

Không tạo friend request/friend/block/conversation/group/message/media/call. Các tài khoản mới có list conversation rỗng. Phone NULL, verified_at NULL, discoverable false, user ACTIVE. Tất cả session sinh ra bởi đăng ký và login verification đã logout; active verification sessions còn 0.

Dữ liệu QA cũ từ các Phase trước được giữ nguyên, không phải dữ liệu tạo sẵn cho demo users. Bảng related QA có tổng before/after bằng nhau; xem verification. Không xóa data cũ.

Không login từng account trên A71 theo yêu cầu. Ở lần kiểm cuối, A71 không được ADB nhận diện; cần cắm/authorize lại USB và khôi phục reverse trước khi dùng URL loopback trên điện thoại. Điều này không thay đổi kết quả login API 10/10.

PC peer chỉ được chuẩn bị, syntax/help được kiểm; không chạy interactive hoặc gửi tin/tạo quan hệ trong Phase 9A. Xem PC_PEER_SETUP_GUIDE.md.

AI disclosure: Codex hỗ trợ script tạo/verify dữ liệu QA, PC client và bộ hướng dẫn; không có production source changes. Không chạy full Gradle regression vì không sửa production code; xác minh bằng Auth/DB thật và kiểm script liên quan.
