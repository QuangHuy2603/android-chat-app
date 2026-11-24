# UI-05 — Giới hạn và manual tiếp theo

Không mở rộng Backend/API hoặc database cho hai thay đổi UI này. Không có chức năng mới ngoài icon password và authenticated header.

- Profile save → header được kiểm với production AuthViewModel và controlled repository trên A71; chưa gửi PATCH đổi tên tài khoản demo/cá nhân thật. Chủ máy có thể tự đổi display name hợp lệ rồi quay Chat để kiểm thực tế theo dữ liệu mình chọn.
- Late profile response có unit guard tests; không cưỡng bức packet delay thật trên A71. Account-switch demo01/demo02/demo01 là live, không dùng fake state để thay thế.
- TalkBack spoken output chưa chạy vì không bật audio/accessibility setting; labels/click semantics/48dp đã kiểm. VI/EN được kiểm cho icon; không nghiệm thu toàn bộ app với mọi ngôn ngữ/font/device.
- Tên dài thử tại font1.3 trong giới hạn validation 80 ký tự; không đổi validation để chiều fixture.
- LIGHT/DARK render và LIGHT/DARK/SYSTEM App Root regression; không đổi Samsung system theme. Không kiểm mọi transition OEM hay mọi IME tổ hợp.
- Full manual QA ba máy vẫn do chủ dự án thực hiện. Không chạy media picker/DEV-03, mic/camera/audio/call hoặc tự sửa quan hệ/tin nhắn.
- Lint warnings/hints còn tồn tại được ghi đúng counts trong regression report, không suppress. Không tự cấp điểm rubric hoặc kết luận cả project đủ nộp từ UI-05.

Manual gợi ý: nhập/sửa cursor và bấm mắt ở Login/Register; login demo01 rồi demo02 xem header; tự đổi tên trong Profile và quay về Chat; kiểm cùng thao tác ở Light/Dark, đảm bảo Bottom Navigation vẫn Đoạn chat. Không cần clear data/uninstall/cài lại account.
