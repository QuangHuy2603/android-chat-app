# UI-06 — Giới hạn và bàn giao

Không còn blocker UI06 được xác nhận sau regression. Hai entry dùng một production screen; không thay Backend/schema, media/voice/WebRTC hoặc DocumentsUI DEV-03.

- Hidden/unverified/blocked phone lookup có coverage Backend unit và existing search logic; chưa chạy một ca hidden-phone mới trên A71 vì không có fixture synthetic hiện hành phù hợp và không thay relationships/privacy để tạo ca mới. Live verified/discoverable phone đã PASS.
- Friend request/accept/reject/block/unfriend không thao tác live trong UI06. Existing automated coverage PASS; cần chủ thiết bị kiểm thủ công các thao tác này với QA accounts khi được phép thay dữ liệu.
- Recent resolve qua existing public username search tối đa100 results rồi exact ID match. Username đổi hoặc user không có trong page có thể bị bỏ khỏi Recent; không mở nhầm người cùng prefix. Network error hiển thị retry, không hiển thị profile snapshot cũ. Metadata được revalidate entry/clear/resume và định kỳ120s khi Recent đang hiện; đây không phải subscription realtime profile.
- Light/Dark có ảnh thật; root System preference test PASS và khôi phục exact preference ban đầu. Không chuyển theme hệ điều hành. Font1.3 là render override trên A71; chưa phải matrix font/kích thước màn hình/rotation/3 máy thật.
- Chưa chạy TalkBack/screen reader, offline dài hạn, IME khác hoặc full system manual QA ba máy. Không kích hoạt audio/microphone/camera/calls.
- Lint 0 errors, còn60 warnings/2 hints (59 warnings trước UI06; thêm UseKtx advisory cho preferences commit có kiểm tra kết quả). Không suppress.
- DEV-03/system picker và các gap Phase8 không thuộc UI06, không được tuyên bố đã sửa.

Máy đã được trả session/settings/history ban đầu; ảnh Recent populated thể hiện tình huống kiểm thử, không seed lịch sử cho lần dùng sau. Người dùng có thể mở Chat → Tìm kiếm hoặc Danh bạ → Tìm bạn, chọn QA user để tạo Recent của mình. Chỉ chọn user đã là bạn nếu muốn mở chat; user chưa là bạn mở sheet và không tự gửi lời mời.

Sẵn sàng cho manual review UI06 trên A71 và vòng kiểm hệ thống thật với ba thiết bị của người dùng. Không suy rộng thành toàn dự án đạt tuyệt đối rubric hoặc full media E2E PASS.
