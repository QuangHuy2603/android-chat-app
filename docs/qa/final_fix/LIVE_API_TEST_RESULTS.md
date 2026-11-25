# Live API integration — PASS

Ngày 16/11/2026. QA: `android-chat-qa-postgres`, DB `android_chat_qa`, volume `android_chat_qa_pgdata`, `127.0.0.1:55484`. Ktor QA cổng 18080, JDBC `jdbc:postgresql://127.0.0.1:55484/android_chat_qa`. Không dùng repository in-memory cho lượt live này. Password đọc từ local temp ACL current-user-only; không ghi giá trị vào repo/log/report. Container/volume nhóm không bị thay đổi.

Commands: `gradlew.bat installDist`; khởi động Java với environment QA; `python docs/qa/final_fix/live_qa.py`. Expected statuses/assertions và actual nằm trong `live-results.json`: **43/43 PASS**. HTTP đi socket localhost tới Ktor Netty thật, repository PostgreSQL thật. WS client dùng RFC6455 header Authorization và masked frames.

Đã kiểm health (database UP), missing/invalid bearer 401, register/login, profile update, phone enrollment/code verify/discovery OFF→ON, public response không tiết lộ phone, friend request accept/reject, direct creation, group với ba thành viên, outsider group history bị từ chối, WS ACK, DELIVERED/READ receipts, block direct REST/forward/WS, group vẫn gửi khi block, unblock khôi phục, PDF upload/download, outsider media 404, refresh rotation/replay rejection, logout/session revocation và refresh sau logout bị từ chối.

Lượt fixture đầu tạo group chỉ hai người bị 400 đúng contract; sửa QA fixture thành ba người + outsider thứ tư và chạy lại. Không phát hiện production-source bug. Không dùng response có token làm evidence; token chỉ ở memory và file continuation ngoài repo ACL hạn chế.

Sau restart riêng backend QA: **11/11 PASS** trong `persistence-results.json`: health, session/user, message history, metadata/PDF bytes, oversized frame closure và health sau oversized frame. Các check trùng endpoint được tính riêng vì assertion/status khác nhau. Tổng **54 checks**, không phải 54 JUnit tests.

Giới hạn: chưa gọi SMS provider thật, chưa Android UI hay WebRTC media. Chưa load/stress test. Không kiểm tra session WS đã mở tiếp tục sau logout (chỉ REST/session revocation); đây vẫn là case nên mở rộng trước production.
