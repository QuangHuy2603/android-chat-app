# UI17 — Privacy UI

Ba section trực tiếp: Tin nhắn và cuộc gọi; Chặn trò chuyện; Nguồn tìm kiếm và kết bạn. Read receipts có sheet Bật/Tắt; message sheet Bạn bè/Mọi người; call sheet Bạn bè/Bạn bè và người lạ từng liên hệ/Mọi người. Phone discoverability switch dùng trạng thái verified từ server và giữ OTP flow inline. QR/common group/contact card là ba switch server-persisted. Không journals/access status/acquaintance suggestions/Zalo/QR trang trí.

Hai block-list route nội bộ độc lập, avatar/tên/nút Bỏ chặn thật. Unblock chỉ xóa flag của kênh được chọn, refresh Contacts sau success. Không xóa quan hệ bạn bè. ProfileToolsViewModel khóa mutation đồng bộ, gửi đúng field, giữ state được server ACK khi failure, có retry; được SessionViewModels clear theo session.

Giữ đường đồng bộ danh bạ có consent bằng PhoneContactsSyncSection dùng chung với legacy Contacts section, không tạo flow đọc contacts khác. Không request READ_CONTACTS hoặc đọc danh bạ khi chỉ mở trang; test chỉ mở/Hủy consent. Phần đọc danh bạ thật không được agent chạy vì tránh dữ liệu cá nhân.

Light/Dark/System dùng theme hiện hành; các topbar mới dùng chung blue/foreground palette của Settings. A71 đã thu privacy_main, các sheets, hai block lists, discovery_sources và privacy_dark. Kết quả cuối theo device_test.log/device_results.json; screenshot được thu từ máy thật, không mock.
