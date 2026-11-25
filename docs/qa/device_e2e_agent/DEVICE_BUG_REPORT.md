> Phase7 mới nhất: DEV-04 đã FIXED/VERIFIED trên PostgreSQL thật vàA71;DEV-03 xác nhận system DocumentsUI root permission denial,còn chờ phê duyệt thay đổi hệ thống. Xem phase7/PHASE7_BUG_STATUS.md. Nội dung Phase6/6B bên dưới là lịch sử.

## Cập nhật Phase 6B — 16/11/2026

- DEV-01: không tái hiện trong fresh-register mới; backend handshake sau response245ms, UI Connected ở các snapshot sau. Không ghi FIXED hoặc kết luận root cause race.
- DEV-02: chỉnh phân loại thành giới hạn UIAutomator/geometry; không đủ bằng chứng kết luận accessibility bug. TalkBack chưa chạy vì giới hạn audio.
- DEV-03: tái hiện cả DocumentsUI và photo picker/ảnh đại diện. QA files tồn tại/MIME đúng, provider không disabled; user tự thử cũng không tìm thấy. BLOCKED ở chọn fixture, chưa chứng minh lỗi upload app/backend.
- DEV-04: confirmed UX/data gap — API name=null và client fallback Chat #id. Source/backend không resolve tên peer trong summary. Cần nhóm phê duyệt fix riêng; production source chưa đổi.
- Offline, reply/recall/forward/delete/pin/unpin, read receipt, pagination và group management gaps đã có evidence mới.
- OTP wrong/expiry/attempt-limit/request throttle đã kiểm bằng UI và server status thật; không dùng các input loops bị thiếu ký tự làm PASS.

Xem PHASE6B_BUG_REPRODUCTIONS.md để có bước tái hiện và giới hạn; kết luận mới này thay thế các suy đoán trong bảng Phase6 bên dưới.

# Lỗi và rủi ro quan sát

Ngày 16/11/2026. Thiết bị thật Samsung SM-A715F, Android11/API30. ADB reverse18080. Backend Ktor QA18080/PostgreSQL QA55484. Không sửa production code hoặc Git; không dùng emulator; không mic/camera/audio/call. Không thay DB/container nhóm. Tài khoản do Agent tạo là dữ liệu giả trong android_chat_qa.

|ID|Severity|Reproduce/Actual|Expected|Evidence/Status|
|---|---|---|---|---|
|DEV-01|MEDIUM|Fresh register QA→chat list báo Chưa kết nối;cold reopen chuyển Đã kết nối|Realtime sẵn sàng sau auth|02_registered_chatlist.png;PARTIAL,needs reproduction/root-cause;không sửa source|
|DEV-02|LOW–MEDIUM/accessibility|Chat composer và bottom navigation có zero/clipped UIAutomator bounds dù screenshot thấy nút;dùng screenshot physical coords thao tác được|Semantics/bounds hữu ích cho accessibility/test|04_room.png + hierarchy observation;confirmed tooling limitation,TalkBack chưa test|
|DEV-03|MEDIUM feature evidence|SAF Documents Recent tìm QA_ONLY_text không ra dù file đã push;media-scanner riêng không giúp|Chọn fixture QA để upload|BLOCKED fixture/picker route;chưa kết luận production defect|
|DEV-04|LOW UI|Direct từ PC hiển thị Chat #4 thay tên QA PC Peer|Tên peer rõ ràng nếu metadata available|04_room.png;PARTIAL contract/data presentation review|

Không phát hiện crash có bằng chứng trong current-PID recent log snapshot. Không kết luận không có crash toàn phiên. Email bị ADB/IME thay đổi là harness limitation,không quy app bug. Không sửa production source trong Phase6.
