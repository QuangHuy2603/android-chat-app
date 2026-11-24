# UI17 — thông tin cá nhân và Field Editor

Danh sách bảy trường hiển thị icon có nghĩa, nhãn/giá trị và bút sửa; cả hàng nhấn được. Overview không còn TextField, dropdown, audience selector hay nút Lưu tổng. Có nhóm Công việc cho workplace/occupation.

Một editor được dùng lại theo field key: X, tiêu đề giữa, control đúng loại, Xóa bản nháp, audience row → sheet đúng ba lựa chọn, Lưu chỉ khi dirty/valid. Nút Lưu nằm trên IME. Đóng editor/Hủy không ghi API. Date lưu ISO local date và format theo locale; không biến ngày sinh thành timestamp. Server từ chối ngày tương lai và giá trị enum sai.

Android gửi PATCH riêng field; PostgreSQL dùng jsonb_set trên đúng key. Không gửi lại sáu trường khác. Lock loading ngay khi Save để chặn double tap, giữ draft khi API lỗi; session-scoped VM được hủy khi đổi tài khoản. Sau Save quay lại overview và dùng response server.

Bằng chứng: unit tests kiểm tra body chỉ có value/visibility, failure/retry/double tap; PG test kiểm tra trường khác và privacy filter; A71 kiểm cả bảy control, Save/Cancel/Xóa và giữ hometown khi lưu workplace. Xem device_test.log và screenshots/personal_*.png, work_field_editor.png. UI reference ảnh gốc/Stitch chưa xác minh; không tuyên bố pixel-perfect.
