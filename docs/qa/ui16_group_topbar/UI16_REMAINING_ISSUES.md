# UI-16 — Remaining issues / limits

Luồng topbar và group navigation đã được triển khai và xác minh trên A71. Không còn blocker của luồng chính. Giữ màn GroupMembers hiện có làm destination thông tin/quản lý nhóm; không tạo một GroupInfo mới hoặc redesign màn đó.

Chưa chạy trong lượt UI16:
- Voice/video/group-call media E2E: cố ý không thực hiện cuộc gọi hoặc bật mic/camera/audio. Chỉ callback isolation với handlers giả trong test render và audit passthrough handler thật trong production. Không tuyên bố gọi nhóm E2E PASS.
- Gửi/nhận tin nhóm qua nhiều thiết bị: không gửi message vào nhóm demo trong lượt chỉ xem này. Composer/message rendering không đổi; unit suite PASS và message/conversation counts không đổi, nhưng không thay thế messaging E2E.
- Scroll retention với lịch sử nhóm dài: nhóm QA được chọn hiện không có tin nhắn. Draft và groupId retention đã PASS; cơ chế SaveableStateProvider/ChatRoomViewModel giữ nguyên.
- Full logout/account-switch/session-expiry trên A71: SessionViewModels và scope giữ nguyên; không bổ sung global state. Không suy rộng thành session E2E PASS.
- Thao tác thêm/xóa thành viên, đổi quyền, rename/leave: không thực hiện, chỉ đọc danh sách/role và kiểm không đổi. Backend/UI permission code giữ nguyên.

System mode được chuyển tạm trong test rồi khôi phục preference gốc. Font1.3 được kiểm bằng test-local density, không đổi settings điện thoại. Không tuyên bố pixel-perfect Stitch hoặc toàn bộ project đủ điều kiện nộp chỉ dựa trên UI16. Lint còn 72 warnings/2 hints ngoài tiêu chí 0 errors.
