# Phase 6B — Remaining gaps

Ngày16/11/2026. Xem ledger cuối trong logs/6b-scenario-ledger.json vàPHASE6B_TEST_REPORT.md.

- BLOCKED:chọn file QA qua DocumentsUI/photo picker;JPEG/PNG/PDF/TXT/video upload/download/integrity/PC recipient,batch,oversize,file-invalid,upload cancel/retry vàavatar. File picker cancel đã chạyPASS. Cần sửa/chọn được nguồn QA trong system picker trước khi xác minh media. Không đổi system provider/permissions để bypass trong task này.
- PARTIAL:long-text integrity1210 ký tự doIME chỉ giữ446;largefont/keyboard mới review một số màn;TalkBack chưa chạy,zero bounds không tự chứng minh accessibility defect.
- DEV-01 không tái hiện ở một fresh registration;giữ rủi ro intermittent,không ghi FIXED.
- DEV-04 confirmed name=null/fallbackChat#id;cần phê duyệt production fix riêng.
- OTP gaps đã đóng: expiry323sec400;five-wrong+original249sec400;fourthrequest429. Success256sec trước đó được giữ là lần chạy chưa đủ tuổi,không tính expiry.
- USER MANUAL AUDIO TEST REQUIRED:chủ máy tự cấp quyền,record,cancel,send,play voice;sau đó kiểm upload/receiver bằng dữ liệuQA.
- BLOCKED — SECOND WEBRTC PEER REQUIRED:cần peer engine thật và xác nhận riêng mic/camera/audio/call. PC WebSocket không thay thế media peer.
- Submission:canonicalGit,Word tổng,ZIP/screenshots/APK vàAI disclosure chưa hoàn tất từ hồ sơ nhóm;không sửa history.

Đã đóng các gap chính ởdirectreply/recall/forward/delete/pin/unpin,read receipts,pagination,group2way/role/add/remove/leave,offline pending/reconnect/dedup,display name,phone discovery/search,friendreject,blockUI vàrotationContacts/Settings theo ledger. Không suy ra toàn bộappđạt60/60.
