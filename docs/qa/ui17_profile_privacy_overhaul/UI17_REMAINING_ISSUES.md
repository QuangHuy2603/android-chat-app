# UI17 — giới hạn và bước manual còn lại

1. Camera source: code đã có, agent không bật camera theo giới hạn. Chính chủ cần chụp ảnh QA → preview → Hủy/Lưu và xoay màn hình để kiểm URI/capture lifecycle thực tế.
2. Device gallery/SAF: DEV-03 là blocker hệ thống từ phase trước. Không tự grant/revoke/rollback/reboot trong UI17; cần chính chủ xử lý/phê duyệt phương án hệ thống riêng. Avatar Save/history/device integration PASS không được gọi là picker E2E PASS.
3. QR receiver hiện là dán link và auth resolver; camera/image scanner và OS deep-link dispatch không được báo hoàn tất. Đây là receiver tối thiểu, không tự thêm bạn hoặc quyền private.
4. Voice/video/mesh group media trên ba máy thật, chất lượng âm thanh/video và ảnh hưởng privacy giữa hai phiên cần người dùng tự test. Agent chỉ xác minh policy, state và signaling bằng client tổng hợp, không tự động gọi.
5. Phone OTP hiện dùng provider dev khi môi trường QA cấu hình; không claim SMS production delivery. Không đọc/sync contacts cá nhân trong QA; consent Cancel được kiểm, data flow cũ được dùng chung.
6. Không fuzz toàn bộ image codecs/file variants, không kiểm mọi model Android/font scale và không claim khớp pixel với ảnh tham khảo chưa truy cập được.

Các phần không chạy này cần manual evidence trước khi tuyên bố toàn bộ ứng dụng production-ready/rubric 60/60. Không có cơ sở chấm 60/60 từ riêng UI17. Phần đã PASS được ghi riêng trong từng báo cáo và machine evidence.
