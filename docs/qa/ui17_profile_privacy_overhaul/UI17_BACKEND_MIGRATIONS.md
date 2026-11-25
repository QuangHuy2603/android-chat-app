# UI17 — V008 trên PostgreSQL QA

Đích đã xác minh: container android-chat-qa-postgres, bind 127.0.0.1:55484, database android_chat_qa, role postgres. Không tác động postgres-android-chat:5432, pgdata_android_chat hay database nhóm.

V001–V007 đã hiện diện bằng schema thực; repo này không có bảng migration history. V008 mới, không sửa các migration cũ. Đã kiểm current_database(), cột V007 và chưa có V008 rồi chạy psql ON_ERROR_STOP=1 --single-transaction. Transaction commit thành công.

Thêm hai block flags, user_avatar_history (PK id; FK users ON DELETE CASCADE; UNIQUE(user_id,avatar_url), created_at). Seed hai avatar URL hiện có vào history; không đổi users. Số bảng public từ 15 lên **16**. Không reset/drop DB, volume hoặc container.

migration_evidence.json chứa hash trước/sau: toàn bộ 99 users và ba cột cũ của 12 blocks khớp. preservation_results.json kiểm tra lại tập dữ liệu trước 10:21 UTC (trước fixture UI17) sau tests; hash vẫn khớp. New integration/live fixtures được tạo thêm bằng prefix UI17; không sửa profiles/friends/privacy demo.

Runtime QA được khởi động với cùng JDBC URL 55484 và port18080; health Backend UP / Database UP. Stop riêng Backend QA trước khi thay distribution để không trộn class/JAR của process đang chạy. Không sử dụng in-memory để chứng minh PostgreSQL.

Kiểm chứng persistence cuối: đăng nhập mới đọc profile, privacy, personal information, avatar history, message blocks, call blocks; restart riêng Backend QA; sáu SHA256 response chuẩn hóa khớp hoàn toàn. persistence_results.json và final_health.json ghi kết quả PASS/UP.

Lưu ý handoff metadata: full fingerprint 99 users khớp tại snapshot sau tests, trước khi mở lại app bằng phiên gốc. Khi mở lại, presence sẵn có cập nhật last_seen_at nên full users hash đổi; không khẳng định byte-identical sau thao tác đó. Không user cũ nào có updated_at thay đổi sau migration; 12 block gốc vẫn khớp hash. Không rollback presence để làm đẹp báo cáo. Chi tiết preservation_results.json.
