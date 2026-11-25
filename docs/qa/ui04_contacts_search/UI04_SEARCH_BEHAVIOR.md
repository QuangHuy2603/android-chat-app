# UI-04 — Tìm kiếm

Ô Chat có placeholder Tìm kiếm / Search. Query rỗng trả danh sách Chat bình thường; query khác rỗng lọc existing conversation titles và hiển thị nhóm Cuộc trò chuyện / Người dùng. Người dùng được tìm qua API, không tải toàn bộ users về máy.

- Tên/username: GET /users/search?q=... (2–80 ký tự), cursor pagination hiện hữu, active/self/block filters và public DTO được giữ. Backend escape literal underscore, percent và backslash thay cho việc xóa ký tự khỏi query.
- Số hợp lệ: PhoneNumberNormalizer chuẩn hóa số VN/E.164 rồi GET /users/by-phone. Không fallback qua dữ liệu private nếu 404. Server kiểm verified + discoverable + block hai chiều; Android không tự quyết định quyền. Public row chỉ có tên/username/avatar; email/normalizedPhone không hiển thị.
- Debounce 350 ms, cancel job khi query đổi; revision + ensureActive ngăn response cũ ghi đè. Kết quả distinct theo ID; có loading/error/retry/empty. Message search cũ vẫn tồn tại qua control text, stale results cũng bị cancel khi query thay.
- Chọn conversation mở room cũ. Chọn friend dùng create-or-get direct hiện hữu, không gửi message. Chọn non-friend vào Contacts → Tìm bạn với public result và action lời mời hiện có, không tự tạo friendship/direct.
- Logout/new session dựng state search mới cho cả Chat và Contacts. Trong cùng session, query người dùng có thể được chia sẻ giữa hai màn tìm kiếm; đây không phải account leak.

Phone lookup rate limit Backend hiện hữu được giữ. Nếu backend trả rate limit/error, UI hiển thị lỗi và cho thử lại; không bypass bằng lọc client. Các kết quả thực tế và phần chưa kiểm được ghi trong regression/remaining reports.
