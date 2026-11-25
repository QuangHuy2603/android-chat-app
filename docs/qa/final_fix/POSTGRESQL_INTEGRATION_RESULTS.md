# PostgreSQL integration — PASS

Ngày 16/11/2026. QA: `android-chat-qa-postgres`, DB `android_chat_qa`, volume `android_chat_qa_pgdata`, `127.0.0.1:55484`. Ktor QA cổng 18080, JDBC `jdbc:postgresql://127.0.0.1:55484/android_chat_qa`. Không dùng repository in-memory cho lượt live này. Password đọc từ local temp ACL current-user-only; không ghi giá trị vào repo/log/report. Container/volume nhóm không bị thay đổi.

Preflight: `netsh interface ipv4/ipv6 show excludedportrange protocol=tcp` xác nhận 55484 ngoài excluded ranges; `netstat -ano -p tcp` không có listener 55484; exact Docker container/volume filters rỗng. Tạo container bằng postgres:16-alpine, restart=no, persistent volume riêng, password-file read-only mount. Container QA chạy thành công.

Migrations V001→V006 chạy mỗi file bằng `docker exec -i android-chat-qa-postgres psql -U postgres -d android_chat_qa -v ON_ERROR_STOP=1 --single-transaction`. Expected tất cả thành công; Actual tất cả PASS. V003 UPDATE 0 vì DB mới. NOTICE cột storage_key/active_participant_ids đã tồn tại là IF NOT EXISTS hợp lệ.

Catalog actual: **15 bảng, 33 indexes, 15 foreign keys, 15 primary keys, 3 unique constraints, 15 check constraints**. Bằng chứng định nghĩa đầy đủ trong `qa-schema-evidence.txt`, thu bằng pg_tables/pg_indexes/pg_constraint + pg_get_constraintdef. Cross-module user/media IDs trong CHAT/MEDIA chưa có FK đầy đủ như đã nêu ở static review; không tự thêm FK ngoài scope. Không có migration ledger; vẫn cần chiến lược migration production.

Chênh lệch 14/15: DB QA mới với đủ migrations xác nhận 15. Audit lịch sử cũng có 15 tên; Phase 4 ghi 14 không có danh sách nên chưa xác minh được nguyên nhân đếm/schema lịch sử. Không khẳng định thiếu một bảng cụ thể trong DB nhóm. Không query/modify DB nhóm trong lượt này.

Backend restart thành công trên schema hiện có; health database UP. Trước/sau restart QA row counts: users=7, messages=3, media_objects=1, sessions=9. Bao gồm users từ fixture ban đầu bị group validation từ chối; chỉ dữ liệu tổng hợp QA. Không xóa dữ liệu này.

Ktor Windows batch launcher installDist gặp `The input line is too long`; chạy trực tiếp `java -cp build/install/android-chat-backend/lib/* vn.edu.hcmute.androidchat.backend.ApplicationKt` thành công. Đây là hạn chế launcher Windows, không phải API failure; chưa sửa production code.
