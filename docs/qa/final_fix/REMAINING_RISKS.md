> **Cập nhật mới nhất 16/11/2026:** Port 55484 đã được duyệt và QA PostgreSQL chạy thành công. Migrations PASS;15 tables,33 indexes,15 FKs. 43 live API/WS checks +11 persistence/oversize checks PASS. READY FOR FULL MANUAL QA; chưa production/submission. Các dòng BLOCKED do Docker/port bên dưới là lịch sử và được thay thế bởi POSTGRESQL_INTEGRATION_RESULTS.md / LIVE_API_TEST_RESULTS.md / FINAL_RUBRIC_GAP_ANALYSIS.md. Không sửa production source trong lượt này.

# Rủi ro và hạng mục còn lại

Trạng thái 16/11/2026. `FIXED` không đồng nghĩa với xác minh production/thiết bị; xem cột bằng chứng và điều kiện đóng.

| ID | Mức | Trạng thái | Rủi ro còn lại | Bằng chứng cần để đóng |
|---|---|---|---|---|
| IND-01 | HIGH | AUTOMATED VERIFIED | Block enforcement được test bằng in-memory/test host; chưa thử repository PostgreSQL/server sống. | Chạy integration tests trên DB test cô lập; thử REST/WS thực tế sau khi user cấp phép. |
| IND-02 | HIGH | PARTIAL | OTP adapter chỉ in-memory; code được trả qua API chỉ ở dev/test. Không có SMS provider production, OTP không sống qua restart/đa instance, rate-limit chỉ theo process/user. | Chọn SMS provider; giao nhận code thật; thêm distributed rate limit/challenge storage/monitoring; pentest enumeration. |
| IND-03 | HIGH | FIXED — PENDING MANUAL QA | Desugaring/lint/test xanh nhưng chưa chạy Android API24/25; thiết bị Galaxy A71 có API khác. | Mở app trên A71/API24/25 phù hợp, kiểm auth/chat/timezone sau cold start. |
| IND-04 | MEDIUM | AUTOMATED VERIFIED | Fake WebSocket transport bao phủ 401/network/retry, chưa xác minh mạng thật, refresh token contention đa request hoặc server timeout. | Tắt/mở mạng, để token hết hạn và kiểm message queue/reconnect trên A71 + backend live. |
| IND-05 | MEDIUM | FIXED — NEEDS LOAD REVIEW | Giới hạn WS 256 KiB đặt ở Ktor; không có oversized frame fuzz/benchmark/production gateway review. | Gửi frame vượt giới hạn trên server test và xác nhận close/khả năng phục hồi. |
| IND-06 | MEDIUM | AUTOMATED VERIFIED | Đã bỏ `runBlocking` trong tokenAccessor; ANR, race refresh và account switch chưa đo trên thiết bị. | Chạy upload/push/session switching trong lúc mạng chậm và đổi tài khoản. |
| IND-08 / BUG-11 | HIGH | BLOCKED — REQUESTED PORT RESERVED | PostgreSQL không có migration ledger được phát hiện; có DDL startup; schema/source drift và restart persistence chưa kiểm. Docker hoạt động; 55432 nằm trong excluded range 55384–55483. | Người dùng chọn/cho phép host port khác; check collision, migrate DB QA, test persistence; quyết định ledger/roll-forward trước deploy. |
| BUG-01 / BUG-10 | HIGH (submission) | SUBMISSION PENDING | `mobile-main` không có `.git`. So sánh refs local chỉ cho path overlap, không xác định đầy đủ tác giả/nội dung changed; refs remote chưa fetch. | Nhóm tích hợp snapshot bằng PR/commit thật trong canonical repo; xác nhận thành viên và đóng góp bằng lịch sử thật. |
| BUG-02 | MEDIUM | PENDING MANUAL | USB reverse/cleartext debug flow chưa được thử; ADB server chưa chạy. | Chủ thiết bị chạy hướng dẫn A71 và xác nhận API URL/debug network. |
| BUG-03 | HIGH | PENDING INTEGRATION | Docker DB sẵn sàng nhưng backend health 8080 không trả lời; AUTH/CHAT/API thật chưa chạy. | Start backend với config an toàn sau DB integration được duyệt; kiểm `/health`, AUTH, CHAT, CONTACTS, MEDIA. |
| BUG-04 | HIGH (submission) | BLOCKED | Chỉ thấy `auth-module-report-d36-d40.docx`, không thấy báo cáo Word tổng hợp nhóm hoặc ZIP cuối. | Nhóm cung cấp metadata nộp bài và tạo DOCX/ZIP chuẩn; xác nhận `.git`, screenshots, APK, AI disclosure, không kèm `build/`/keystore/secrets. |
| PHASE5-PORT | HIGH (integration gate) | BLOCKED | Docker đã hoạt động; port 55432 bị Windows excluded range 55384–55483. Không còn QA container/volume sau rollback failed start. | Người dùng chọn/cho phép port loopback thay thế; preflight lại trước khi create. |
| BUG-07 | LOW | NOT TESTED | Android Studio Preview chưa được mở; nguyên nhân cũ chưa chứng minh. | Kiểm Preview trong Android Studio nếu cần quy trình thiết kế. |
| BUG-08 | LOW–MEDIUM | PARTIAL | Còn 59 lint warnings/2 hints, chủ yếu style/resources/dependency/app-bundle locale. | Triage theo release target; kiểm app-bundle locale và dependency update có test. |
| BUG-09 | MEDIUM | NOT TESTED | Bàn phím Samsung Pass/Laban chưa tái hiện. | Chủ thiết bị nhập/đăng nhập với IME đang dùng, ghi phiên bản và bước tái hiện nếu lỗi. |
| BUG-12 | MEDIUM | IMPLEMENTED — AUTOMATED VERIFIED — PENDING MANUAL QA | Unit test logic navigation không dựng MainActivity/Compose thực; chưa kiểm xoay, draft, account switching trên máy. | Theo kịch bản R12 trong [MANUAL_QA_HANDOFF.md](MANUAL_QA_HANDOFF.md). |
| BUG-13 | HIGH | PARTIAL | REST/session production path fail-closed và test đã chạy, nhưng chưa kết nối DB thật để thử logout/revoke/refresh/WS auth. | PostgreSQL integration test session revoke; thử refresh, logout, socket cũ và login account khác. |
| CALL/CREATIVE | HIGH (rubric) | BLOCKED — SECOND WEBRTC PEER REQUIRED | Signaling/state test không chứng minh media WebRTC hai chiều, TURN/NAT, audio/video. | Cần peer thứ hai chạy WebRTC engine thật, kiểm tra permission/audio/video/NAT do nhóm chủ động. |
| MEDIA | MEDIUM | AUTOMATED ONLY | Chưa upload/download ảnh/video/PDF/tệp/voice trên A71 với backend live; không phát/ghi âm trong lượt này. | User tự chọn tệp và chủ động ghi/phát trong kịch bản thiết bị. |
| SUBMISSION | HIGH | SUBMISSION PENDING | DOCX tổng, ZIP đặt tên theo nhóm, canonical Git provenance chưa có bằng chứng. | Hoàn thiện inventory theo rubric trước khi nộp. |

## Kết luận rủi ro

Automated regression handoff complete, nhưng manual QA gate vẫn đóng theo yêu cầu user. Chưa đủ cơ sở cho `READY FOR SUBMISSION`, `READY FOR PRODUCTION` hoặc tuyên bố 60/60. Blocker lớn nhất là Windows port reservation khiến DB integration/backend live chưa chạy, cùng SMS provider production, repository provenance/hồ sơ nhóm và WebRTC peer thực.
