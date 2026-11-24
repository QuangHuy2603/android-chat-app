# Báo cáo kiểm toán độc lập toàn dự án

**Ngày kiểm toán:** 16/11/2026  
**Thư mục được kiểm toán:** D:/HCMUTE/LapTrinhDiDong/mobile-main  
**Phạm vi:** đọc source/tài liệu, build, test tự động được chọn, kiểm tra Docker/PostgreSQL chỉ đọc, kiểm tra Git ở checkout anh em, đối chiếu ảnh và hồ sơ lịch sử.  
**Thay đổi:** chỉ sinh bộ báo cáo độc lập này; không sửa source sản phẩm, dữ liệu PostgreSQL, thiết bị hoặc lịch sử Git.

## Kết luận

**NOT READY.** Nhiều thành phần đã được triển khai trong source và 188 test tự động đã chạy đạt, nhưng chưa có backend chạy để kiểm API với PostgreSQL, chưa có A71 kết nối, lint Android còn lỗi, một số yêu cầu nghiệp vụ quan trọng chưa hoàn chỉnh, và thư mục mobile-main thiếu .git. Không coi ảnh cũ, test mô phỏng hay tài liệu lịch sử là bằng chứng kiểm thử hiện tại.

## Sức khỏe dự án

| Hạng mục | Kết quả độc lập | Mức tin cậy |
|---|---|---|
| Android source / APK | assembleDebug thành công; APK debug được tạo | Cao |
| Android unit tests | 124 test, 0 fail/error/skip trong XML mới chạy | Cao cho các test này |
| Android lint | Thất bại: 39 lỗi, 61 cảnh báo, 2 hint trong báo cáo lint | Cao |
| Backend build | assemble thành công trong lần chạy test đã chọn | Cao |
| Backend unit/API tests | 64 test thuộc 8 suite được chọn, 0 fail/error/skip | Cao cho suite được chọn |
| Toàn bộ backend suite | DevServerTest không chạy vì khởi động server dài hạn trên 8080 | Chưa xác minh |
| PostgreSQL | PostgreSQL 16 trong container sẵn sàng; schema hiện có 15 bảng | Cao cho trạng thái hiện tại |
| Backend /health và API thật | BLOCKED: localhost:8080 từ chối kết nối | Cao |
| Android thật | BLOCKED: ADB không phát hiện thiết bị; không khởi động emulator | Cao |
| Hai chiều WebRTC | BLOCKED: chưa có peer WebRTC thứ hai; không gọi thử | Cao |
| Git nộp bài | NOT READY: snapshot thiếu .git; chưa thể chứng minh provenance toàn bộ | Cao |

## Kiến trúc đã kiểm tra

- Android dùng Kotlin, Jetpack Compose, Material 3; luồng chính dùng ViewModel/StateFlow và repository.
- Backend dùng Kotlin/Ktor Netty, JWT, REST và WebSocket; cấu hình có PostgreSQL.
- Cache cục bộ dùng SQLiteOpenHelper; không thấy cơ sở gọi đây là Room.
- Auth giữ session/token bằng Android Keystore; production cần cấu hình môi trường rõ ràng.
- Media picker/voice có source chọn tệp, upload HTTP có xác thực và xếp message vào luồng chat. Đây là xác minh source, chưa phải test server/điện thoại.
- Có mã WebRTC PeerConnection, track, offer/answer, ICE và STUN công cộng. Chưa xác minh TURN hoặc media hai chiều.
- README hướng dẫn migration V001–V004 nhưng source có V001–V006. Schema hiện tại có bảng tương ứng, song không có bảng ledger để xác minh lịch sử chạy migration theo thứ tự.

## Build, test và kiểm tra thủ công

Android: assembleDebug/packageDebug thành công. testDebugUnitTest chạy mới bằng --rerun-tasks: 124 test pass. lintDebug làm task tổng hợp thất bại; báo cáo lint ghi nhận lỗi API java.time trên minSdk 24, WrongConstant, chuỗi dịch còn thiếu và lỗi escape đường dẫn phụ thuộc môi trường Windows. Xem TEST_EVIDENCE_INDEX.md và INDEPENDENT_TEST_MATRIX.md.

Backend: assemble và 8 suite được chọn chạy thành công, 64 test pass. Test dùng fixture/in-memory hoặc tệp tạm; log không có DB_URL. Không chạy DevServerTest vì test bắt đầu Netty bằng start(wait=true) trên cổng 8080. Kết quả không chứng minh tích hợp PostgreSQL.

PostgreSQL: container postgres-android-chat đang chạy, bind localhost:5432 và volume pgdata_android_chat. pg_isready trả lời sẵn sàng. Truy vấn chỉ đọc xác nhận 15 bảng và số lượng tổng hợp (không đọc PII): users 3, sessions 11, conversations 1, conversation_members 2, messages 5, message_receipts 1, media_objects 5, friend_relationships 2, friend_requests 0, user_blocks 0, call_sessions 0, device_push_tokens 0. Không sửa dữ liệu. Backend không chạy nên không kiểm tra /health, đăng nhập, CRUD hoặc persistence qua restart.

Thiết bị: ADB devices -l có 0 thiết bị vật lý. Không cài APK, đổi cài đặt máy, mở emulator, chạy PC harness ghi dữ liệu, phát audio hoặc gọi.

## Lỗi có tác động lớn

1. **HIGH — chặn người dùng không ngăn gửi direct message.** Contract yêu cầu cặp bị chặn không chat được; đường WebSocket gửi message/ChatRepository kiểm tra membership nhưng không gọi kiểm tra user_blocks. VERIFIED_FAIL ở source audit; chưa tái hiện API vì backend không chạy.
2. **HIGH — tìm theo số điện thoại không có luồng đăng ký/xác minh.** UI/API tìm kiếm có mặt, nhưng auth/profile không có đường nhập và xác minh số; cờ discoverable chỉ chấp nhận số đã xác minh.
3. **HIGH — minSdk 24 không khớp việc dùng java.time.** lint báo NewApi ở các call site, chưa thấy core-library desugaring. Có nguy cơ lỗi trên Android 24–25; chưa thử thiết bị.
4. **MEDIUM — reconnect WebSocket có thể dùng access token cũ.** Client giữ lastAccessToken; reconnect sau khi token hết hạn có thể bị 401 dù session manager có khả năng refresh.
5. **MEDIUM — maxFrameSize WebSocket là Long.MAX_VALUE.** Rủi ro tiêu thụ bộ nhớ khi nhận frame quá lớn.
6. **MEDIUM — tokenAccessor dùng runBlocking trong MainActivity.** Có nguy cơ chặn main thread.
7. **MEDIUM — thiếu bản dịch tiếng Anh.** Một số Toast/chuỗi trong MainActivity còn hard-code tiếng Việt; lint cũng báo thiếu dịch.
8. **MEDIUM — checklist migration lỗi thời.** README chỉ liệt kê V001–V004 trong khi source có V005–V006.

Diễn giải và evidence chi tiết nằm trong INDEPENDENT_BUG_REPORT.md.

## Database, Git và rubric

Database còn hoạt động, nhưng backend tích hợp không hoạt động tại thời điểm audit. Không có migration ledger, nên “đã áp đủ theo thứ tự” chưa được chứng minh bằng metadata.

mobile-main là snapshot không có .git. Checkout android-chat-app là checkout khác, sạch trên nhánh feature/media-foundation. So sánh path-level không tái hiện đúng tuyên bố lịch sử “thiếu khoảng 110 file”; xem GIT_SUBMISSION_AUDIT.md. Không copy .git tùy tiện, không giả commit hay tác giả.

Ước tính thận trọng: 26/60 điểm kỹ thuật; 40 điểm trình bày/demo/Q&A để trống đến khi diễn ra buổi thật. Đây không phải điểm chính thức. Xem RUBRIC_REEVALUATION.md.

## Tuyên bố trước đây được xác nhận/điều chỉnh

- “124 Android + 64 Backend = 188 test đạt”: xác nhận cho Android unit suite và 8 backend suite đã chọn; không xác nhận toàn bộ backend task.
- BUG-11 “PostgreSQL đang tắt”: không còn đúng tại thời điểm kiểm tra; container hiện up, volume persistent, 15 bảng hiện hữu.
- BUG-12 “xoay màn hình đã pass trên A71”: source có thay đổi và 5 test logic, nhưng audit này không xác minh lại A71; test dựng NavStateController riêng, nên PARTIAL.
- BUG-13 “logout vẫn cho access token dùng tới hết hạn”: bị bác bỏ trong cấu hình DB/session validation hiện tại của REST và WebSocket. Chưa kiểm API sống.
- BUG-10 số “110 file” không tái hiện bằng phép so sánh path hiện có; attribution vẫn chưa thể suy ra từ snapshot.
- Ảnh docs/screenshots/12_chat_room_1to1.png thực ra là màn Tìm kiếm/Liên hệ, không phải phòng chat 1-1.
- Báo cáo QA trước ghi call PASS nhưng cũng nói media hai chiều chưa xác minh; trạng thái đúng là BLOCKED.

## Việc đầu tiên của manual QA

Chưa cài APK. Kết nối và mở khóa Samsung A71, bật USB debugging nếu cần, chấp nhận hộp thoại ủy quyền USB debugging, rồi chạy:

    & 'C:\Users\huy\AppData\Local\Android\Sdk\platform-tools\adb.exe' devices -l
    & 'C:\Users\huy\AppData\Local\Android\Sdk\platform-tools\adb.exe' shell getprop ro.build.version.release

Gửi lại kết quả (che serial nếu muốn) và phiên bản Android. Nếu thấy unauthorized, mở khóa máy, chấp nhận hộp thoại rồi chạy lại. Nếu danh sách trống, kiểm tra cáp truyền dữ liệu, chế độ USB và USB debugging. Chỉ sau khi chẩn đoán kết quả mới chuyển bước; chưa cài/ghi đè APK.

## Bộ báo cáo

- INDEPENDENT_BUG_REPORT.md
- INDEPENDENT_TEST_MATRIX.md
- RUBRIC_REEVALUATION.md
- TEST_EVIDENCE_INDEX.md
- GIT_SUBMISSION_AUDIT.md
- MANUAL_TEST_GUIDE_A_TO_Z.md
- MANUAL_TEST_RESULT_TEMPLATE.md

