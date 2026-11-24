> Cập nhật Phase 9B: mật khẩu đã đổi theo xác nhận của chính chủ; 10/10 login mới PASS và mật khẩu cũ 401. Phần mô tả mật khẩu Phase 9A bên dưới là lịch sử. Xem DEMO_PASSWORD_CHANGE_REPORT.md và file credentials riêng cho trạng thái hiện tại.

# Phase 9A — Verification

**10 accounts CREATED, 10 AUTH_LOGIN_PASS, 0 conflicts.**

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

Quy trình thực tế từng user:

1. POST /auth/register → 201; Backend BCrypt thật theo chính sách source, không tự dựng hash. Logout session đăng ký.
2. POST /auth/login dùng đúng email/password riêng → 200; ID, username, displayName đúng.
3. GET /users/me → 200; email/profile/ID đúng. GET /conversations → items rỗng.
4. Logout session xác minh → revoked=true. Không persist token trong credentials/report.
5. PostgreSQL readonly kiểm 10 distinct IDs/username/email, profile ACTIVE; bcrypt_hash_present=true (chỉ boolean, không xuất hash); normalized_phone/phone_verified_at NULL, phone_discoverable false.
6. Tổng friend_requests/friend_relationships/user_blocks/conversations/conversation_members/messages/media_objects/call_sessions không đổi trong lượt setup.

## Tổng QA before → after (dữ liệu cũ giữ nguyên)

- friend_requests: 10 → 10
- friend_relationships: 7 → 7
- user_blocks: 0 → 0
- conversations: 11 → 11
- conversation_members: 27 → 27
- messages: 92 → 92
- media_objects: 12 → 12
- call_sessions: 0 → 0

Các tổng trên không phải dữ liệu của demo01–demo10. Active verification sessions của 10 demo users sau logout: **0**. Health sau setup: UP/database UP.

Credentials ACL đã kiểm: owner HUYPC\huy, directory protected, chỉ current user FullControl; file chỉ kế thừa rule đó. Không in nội dung credentials khi kiểm ACL. Evidence allowlist tại verification.json; không có secrets.

## Phân biệt mức bằng chứng

- Auth API login thật + PostgreSQL profile: PASS 10/10.
- A71 login thủ công từng tài khoản: NOT RUN theo yêu cầu; do chính chủ thực hiện.
- PC interactive bidirectional chat với demo02/demo03: PREPARED, NOT RUN; không tạo message/relationship.
- Script Python syntax và pc_peer --help: PASS, không gọi network cho kiểm help.
- Android/Backend full build regression: NOT RERUN; không sửa production source.
- Không có thao tác write/migration/restart/delete trên PostgreSQL nhóm. Không thể suy ra trạng thái hệ thống bên ngoài không có người khác thay đổi; khẳng định ở đây là phạm vi thao tác của Agent.
