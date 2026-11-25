# Security integration — PASS trong phạm vi đã chạy

Ngày 16/11/2026. QA: `android-chat-qa-postgres`, DB `android_chat_qa`, volume `android_chat_qa_pgdata`, `127.0.0.1:55484`. Ktor QA cổng 18080, JDBC `jdbc:postgresql://127.0.0.1:55484/android_chat_qa`. Không dùng repository in-memory cho lượt live này. Password đọc từ local temp ACL current-user-only; không ghi giá trị vào repo/log/report. Container/volume nhóm không bị thay đổi.

Bằng chứng: `live-results.json`, `persistence-results.json`, script `live_qa.py`.

- PASS: missing/invalid token 401; outsider group 403/404 theo expected; outsider media 404.
- PASS: A block B, B không tạo direct/forward/gửi WS được; không bypass server-side authorization. Group unaffected; unblock cho gửi direct.
- PASS: phone unverified/hidden lookup 404; verified phải opt-in; public lookup không chứa normalizedPhone.
- PASS: refresh rotation, refresh cũ bị 401; logout revoke; REST access và refresh sau logout bị 401.
- PASS: frame payload 300000 bytes khiến socket bị đóng; server health/database UP sau đó.

Expected/Actual status của từng request đã lưu, không ghi JWT/OTP/password. Không thực hiện stress test; không thao tác DB nhóm. OTP provider vẫn dev/test-only và rate limit in-process; production SMS/distributed throttling chưa có. Case reverse-direction block, OTP expiration/rate limits và socket còn mở sau logout chưa có lượt live mới riêng; fixture/unit evidence không được coi là PostgreSQL verification cho các case đó.
