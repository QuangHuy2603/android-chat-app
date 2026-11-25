> Cập nhật Phase6B: 39 scenario bổ sung,32 PASS/1 FAIL UX/3 PARTIAL/3 BLOCKED;2 checks chỉ API. Các gap tương ứng trong nội dung Phase6 cũ bên dưới được thay thế bởi PHASE6B_TEST_REPORT.md và PHASE6B_REMAINING_GAPS.md.

# Phần còn lại

Ngày 16/11/2026. Thiết bị thật Samsung SM-A715F, Android11/API30. ADB reverse18080. Backend Ktor QA18080/PostgreSQL QA55484. Không sửa production code hoặc Git; không dùng emulator; không mic/camera/audio/call. Không thay DB/container nhóm. Tài khoản do Agent tạo là dữ liệu giả trong android_chat_qa.

USER MANUAL AUDIO TEST REQUIRED: Chủ máy tự record/cancel/send/play voice với permission rõ ràng,không tự động bật mic/phát.

BLOCKED — SECOND WEBRTC PEER REQUIRED: cần peer WebRTC engine thật và xác nhận riêng trước call/mic/camera;PC WS chỉ messaging/signaling.

Cần tiếp tục Phase6 (chưa PASS): phone wrong OTP/discovery toggle/phone search;friend reject/block/unblock UI;reply/recall/delete/forward/long text/pagination;group add/remove/leave/role;SAF chọn đúng QA folder rồi ảnh/PDF/video/TXT upload/download/cancel/retry/batch;avatar;rotation Contacts/Settings;full error/loading/large font;fresh-socket offline queue/retry/duplicate. Không dùng phase5 API pass cho các dòng này.

Chủ máy có thể cần chọn nguồn Downloads/thư mục AndroidChat_QA_20261116 trong SAF nếu current picker chỉ Recent. Không mở file khác. Case offline cần đóng/mở lại transport khi reverse bị remove rồi restore trong finally;lần remove cũ socket vẫn sống nên inconclusive.
