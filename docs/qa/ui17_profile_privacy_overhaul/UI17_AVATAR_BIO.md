# UI17 — Avatar và Bio

Avatar có sheet đúng ba nguồn: Chụp ảnh / Chọn ảnh trên thiết bị / Ảnh đại diện cũ. Settings mở một lượt editor mới; không giữ trạng thái sheet đã đóng từ lượt trước. Pending bytes hoặc URL history chỉ commit sau Lưu; thoát bỏ pending. History thực từ server, có loading/error/retry/empty, chỉ owner chọn được. Profile update và history INSERT cùng một statement PostgreSQL. File mới được dọn khi update thất bại.

Camera chỉ được gọi khi người dùng nhấn nguồn camera: narrow FileProvider cache URI, ClipData và read/write grants cho URI đó; thu hồi grant và dọn file capture khi nhận kết quả. Gallery dùng GetContent image/* và ContentResolver decode/resize hiện có; không quyền toàn bộ bộ nhớ. Agent không mở camera hoặc chọn file cá nhân.

A71: preview/production Save/upload/profile/history và chọn lại ảnh history qua UI đã kiểm chứng. File ảnh upload là fixture bitmap tổng hợp đưa vào phương thức chọn draft của production AuthViewModel. Đây là DEVICE_INTEGRATION_PASS, không phải bằng chứng system picker/camera UI E2E. DEV-03/SAF không được sửa hoặc vượt quyền trong task này.

Avatar security: owner-only history, từ chối URL avatar của peer, file text giả MIME ảnh, >5MB đều PASS qua API QA thật; avatar_security_results.json. Không tuyên bố mọi codec/malformed image variant đã được fuzz test.

Bio là editor riêng: X / Tiểu sử / Lưu, autofocus/keyboard, multiline, counter 0–160. Không email, displayName hay avatar trong form. Bỏ trim ở đường lưu bio để giữ newline; trường rỗng xóa bio sau Save. Đổi displayName vẫn có route riêng trong Settings. A71 đã lưu bio nhiều dòng và đọc lại server đúng nội dung.

A71 final: đã chọn history index1 (URL khác avatar vừa upload); GET profile trước Lưu vẫn giữ avatar hiện tại, sau Lưu trả đúng URL ảnh cũ được chọn. Đây là history UI thật, không chỉ chọn lại current avatar.
