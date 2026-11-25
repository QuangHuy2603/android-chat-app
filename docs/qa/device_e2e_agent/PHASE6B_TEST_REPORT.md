# Phase 6B — Kiểm thử tiếp nối trên A71

Ngày: 16/11/2026, Asia/Saigon. Thiết bị SM-A715F, Android 11/API 30. App `vn.edu.hcmute.androidchat` kết nối Ktor QA cổng 18080 và PostgreSQL `android_chat_qa` cổng 55484.

## Phạm vi

Đã đọc đủ tám báo cáo Phase 6 và tập trung các gap. Không sửa production code, không chạy lại 205 tests, không dùng emulator, không uninstall hoặc clear app data. Không tác động container, volume hoặc database nhóm. Các thao tác audio, microphone, camera và gọi điện vẫn chưa thực hiện.

39 scenario mới: 32 PASS, 1 FAIL, 3 PARTIAL, 3 BLOCKED. Trong đó 2 checks chỉ API; fixture/MIME và source-metadata là kiểm tra hỗ trợ, không được tính là UI E2E.

Nguồn số liệu cuối là `logs/6b-scenario-ledger.json` và phần Phase 6B trong `DEVICE_TEST_MATRIX.md`. Hai negative API checks được gắn `API_ONLY_PASS`; fixture setup và source inspection không được biến thành bằng chứng UI PASS. Một scenario có thể gồm nhiều assertion liên quan.

## Kết quả theo luồng

| Luồng | Expected | Actual / bằng chứng |
|---|---|---|
| SAF/media | Chọn đúng fixture QA rồi upload/download | Files tồn tại và MIME đúng nhưng DocumentsUI không có đường Downloads. Người dùng cũng không tìm thấy file. Photo picker không nhận diện được fixture an toàn. Cancel picker PASS; media/avatar E2E BLOCKED trước upload. |
| DEV-01 | Fresh register tự kết nối realtime | Backend trả 201 lúc 20:31:08.401; WS user mới kết nối lúc 20:31:08.646. Các snapshot UI sau đó đều Connected. Không tái hiện lỗi kéo dài; không khẳng định đã loại trừ race. |
| Direct chat | Reply, recall, forward, delete, pin/unpin, receipts, pagination | Có UI, PC và DB evidence tương ứng. Nút Load older đưa PAGE-000 vào UI thay vì chỉ PAGE-030. Tin dài đã lưu 446 ký tự; IME không giữ đủ 1.210 ký tự yêu cầu nên kiểm integrity dài hơn còn PARTIAL. |
| Group | Hai chiều, role, add/remove, leave và quyền truy cập | PC nhận event từ điện thoại rồi reply xuất hiện trên điện thoại. UI đổi role, xóa/thêm lại thành viên, rời nhóm. DB ghi ADMIN/REMOVED/ACTIVE/LEFT đúng lượt; user bị xóa/rời nhận 403. |
| Offline/retry | Transport mất thật, pending rồi gửi lại một lần | Cold start không reverse báo lỗi kết nối. Dừng đúng Java QA khi room đang mở tạo trạng thái unsent/retry. Restart QA tự reconnect, gửi tin; DB có đúng một row. |
| Auth/Contacts | Password policy, display name, phone/privacy, friend/block | Password ngắn bị từ chối; display name lưu DB. UI toggle discovery cho PC lookup 200/404; phone search có result; reject, block/unblock đã thực hiện. Block UI gây server 403 và unblock khôi phục 200. |
| Rotation/layout | Giữ màn và state; khôi phục settings | Contacts giữ search state qua ngang/dọc. Settings vẫn ở profile. Font tạm 1,3 có screenshot; không phải review mọi màn. Khôi phục font 0,8, rotation 0/0 và reverse 18080. |
| OTP | Code sai/hết hạn/lượt thử bị giới hạn | Request sai thực nhận 400. Success ở 256 giây không phải expiry test. Challenge khác gửi sau 323 giây bị 400 và user vẫn unverified. Strict run có đủ năm request sai 400 và code gốc cũng 400 ở tuổi 249 giây. Request thứ tư trong window trả 429. |

## Commands và evidence

ADB dùng `devices -l`, `reverse --list`, `shell ls` thư mục QA, `uiautomator dump`, `screencap`, `input`, `am force-stop/am start` chỉ app QA và logcat theo app PID. Rotation/font tạm thời được lưu và khôi phục trong `finally`.

QA backend listener được xác minh bằng port 18080 và Java command line trước khi dừng. Khởi động lại với JDBC `jdbc:postgresql://127.0.0.1:55484/android_chat_qa` và thư mục media QA cũ. Health sau khôi phục là UP/database UP.

SQL chỉ chạy trong `android-chat-qa-postgres`, giới hạn các IDs tổng hợp mới. `logs/6b-db-assertions.txt` chứa các assertion reply/recall/forward/hide, membership, reject, phone, unique message và pagination. Không lưu JWT/password/OTP. Raw picker dumps không thuộc deliverables.

Chi tiết lỗi: `PHASE6B_BUG_REPRODUCTIONS.md`. Các giới hạn còn lại: `PHASE6B_REMAINING_GAPS.md`. Voice: USER MANUAL AUDIO TEST REQUIRED. WebRTC: BLOCKED — SECOND WEBRTC PEER REQUIRED. Không có MANUAL USER PASS được tự gán.
