# UI-14 — Editor

Màn hình riêng có đủ livingPlace, hometown, birthDate, relationshipStatus, gender, workplace, occupation. Text tối đa 160 ký tự; tất cả tùy chọn. DatePicker Material 3 giới hạn từ 1900 đến hôm nay, có nút Xóa. Gender/relationship dùng selector không tự gán dữ liệu. Mỗi trường có dropdown audience riêng.

Draft và saved là hai map tách biệt trong ViewModel thuộc SessionViewModels. Nhập/chọn không mutation. Save khóa double submit, chờ API thành công rồi cập nhật saved, báo thành công và về Settings. Thất bại giữ draft. Back bỏ draft qua route setter. Đổi session clear ViewModelStore và hủy coroutine cũ. Rotation giữ ViewModel trong cùng session.

Profile V1 đọc saved map; trường rỗng hiển thị Chưa cập nhật. Enum được dịch VI/EN; ngày được format bằng localized date formatter. Avatar/tên/bio vẫn theo Auth model hiện có. Giá trị được tải lại qua API khi tạo ViewModel/session hoặc mở editor.

Form cuộn dọc và imePadding; màu theo MaterialTheme. A71 đã kiểm nhập text với keyboard, cuộn tới trường cuối, mở/đóng DatePicker, Save/Back và Activity recreation; có ảnh light/dark. Đã bổ sung PASS font 1.3 dark bằng test-local density, chọn/xóa/lưu ngày sinh và cả hai enum trên UI thật; đủ bảy trường khớp PostgreSQL.
