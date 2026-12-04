# Ma trận 37 chức năng — stable local QA

Không có mục nào được suy ra là đã PASS thiết bị chỉ vì có source/unit test. Xem READINESS.md để đối chiếu bằng chứng hiện tại.

| # | Owner | Chức năng | Trạng thái / giới hạn |
|---|---|---|---|
| 1 | AUTH | Tìm kiếm người dùng | Có luồng; kiểm thử thiết bị còn chờ |
| 2 | AUTH | Tìm/thêm bằng số điện thoại | Có luồng; số phải được xác minh/discoverable; mã dev không phải SMS thật |
| 3 | AUTH | Tài khoản/hồ sơ | Có luồng; đã tách Retry tải dữ liệu khỏi Save |
| 4 | AUTH | Đa ngôn ngữ | Có VI/EN; đã chuyển chuỗi trong các luồng được sửa; cần kiểm tra trực quan toàn bộ |
| 5 | AUTH | Đăng ký/đăng nhập OTP | CHƯA TRIỂN KHAI provider/luồng đăng nhập OTP thật; ngoài đợt này |
| 6 | AUTH | Email/mật khẩu | Có luồng; đăng ký/đăng nhập thật trên backend QA đã kiểm tra |
| 7 | AUTH | Avatar/tên/bio | Có luồng; cần xác minh UI/hai thiết bị |
| 8 | AUTH | Đồng bộ danh bạ | Đã sửa pacing/429/progress; cần quyền và danh bạ thiết bị |
| 9 | AUTH | Chặn người dùng | Có kiểm quyền backend; regression PostgreSQL đạt |
| 10 | AUTH | E2EE | CHƯA TRIỂN KHAI; ngoài đợt này |
| 11 | AUTH | Nhiều tài khoản lưu đồng thời | CHƯA TRIỂN KHAI; logout/login có isolation |
| 12 | AUTH | Dark Mode | Có luồng; chờ kiểm tra trực quan |
| 13 | CHAT | Chat 1–1 realtime | Đã sửa race/reconnect; unit và giao thức server thật đạt |
| 14 | CHAT | Chat nhóm | Đã sửa phát hiện nhóm mới; ba client giao thức gửi/nhận đạt |
| 15 | CHAT | Rotation | ViewModel/transport giữ cùng phiên; chờ xoay trên thiết bị |
| 16 | CHAT | Quản lý thành viên nhóm | Có luồng kiểm quyền; chưa thêm chuyển OWNER |
| 17 | CHAT | Reply | Đã thêm tải lịch sử để nhảy tới tin cũ |
| 18 | CHAT | Forward | Đã thêm quyền media theo message đích; regression PostgreSQL đạt |
| 19 | CHAT | Sửa/xóa/copy | Có luồng; xóa riêng mình khác thu hồi |
| 20 | CHAT | Online/offline/lần cuối | Có presence; last-seen đã nối top bar |
| 21 | CHAT | Typing | Có debounce/expiry và tên peer |
| 22 | CHAT | Sent/delivered/read | Read chỉ khi foreground/đúng phòng; nhóm vẫn thể hiện có người nhận/đọc |
| 23 | CHAT | Tìm lịch sử | Đã bổ sung phân trang và tải tin đích |
| 24 | CHAT | Ghim tin/cuộc trò chuyện | Có luồng; đã bổ sung điều hướng tin cũ |
| 25 | CHAT | Thu hồi | Có luồng; reconnect dùng lịch sử server làm nguồn chính |
| 26 | CHAT | Reaction | Đã sửa HTTP/WS double toggle bằng kết quả authoritative |
| 27 | MEDIA | Ảnh/video/audio/file | Có luồng; policy hiện có 10 MiB/MIME giữ nguyên; chờ picker/viewer thiết bị |
| 28 | MEDIA | Sáng tạo/gọi điện | Có WebRTC thật; protocol đạt, media thiết bị chưa nghiệm thu |
| 29 | MEDIA | Voice message | Đã sửa pause/resume và download cũ; mic/playback thiết bị còn chờ |
| 30 | MEDIA | Sticker | Catalog emoji Unicode hiện có; không thêm sticker ảnh/động |
| 31 | MEDIA | Vị trí | Vị trí tĩnh, quyền rõ ràng; mẫu được chọn tường minh; chờ GPS thiết bị |
| 32 | MEDIA | FCM tin nhắn | Backend cấu hình và OAuth đạt; nhận push trên Android chưa kiểm chứng |
| 33 | MEDIA | Video 1–1 | REST/SDP/ICE/timeout/foreground service đã triển khai; cần hai máy thật |
| 34 | MEDIA | Thoại 1–1 | Giao thức server thật đạt; âm thanh hai chiều còn chờ |
| 35 | MEDIA | Gọi nhóm/hội nghị video | Đã triển khai phiên UUID/roster/shared capture; BẮT BUỘC >=3 điện thoại thật trước nghiệm thu |
| 36 | MEDIA | Hình nền chat | Preset local theo tài khoản/chat; không đồng bộ đa máy |
| 37 | MEDIA | Nhiều ảnh | Có progress/lỗi/retry; cần thử 3–5 ảnh trên thiết bị |
