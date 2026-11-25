# Vai trò đề xuất cho 10 demo accounts

Đây chỉ là phân vai cho người kiểm, **chưa tạo quan hệ/nhóm/tin/media/block**. Bạn tự tạo từ UI/PC command khi đến case tương ứng.

| Username | QA ID | Vai trò đề xuất |
|---|---:|---|
| demo01 | 17 | Máy A71 chính, rà UI và luồng A→Z |
| demo02 | 18 | PC peer B cho direct, friend request và nhận/gửi |
| demo03 | 19 | PC peer C/outsider, sau đó dùng máy thật thứ ba |
| demo04 | 20 | Lượt reject/cancel friend request riêng |
| demo05 | 21 | Lượt block/unblock riêng |
| demo06 | 22 | Lượt group/member roles sau khi tự tạo nhóm |
| demo07 | 23 | Lượt session/logout/account switch riêng |
| demo08 | 24 | Lượt kiểm empty/new-user riêng |
| demo09 | 25 | Lượt privacy/phone dev sau khi chính chủ yêu cầu |
| demo10 | 26 | Dự phòng cho retest độc lập |

Khởi đầu: A71 demo01, PC demo02; demo03 chỉ dùng khi cần outsider/ba bên. demo03 không tự là thành viên direct demo01↔demo02. Muốn test nhóm phải tự kết bạn và tạo nhóm qua luồng hợp lệ, không seed bằng SQL.

Không coi kết quả A71+PC WebSocket là hai/ba Android UI PASS hoặc WebRTC peer. PC client này chỉ REST/chat WebSocket, không microphone/camera/call/media playback. Khi lên ba máy thật, giữ cùng user roles và APK QA cuối đã kiểm.

Giữ tài khoản dự phòng chưa đụng để kiểm empty state; sau test ghi rõ user nào đã có dữ liệu. Không reset/xóa dữ liệu để làm sạch khi chưa được duyệt.
