# Phase 7 — Remaining gaps

1. DocumentsUI factory đã được người dùng duyệt và khôi phục thành công,nhưng grant MANAGE_DOCUMENTS vẫn thiếu và bản factory crash ở provider. Reboot đã được người dùng phê duyệt và thực hiện;người dùng tự mở khóa. Sau reboot picker vẫn crash cùng SecurityException. Cần xử lý quyền/cấu hình hệ thống riêng;không tự cấp quyền signature|documenter,root,role hoặc reset.
2. Sau khi chọn được file,phải chạy Android UI→upload→PostgreSQL/storage→message→PC recipient,download/hash vànegative ACL. JPEG/PNG/PDF/TXT/video,invalid/oversized,cancel/retry,batch đều chưa được gán PASS.
3. Layout mới kiểm direct room font1.0/1.3,không đại diện mọi màn/font/keyboard. Không bật TalkBack vì có thể phát tiếng.
4. DEV01 giữ monitoring;không sửa source khi chưa tái hiện.
5. Voice:USER MANUAL AUDIO TEST REQUIRED. WebRTC:BLOCKED — SECOND WEBRTC PEER REQUIRED;mic/camera/call cần xác nhận riêng. PC WebSocket không phải media peer.
6. Bài nộp:canonical Git history,DOCX tổng,ZIP metadata/screenshots/APK vẫn cần nhóm hoàn thiện. Không tạo lịch sử hoặc attribution giả.

Môi trường QA vẫn giữ18080/55484 vàreverse18080. Original font0.8 được khôi phục;rotation không đổi trong Phase7. Không thay container/volume/database nhóm.
