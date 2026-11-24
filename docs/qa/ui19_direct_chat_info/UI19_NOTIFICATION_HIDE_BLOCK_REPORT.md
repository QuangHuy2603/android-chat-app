# UI19 — Thông báo, ẩn, chặn

## Cài đặt local thật

Namespace owner ID + conversation ID, chỉ trên thiết bị. Alias không đổi peer displayName. Mute lưu epoch deadline: 1h, 4h, 8h kế tiếp theo múi giờ thiết bị (nếu hiện tại >=8h thì ngày sau), hoặc Long.MAX_VALUE. Bật lại xóa deadline. Call alerts lưu riêng; không mở mute sheet.

ChatNotificationManager kiểm tra mute/hidden trước notify; cả listener WS và FCM đi qua manager. Incoming call listener vẫn giữ signaling/lifecycle nhưng không tự điều hướng báo gọi khi off/hidden. Không đánh đồng notification mute với backend typed block. Không phát âm thanh/gọi thật khi test.

## Ẩn

ON yêu cầu password hiện tại qua authenticated endpoint, owner từ JWT, dùng đúng BCrypt hash Backend. Sai trả false, không ghi hidden. Rate limit 5 attempts/5 phút, no-store, không tạo phiên. Password chỉ ở RAM của form/request, không rememberSaveable, DB/prefs/log/report. OFF không password.

Ẩn lọc Chat List/message search và chặn notification nội dung; lịch sử server giữ nguyên. Khôi phục bằng Unified Search (query >=2 ký tự khớp tên gốc/alias) → mở direct chat → Thông tin → tắt Ẩn. Đây là ẩn danh sách cục bộ, không phải mã hóa hay khóa kho dữ liệu. Không đồng bộ sang điện thoại khác.

## Chặn

Sheet chỉ message/call, chỉ Apply mới gửi POST/DELETE typed block có JWT. Kênh không đổi không bị gửi lại. Sau phần request thành công, UI lưu trạng thái đã xác nhận; phần lỗi không giả thành công. Backend tiếp tục kiểm quyền/privacy theo UI17. Không có lựa chọn nhật ký.

## Xóa

Xác nhận nêu rõ xóa khỏi danh sách trên thiết bị; Cancel không ghi. Confirm set local deleted và về Chat List. Không xóa tin nhắn, member hoặc nội dung người nhận. Mở lại từ Danh bạ hoặc kết quả tìm theo tên/alias sẽ bỏ local deleted.

A71 suite cuối 10/10 PASS. UI19 đã qua wrong/correct password, lọc chat ẩn khỏi danh sách, tìm lại và hide off không password, mute, call notification suppression, typed-call block/apply/revert, không duplicate nhóm, Delete Cancel/Confirm và tìm lại lịch sử. Unit/API evidence trong báo cáo regression. FCM delivery qua hạ tầng thật và calls hai máy: NOT RUN, không giả nhận đã kiểm chứng.

Ảnh: `mute_sheet.png`, `notifications.png`, `block_sheet.png`, `delete_confirmation.png`. Thao tác trên QA users 138/139, nhóm QA 188; fixture peer được remove lại sau test, không sửa quan hệ bạn bè demo.
