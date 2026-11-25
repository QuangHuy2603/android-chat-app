# UI-14 — Backend / PostgreSQL

Thêm V007__personal_information.sql, không sửa V001–V006. users.personal_information JSONB NOT NULL DEFAULT '{}' với CHECK kiểu object. Dữ liệu và visibility cùng document; UPDATE một statement nên không lưu một phần. users.privacy_settings và dữ liệu avatar/bio/name cũ không bị repurpose.

Đã xác minh container android-chat-qa-postgres bind 127.0.0.1:55484 và current_database()=android_chat_qa. V007 chạy bằng psql --single-transaction -v ON_ERROR_STOP=1 và thành công. Trước/sau migration có 64 users, đủ 10 IDs 17–26; ngay sau migration mọi document mới đều {}. Sau đó chỉ thêm fixture tổng hợp riêng để integration test. Không thao tác container/database nhóm cổng 5432.

Backend/AuthModels cũ không đổi. Bổ sung PersonalInformation.kt, AuthRepository read/write, AuthService validation/filtering, AuthRoutes ba endpoint; docs/api-contract.md nêu hợp đồng. Backend QA đã restart từ distribution mới, vẫn dùng 18080/55484.

Production CHƯA migration/deploy. Kế hoạch: backup và xác nhận DB đích, chạy V007 transactional trước rollout backend, xác minh default/constraint và count, rồi rollout backend; cần phê duyệt riêng. Không chạy lại V007 trên QA đã có cột. Nếu rollback ứng dụng, giữ cột mới để bảo toàn dữ liệu.
