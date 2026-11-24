# Phase 9B — Demo password change

Ngày 16/11/2026 (Asia/Saigon). **PASS: 10 tài khoản đổi mật khẩu; 10/10 login mới PASS; 10/10 mật khẩu cũ bị từ chối.** Chuỗi chính xác đã được người dùng xác nhận riêng trước khi thực hiện; không ghi plaintext trong tài liệu này.

| Username | QA ID | New password login | Old password login |
|---|---:|---|---|
| demo01 | 17 | PASS (200) | REJECTED (401) |
| demo02 | 18 | PASS (200) | REJECTED (401) |
| demo03 | 19 | PASS (200) | REJECTED (401) |
| demo04 | 20 | PASS (200) | REJECTED (401) |
| demo05 | 21 | PASS (200) | REJECTED (401) |
| demo06 | 22 | PASS (200) | REJECTED (401) |
| demo07 | 23 | PASS (200) | REJECTED (401) |
| demo08 | 24 | PASS (200) | REJECTED (401) |
| demo09 | 25 | PASS (200) | REJECTED (401) |
| demo10 | 26 | PASS (200) | REJECTED (401) |

## Cơ chế và phạm vi

Đã kiểm source Backend: chưa có endpoint/service đổi/reset password chính thức. AuthValidation yêu cầu 10–72 UTF-8 bytes; chuỗi đã xác nhận đủ 10 bytes, không cần nới policy. Backend register dùng org.mindrot.jbcrypt.BCrypt.hashpw/gensalt, cost 12; login dùng BCrypt.checkpw.

Công cụ QA riêng `QaDemoPasswordReset.java` chạy trực tiếp với chính jbcrypt-0.4.jar và PostgreSQL JDBC từ distribution Backend, không được thêm vào production application. Chỉ nhận password qua stdin; không có target DB/user tùy ý. JDBC URL cố định `jdbc:postgresql://127.0.0.1:55484/android_chat_qa`. Kiểm current_database, khóa FOR UPDATE, đối chiếu đầy đủ ID17–26/username/email/ACTIVE rồi UPDATE duy nhất password_hash. Transaction toàn bộ mười user, rollback nếu lỗi. Không sửa updated_at/profile hoặc bất kỳ field khác; salt riêng cho từng user. DB xác nhận 10 hash khác nhau, định dạng/cost BCrypt12; không có plaintext trong DB.

`change_demo_passwords.py` kiểm credentials cũ bằng Auth API trước reset; lưu recovery journal trong cùng directory ACL ngoài repo, thực hiện reset, verify login mới + /users/me + ID/username/displayName, logout từng session verify, thử password cũ và nhận 401. Sau thành công cập nhật credentials atomically rồi xóa riêng recovery journal của lượt này. Không ghi token vào file/report. Không blind retry/reset nếu có journal hoặc identity mismatch.

## Bảo toàn dữ liệu

Fingerprint (row count + digest nội dung canonical) của **mọi bảng public trừ sessions**, với users loại riêng password_hash, khớp trước và sau. Gồm users/profile, conversations/members, friend_requests/relationships, user_blocks, messages/receipts/reactions/hidden/pins, media_objects, call_sessions và device_push_tokens. Evidence password-change-verification.json chứa fingerprints không có password/hash/token thô.

Sessions là ngoại lệ cần thiết của login thật: các phiên mới được tạo để xác minh và đã logout. Không revoke/reset các session có từ trước. Không gửi tin, tạo quan hệ, nhóm hoặc media. Không thao tác DB/container/volume PostgreSQL nhóm; không đổi Git history/app data/A71/system settings.

## Credentials và trạng thái hiện tại

`C:\Users\huy\AppData\Local\AndroidChatQA\manual-demo-accounts\credentials.json` đã cập nhật đủ 10 tài khoản. Directory/file ACL chỉ Windows user hiện tại; không copy vào repository.

```powershell
notepad.exe 'C:\Users\huy\AppData\Local\AndroidChatQA\manual-demo-accounts\credentials.json'
```

Theo yêu cầu Phase 9B, các demo users hiện dùng cùng mật khẩu do chính chủ chọn; ghi chú mật khẩu ngẫu nhiên riêng ở Phase 9A là lịch sử, không phải trạng thái hiện tại. Dùng email ở form login Android. PC peer đọc file mới nên không cần sửa plaintext trong script. Không thay chính sách mật khẩu production.

Health sau reset: Backend UP/Database UP. Không có lỗi trong lượt thực hiện. Không chạy lại full Gradle tests vì không đổi production source; công cụ Java đã compile/run thật, kiểm Authentication/PG thật và Python syntax. Source tool không chứa mật khẩu cụ thể. AI/Codex hỗ trợ công cụ QA và báo cáo; không thay production Backend/Android.
