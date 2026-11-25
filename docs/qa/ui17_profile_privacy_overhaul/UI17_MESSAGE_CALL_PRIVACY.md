# UI17 — message/call enforcement

Mặc định giữ hành vi cũ: receipts ON; messages/calls EVERYONE. FRIENDS dùng friend_relationships đã accept. CONTACTS gồm bạn bè hoặc người mà chính callee đã chủ động gửi direct message hợp lệ trước đó; không lấy caller spam hoặc đọc danh bạ thiết bị để cấp quyền.

Message checks có ở REST direct creation, WS message.send và REST forward, kể cả direct conversation đã có. History vẫn được phép đọc bởi active member. Group message quyền không thay đổi.

Read nội bộ và unread vẫn cập nhật. Peer READ bị chặn ở WS và deliveryStatus của PostgreSQL history khi reader tắt. Kiểm tra saved.status thay vì chỉ payload.status, vì DELIVERED replay có thể trả READ từ marker đã lưu. Bật lại cho phép công khai READ theo marker hiện có; không xóa lịch sử đọc.

REST invite/accept và WS INVITE/OFFER/ACCEPT/ANSWER/ICE dùng policy hiện tại theo caller→callee đã bind. Shipped WS-first client được hỗ trợ: INVITE hợp lệ tạo durable call, các frame sau phải đúng conversation/participants/role/state; không tin fromUserId client. END/DECLINE vẫn cho đóng session sau khi privacy đổi, không mang SDP tùy ý. Group endpoint từ chối DIRECT conversation. Mesh group contract hiện có giữ nguyên trên GROUP thật.

Bằng chứng: PostgresUi17PrivacyTest; live_api_results.json gồm WS-first protocol/role guard, forged/ended call, privacy đổi giữa invite/answer, call-only block, CONTACTS direction, READ off/on/replay và forward bypass. Không thử mic/WebRTC/audio/video trên A71; tín hiệu và policy PASS không đồng nghĩa media call E2E PASS.

Regression permission/double-call ở Android được giữ trong CallViewModelTest.permissionsRequireAudioAndCameraForVideoAndDuplicateInviteCannotReplaceActiveCall. Đây là pure unit test; không claim đã nhấn Allow/Deny quyền hệ thống hoặc thực hiện hai cuộc gọi vật lý.
