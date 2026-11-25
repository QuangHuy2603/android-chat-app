# Ma trận kiểm thử độc lập

Ngày chạy: 16/11/2026. Kết quả được đọc lại từ XML sau khi chạy mới Android unit tests và các backend suite đã chọn.

## Trạng thái

- VERIFIED_PASS: hành vi đã được xác minh trực tiếp.
- VERIFIED_FAIL: hành vi sai đã được xác minh; ghi rõ nếu chỉ là source audit.
- AUTOMATED_ONLY_PASS: test tự động qua, chưa xác minh runtime.
- PARTIAL: có bằng chứng một phần hoặc giới hạn.
- BLOCKED: không thể kiểm tra do điều kiện hiện tại.
- NOT_TESTED: không thực hiện.

## Build và test runner

| Nền tảng / lệnh | Kết quả | Chi tiết |
|---|---|---|
| Android gradlew.bat assembleDebug | VERIFIED_PASS | Debug APK build/package thành công. |
| Android gradlew.bat testDebugUnitTest --rerun-tasks --no-daemon "-Djava.net.preferIPv4Stack=true" | AUTOMATED_ONLY_PASS | 21 XML suite, 124 tests, 124 pass, 0 fail, 0 error, 0 skipped. |
| Android gradlew.bat lintDebug | VERIFIED_FAIL | Task thất bại. Lint: 39 lỗi, 61 cảnh báo, 2 hint; có NewApi java.time, WrongConstant, thiếu dịch và lỗi escape local.properties phụ thuộc môi trường Windows. |
| Android connectedDebugAndroidTest | BLOCKED | ADB không thấy thiết bị; không khởi động emulator, không cài app. |
| Backend assemble/test với 8 class filter dưới đây | AUTOMATED_ONLY_PASS | 8 XML suite, 64 tests, 64 pass, 0 fail/error/skipped. Log không có DB_URL; dùng fixture/in-memory hoặc file tạm. |
| Backend toàn bộ suite | PARTIAL | DevServerTest không chạy vì bắt đầu Netty bằng start(wait=true) trên cổng 8080 và có thể giữ process dài hạn. |
| GET http://127.0.0.1:8080/health | BLOCKED | Connection refused; Ktor không chạy. |
| ADB | BLOCKED | physical_connected=0, unauthorized=0; không khởi động emulator. |
| WebRTC media hai chiều | BLOCKED | Chưa có peer WebRTC thứ hai; không gọi. |

Backend class filter: ApplicationTest, AuthRoutesTest, ChatRegressionD31D35Test, media.CallRoutesTest, media.MediaNettyUploadTest, media.MediaRoutesTest, media.MediaStorageTest, media.PushTokenRoutesTest. DevServerTest bị loại trừ; 64 không có nghĩa toàn bộ backend test count.

## Android XML suites

| Suite | Test |
|---|---:|
| ExampleUnitTest | 1 |
| AuthViewModelTest | 12 |
| AuthSessionManagerTest | 8 |
| ChatRealtimeParserTest | 7 |
| ChatRestParserTest | 7 |
| ChatTimeFormatterTest | 1 |
| ChatViewModelsTest | 19 |
| ContactsRepositoryTest | 10 |
| ContactsViewModelTest | 13 |
| CreateGroupViewModelTest | 4 |
| BatchMediaViewModelTest | 3 |
| CallViewModelTest | 5 |
| GroupCallControllerTest | 2 |
| LocationModelsTest | 3 |
| MediaFoundationTest | 11 |
| DevicePushRegistrarTest | 2 |
| StickerCatalogTest | 2 |
| VoiceMessageViewModelTest | 4 |
| WallpaperModelsTest | 1 |
| AuthAppSettingsStoreTest | 4 |
| NavigationRotationRegressionTest | 5 |
| **Tổng** | **124** |

Tên suite đầy đủ và kết quả máy đọc tại android-app/app/build/test-results/testDebugUnitTest. Đây là pass rate, không phải coverage hay bằng chứng độ tin cậy production.

## Ma trận chức năng

| Chức năng | Trạng thái | Căn cứ / phần chưa kiểm tra |
|---|---|---|
| Đăng ký/đăng nhập/validate | AUTOMATED_ONLY_PASS | Auth ViewModel/Session tests và source; không gọi API thật/DB. |
| Session refresh/logout | PARTIAL | Source có refresh/revoke và kiểm tra session REST/WS; chưa thử token sau logout trên server. |
| Profile/avatar/settings | PARTIAL | Có source/UI; chưa kiểm tra API/ảnh trên máy. |
| Tìm username/request/accept | AUTOMATED_ONLY_PASS | Repository/ViewModel tests; chưa live API. |
| Tìm bằng số điện thoại | VERIFIED_FAIL (source audit) | Có search path nhưng không có register/OTP/verify phone flow. |
| Chat 1:1 gửi/nhận | AUTOMATED_ONLY_PASS | Parser/ViewModel/backend tests; backend live tắt. |
| Block ngăn nhắn tin | VERIFIED_FAIL (source audit) | Contract yêu cầu; đường WS send không kiểm tra user_blocks. |
| Nhóm, thành viên, message | AUTOMATED_ONLY_PASS | Source/tests có; chưa live multi-user/membership demo. |
| Receipts/reply/forward/edit/delete/reaction/pin | PARTIAL | Source/parser/backend logic có; chưa xác minh từng thao tác trên client thật. |
| SQLite cache/offline/pagination | PARTIAL | SQLiteOpenHelper/repository có; chưa kiểm tra offline/cold restore. |
| Chọn ảnh/PDF/video và upload | AUTOMATED_ONLY_PASS | Source wiring, validator và test upload local; chưa upload server hiện tại. |
| Voice record/upload/playback | PARTIAL | Source/unit test có; chưa bấm ghi âm/phát hoặc xác minh A71. |
| Push token | PARTIAL | API boundary/provider-neutral; FCM chưa hoàn chỉnh, không có notification test. |
| Location/sticker/wallpaper | PARTIAL | Có source/UI/tests từng phần; chưa runtime. |
| Call signaling | AUTOMATED_ONLY_PASS | Call state/signaling tests; chưa hai thiết bị. |
| Audio/video hai chiều | BLOCKED | Chưa có peer WebRTC thứ hai/TURN end-to-end evidence. |
| Vietnamese/English | PARTIAL | Có resource VI/EN; còn chuỗi hard-code và missing translation. |
| Rotation/navigation | PARTIAL | Có state giữ route và 5 test NavStateController riêng; không test Activity/Compose lifecycle. |
| PostgreSQL persistence/API | BLOCKED | DB lên nhưng Ktor tắt; không tạo/sửa bản ghi. |
| Git/ZIP nộp bài | VERIFIED_FAIL | Snapshot thiếu .git; chưa thấy ZIP hoặc DOCX tổng kết. |

## Giới hạn

- Không có coverage report được xác minh.
- Backend suite không dùng PostgreSQL theo log.
- Không chạy client_b_sim.py, seed_users.py hoặc upload_test_media.py vì có dữ liệu demo hard-coded và/hoặc ghi DB/message.
- Không chạy DevServerTest vì tác dụng khởi động server có thể tồn tại sau task.
- Không cài APK, khởi động emulator, phát audio hoặc gọi.
