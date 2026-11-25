# UI-04 — Những phần còn lại

Năm vấn đề được xử lý trong source và có regression tương ứng. Không có blocker chức năng mới trong các case đã chạy. Chưa thể coi đây là full system acceptance hay xác nhận toàn bộ rubric.

| Phần | Giới hạn / việc chủ máy nên kiểm tiếp |
|---|---|
| Ba thiết bị thật | Chưa chạy QA đồng thời ba máy. Chủ dự án tự thử đổi tài khoản nhiều lần, search và mở friend chat trên các máy đang dùng |
| Race mạng thật | Late-response/cancellation được kiểm điều khiển bằng unit test; A71 đã đổi demo01→demo02→demo01 và background/foreground. Chưa cưỡng bức packet loss/latency thật hoặc mọi interleaving |
| Đồng bộ friend phía kia | PC/API xác minh hai phía; Android refresh khi entry/resume. Chưa có realtime friendship push, không hứa bên kia cập nhật khi đứng yên mãi trong cùng màn hình |
| Error/retry | Unit đã kiểm direct error/retry, unfriend error/retry và refresh race; không tự tắt Wi-Fi/mạng hệ thống để tái hiện trên A71 |
| VI/EN / font | Có resources VI/EN; A71 các flow mới chính bằng VI; Contacts Light/Dark font1.3 có ảnh. Chưa duyệt mọi màn và mọi cỡ font/ngôn ngữ/IME tổ hợp |
| System theme | LIGHT/DARK/SYSTEM App Root regression PASS; không đổi theme Samsung. Cold-start theme chi tiết vẫn dùng evidence UI-03 cho code startup không đổi |
| Phone verification | Fixture dùng development provider offline, không gửi SMS thật. Lookup privacy API/real PostgreSQL đã kiểm; không coi đây là nghiệm thu SMS provider production |
| Media/voice/calls/DEV-03 | Không sửa logic, không chạy mic/camera/audio/call hoặc can thiệp DocumentsUI. Full media/call manual QA giữ gap của phase trước |
| Lint / bài nộp | 0 errors, còn 59 warnings và 2 hints. Snapshot workspace không có .git; cần lịch sử đóng góp thật, DOCX và demo/vấn đáp theo rubric; không tự tạo history |
| Stitch | Không có đối chiếu pixel từ Stitch trong lượt này; giữ style hiện tại và bố cục Contacts do task cho phép |

Chủ máy không cần khôi phục dữ liệu/theme: test đã trả encrypted session, language và theme ban đầu; original session được xác minh active. Demo friendships/requests/blocks được đối chiếu digest trước/sau, không tự thay đổi. Không mở dữ liệu cá nhân hoặc xóa app data.

Đề nghị manual tiếp theo: kiểm Hiện/Ẩn khi nhập/sửa cursor trên Login và Register; dùng ba máy tự kiểm kết quả search và Contacts sau logout/login; mở lại direct từ friend để xem đúng tên/back; tự xác nhận unfriend trên cặp tài khoản chủ máy chọn và xem bên kia sau refresh/resume. Các thao tác đổi quan hệ demo chỉ do chủ máy tự quyết định.
