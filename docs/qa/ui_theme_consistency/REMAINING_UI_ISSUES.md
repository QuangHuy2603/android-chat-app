# UI-03 — Khoảng trống và bàn giao

Các nguyên nhân palette tách rời root đã được sửa và kiểm theme trên A71. Chưa phát hiện lỗi theme mới trong tập render/root đã chạy. Không tuyên bố toàn bộ ứng dụng hoặc rubric đã PASS từ kiểm thử này.

| Phần còn lại | Trạng thái / hành động tiếp |
|---|---|
| Manual navigation và dữ liệu thật trên ba máy | Cần chủ dự án chạy; gallery không chứng minh chức năng hay mọi trạng thái network/error/focus/disabled |
| SYSTEM theo thay đổi Samsung light/dark | Resolver/root đã kiểm; chưa đổi setting hệ thống theo giới hạn task. Chủ máy có thể tự đổi và xem app đang mở |
| Native OS starting window / OEM transitions | Runtime app root và bars đã kiểm; starting window trước app draw vẫn có thể theo theme thiết bị |
| Dialog/menus ngoài sáu overlay đã chụp | Source đã audit semantic colors; chưa mở hết mọi dialog/state qua UI |
| Voice/call/live video | Chỉ render thụ động; không test mic/camera/playback/signaling/video frames. Scrim đen/trắng trên video là cặp tương phản có chủ đích |
| IME và accessibility toàn diện | Auth UI regression đã PASS; chưa kiểm mọi màn hình với IME, TalkBack hay mọi font/device size. Font 1.3 chỉ sáu scenario mỗi theme |
| DocumentsUI DEV-03 | Lỗi hệ thống từ phase trước, ngoài phạm vi UI-03; không đổi picker/provider/permissions |
| Lint | 59 warnings + 2 hints, 0 errors; chưa xử lý ngoài phạm vi theme |
| So khớp Stitch pixel tuyệt đối | Không tuyên bố đã truy cập/đối chiếu Stitch trong lượt này; giữ cấu trúc/icon/typography hiện có |

Không cần thao tác khôi phục theme: app đã trả về **Theo thiết bị / SYSTEM**, không đổi theme Samsung. APK cuối đã cài giữ dữ liệu/phiên. Chủ dự án có thể bắt đầu manual QA: chọn Tối trong Settings, đi qua Chat → Contacts → Profile/Settings → direct/group room → attachment/group dialogs; đổi Sáng và lặp lại; đóng/mở app rồi kiểm lựa chọn còn giữ. Kiểm chức năng ba máy theo lộ trình manual riêng; không dùng gallery screenshots làm bằng chứng E2E.

Chưa có cơ sở cấp điểm rubric mới hoặc kết luận toàn project sẵn sàng nộp chỉ từ task theme. Bản sửa đủ để chuyển sang manual QA giao diện trong phạm vi đã ghi, còn media picker và chức năng thực cần bằng chứng riêng.
