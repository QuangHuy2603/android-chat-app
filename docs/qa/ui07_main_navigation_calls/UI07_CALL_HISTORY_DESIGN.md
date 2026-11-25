# UI-07 — Call History UI

Gần đây / Recents; chips Tất cả / Gọi nhỡ; một ô Tìm kiếm cuộc gọi. Search lọc displayName/username trong các pages lịch sử được Backend trả cho chính chủ; supporting text nói rõ chỉ tìm trong lịch sử đã tải. Nút Tải thêm vẫn có để người dùng tải tiếp. Query/filter/items thuộc session VM, giữ khi chuyển tab hoặc đi details. Làm mới tải lại trang đầu một cách chủ động, không tự xóa dữ liệu mỗi lần chuyển tab.

Rows: avatar hiện có, tên tối đa2 dòng ellipsis, voice/video/group từ record, direction/state, timestamp cập nhật có nhãn rõ ràng và nút thông tin48dp với accessibility label gồm tên. Màu từ MaterialTheme; MISSED nếu domain tương lai cung cấp mới dùng error color, không suy từ duration=0. Không QR/iOS5tabs/dialpad/SIM call log/favorites/voicemail.

Details tải lại bằng authenticated endpoint theo callId, không tin object được truyền từ list. Avatar/tên/username hợp lệ, media/mode/direction/state/update time; không phone/participant list. Loading/error/retry và Back về Calls. Dữ liệu cũ bị xóa trước detail mới, lookup bị từ chối không giữ record trước đó.

Existing domain chưa có MISSED. Filter vẫn có nhưng trả danh sách rỗng và giải thích chưa ghi nhận riêng missed; không gọi DECLINED/ENDED/RINGING là missed. Chưa có started_at/accepted_at/ended_at hoặc reliable duration: UI nói không có dữ liệu đáng tin cậy, không lấy updated_at trừ một timestamp khác để đo thời lượng.

List LazyColumn + nested insets consume/imePadding, không hardcode screen height. Font1.0/1.3 và Light/Dark dùng synthetic render suite; kết quả device ghi riêng trong regression report. Hệ thống màu/typography và theme preference không thay.
