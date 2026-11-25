# UI-07 — Giới hạn

- Full missed-call filtering chưa có domain data hợp lệ: Backend hiện chưa ghi nhận MISSED. UI có filter và thông báo rõ giới hạn, không gắn ENDED/DECLINED thành missed. Đây là PARTIAL về dữ liệu missed, không claim completed missed E2E.
- Start/duration không có dữ liệu đáng tin cậy; chỉ last update. Không backfill hoặc suy đoán lịch sử cũ.
- QA17 không có call rows; ảnh empty nếu chạy MainActivity là dữ liệu thật. Populated list/details chỉ kiểm bằng synthetic fixture hoặc TEMP PostgreSQL, không giả production history PASS.
- USB đã khôi phục; APK UI07 và test APK cài install-r thành công. A71 PASS14/14, 4/4tabs và7screenshots thật đã có. Giữ cáp ổn định; nếu mất reverse sau disconnect, chạy START_QA.cmd lại.
- Search call giới hạn lịch sử đã tải; tải thêm/mở rộng chưa phải server search toàn bộ history. Pagination keyset theo last update: cuộc gọi đang active có thể di chuyển thứ tự khi được cập nhật; dedup theo callId.
- Call History không chứng minh voice/video/WebRTC hai chiều, group call3máy hoặc reconnect audio. Các mục đó NOT RUN theo giới hạn task; không tự tạo cuộc gọi.
- TalkBack và OS theme switching không chạy. ThemeRootDeviceTest trên A71 PASS và trả exact theme preference/session ban đầu; không đổi theme hệ điều hành.

Bước tiếp theo: chủ thiết bị manual review4tabs và empty history. Trước khi mong đợi lịch sử từ cuộc gọi WebRTC thật, cần khép khoảng trống ghi WS bên dưới và test trên3máy theo yêu cầu riêng; không tự tạo calls trong UI07.

## OPEN — WebSocket call recording

MainActivity tạo CallViewModel/GroupCallViewModel với signalSender=callSignalSender. startWebRtcCall gửi INVITE qua chatTransport.sendCallSignal; Backend ChatWebSocketRoutes.handleCallSignal chỉ kiểm membership rồi broadcast payload, không gọi CallSessionRegistry.persistSession hoặc ghi call_sessions. Persistence hiện có thuộc HTTP Call Registry endpoints. Vì vậy call qua luồng WS hiện hành chưa có đường ghi history được nối, không thể tuyên bố mọi cuộc gọi từ app sẽ xuất hiện trong tab.

UI07 bổ sung read API/UI cho records đã được persist, không refactor signaling hoặc ghi lịch sử từ payload không có state-machine validation. Cần một task tích hợp authoritative call lifecycle vào persistence (cùng callId/participant authorization, reject/cancel/timeout semantics, timestamps) với regression và actual multi-device QA trước khi đánh dấu CALL_HISTORY_RECORDING_E2E_PASS. Status: Navigation/UI/read API VERIFIED; toàn bộ WebRTC→history recording PARTIAL/OPEN.
