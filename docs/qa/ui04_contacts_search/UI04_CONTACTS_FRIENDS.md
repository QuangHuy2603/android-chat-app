# UI-04 — Danh bạ và bạn bè

Mở Danh bạ mặc định ở Bạn bè, không phải form search. Các phần phụ Lời mời, Tìm bạn, Riêng tư nằm trong một hàng section có thể cuộn ngang khi font lớn. Giữ các chức năng incoming/outgoing requests, tìm tên/phone, phone verification/discoverability, sync danh bạ có consent/permission và blocked users. Không tự truy cập danh bạ điện thoại.

Friends sort bằng Collator vi PRIMARY: không phân biệt case, hỗ trợ tên tiếng Việt; trùng tên dùng username lowercase, rồi ID. displayName rỗng fallback username. Danh sách render từ state hiện hành, load khi vào/resume, cập nhật sau accept/block/unblock/unfriend. Empty: Bạn chưa có bạn bè và nút Tìm bạn.

Toàn row mở direct bằng API create-or-get hiện hữu; không gửi message. Direct title/peer lấy từ API, không dùng user của session trước. Backend direct_pair_key unique và get-or-create được giữ. Back trả Contacts nếu mở từ friend list, trả Chat nếu mở từ Chat. Opening có progress/disable double-tap; lỗi hiển thị semantic error, tap lại để retry. Callback cũ không tự chuyển màn sau khi đã rời origin route/session.

Menu chữ Quản lý có Hủy kết bạn và Chặn riêng. Menu không trigger row click. Unfriend cần dialog confirm; Hủy không gọi API. Loading/error/retry không xóa friend trước thành công. Backend DELETE /friends/{targetUserId} dùng actor từ JWT, xóa một canonical relation, không block, không xóa conversation/messages/media hay schema. Bên còn lại đồng bộ ở GET /friends tiếp theo (Android entry/resume), không tuyên bố realtime friendship push.

## Bằng chứng

- A71 fixture UI: A–Z, row/menu separation, cancel/confirm, Light/Dark ở font 1.3, sections vẫn truy cập được. Screenshots tám file theo yêu cầu có trong screenshots/.
- A71 MainActivity → HTTP → PostgreSQL QA: fixture friend mở đúng peer/title, repeat giữ direct ID, Back về Contacts; cancel giữ friend; confirm bỏ friend.
- PC/API cùng fixture: cả hai lists không còn friendship; block lists rỗng; direct conversation giữ cho cả hai; outsider 404. Live API results và device results tách riêng.
- PostgreSQL repository regression: canonical deletion hai phía, outsider không thay cặp khác, direct idempotence, message history còn nguyên sau unfriend. Không dùng In-Memory thay kết quả này. Backend HTTP unit tests vẫn có fixtures riêng để kiểm auth/validation/re-request.

Mọi relationship mutation của lượt này dùng tài khoản UI04 fixture riêng ngoài 17–26; demo01–demo10 chỉ login/search/logout. Digest trước/sau trong evidence xác minh các relations demo được giữ. Không tự hủy quan hệ mà chủ máy đang dùng.
