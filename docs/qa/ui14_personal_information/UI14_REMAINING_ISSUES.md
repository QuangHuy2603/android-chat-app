# UI-14 — Phần còn cần kiểm chứng

Backend/PostgreSQL integration PASS. A71 form tests 2/2 và MainActivity live 1/1 PASS. device-results.json xác nhận đủ bảy trường Android UI → HTTP → PostgreSQL QA, fixture ID111. Có đủ sáu ảnh thật trong screenshots; không còn blocker ADB.

Đã kiểm trên A71: Settings/editor; bốn text fields; chọn/xóa/chọn lại ngày sinh; ngày tương lai disabled; gender/relationship; một visibility FRIENDS; Back không mutation; Save; Profile sau Save; mở lại editor sau Activity recreation; light/dark; form dark fontScale 1.3 trong test (không đổi system font).

Coverage còn thiếu: process death/relaunch; đầy đủ English/System trong UI14; logout/login account switch và late response trên máy thật; kiểm thủ công chi tiết TalkBack. Backend đã có authorization/current-friendship/block/search privacy checks; không suy rộng thành PASS cho mọi tình huống UI chưa chạy.

Không còn thao tác bắt buộc cần chính chủ cho các bài test đã hoàn tất. Người dùng có thể bắt đầu manual QA với tài khoản demo của mình. Chưa tuyên bố toàn bộ project sẵn sàng nộp bài hoặc mọi case UI14 đều đã phủ.

Không thay đổi dữ liệu cá nhân demo01–demo10, database/container nhóm, DocumentsUI hoặc system settings. Phiên đăng nhập và theme/language ban đầu được phục hồi bằng finally trong live test; tài khoản test được logout. Backend/DB QA giữ nguyên 18080/55484.
