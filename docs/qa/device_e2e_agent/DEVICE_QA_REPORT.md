> Cập nhật Phase6B: 39 scenario bổ sung,32 PASS/1 FAIL UX/3 PARTIAL/3 BLOCKED;2 checks chỉ API. Các gap tương ứng trong nội dung Phase6 cũ bên dưới được thay thế bởi PHASE6B_TEST_REPORT.md và PHASE6B_REMAINING_GAPS.md.

# Báo cáo Device UI/E2E — PARTIAL

Ngày 16/11/2026. Thiết bị thật Samsung SM-A715F, Android11/API30. ADB reverse18080. Backend Ktor QA18080/PostgreSQL QA55484. Không sửa production code hoặc Git; không dùng emulator; không mic/camera/audio/call. Không thay DB/container nhóm. Tài khoản do Agent tạo là dữ liệu giả trong android_chat_qa.

34 scenario được thực hiện/đánh giá; counts: {'DEVICE_BACKEND_E2E_PASS': 12, 'DEVICE_UI_VERIFIED_PASS': 13, 'PARTIAL': 6, 'BLOCKED': 2, 'USER_MANUAL_REQUIRED': 1}. Hai scenario voice/WebRTC được gate trước execution, không tính là test audio/media thực chạy. Bảng DEVICE_TEST_MATRIX.md là nguồn số liệu.

Đã xác minh UI→backend→QA DB: đăng ký,profile bio,phone verify,friend accept,direct gửi/nhận với PC WebSocket,group create,logout revoke. Session restore,account isolation,edit/reaction,rotation draft và English có observation trên máy. Còn nhiều case chưa thực thi; báo cáo này không khẳng định full Phase6 hoàn tất.

APK update signer khớp SHA256 4b2c77d825b75071b280d6d3256f90f9e0a8e752267de16cb1ae79573cd4e2fe; version1/1.0. install-r success, không uninstall/clear. AUTH thật đi QA18080 vì registration tạo user id8 trong DB QA và peer real-time nhận event.

Initial registration connection disconnected rồi cold start connected; root cause chưa chứng minh. ADB/IME nhập ban đầu bị mất ký tự trong email/password; PC login bằng chuỗi dự kiến401 nên không coi đó là app-auth bug. Sau khi chuyển tài khoản QA khác với waits input đúng,wrong/correct login đều qua UI đúng. Không đụng session cá nhân.

SAF mở nhưng chỉ nguồn Recent không tìm thấy fixture mới; đã dừng trước file cá nhân. Media end-to-end trên A71 chưa chứng minh. Reverse-remove không cắt WS đang mở; không coi đó là offline test pass.

Rotation được người dùng cho phép riêng; original auto=0,user_rotation=0,đã restore0/0. Reverse mapping đã khôi phục18080. Không thay âm lượng. Không chạy lại205 tests vì không sửa source.
