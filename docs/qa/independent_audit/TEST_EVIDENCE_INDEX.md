# Danh mục bằng chứng kiểm thử

**Thời điểm:** 16/11/2026. Tất cả kết luận dưới đây phân biệt artifact hiện có với kiểm tra runtime. Không ghi token, password, khóa hay giá trị bí mật.

## Lệnh đã chạy

### Android

Từ thư mục android-app:

    .\gradlew.bat testDebugUnitTest --rerun-tasks --no-daemon "-Djava.net.preferIPv4Stack=true"

Kết quả: BUILD SUCCESSFUL. Đọc XML tại android-app/app/build/test-results/testDebugUnitTest: 21 suite, 124 tests, 124 pass, 0 failure, 0 error, 0 skipped.

    .\gradlew.bat assembleDebug

Kết quả: assembleDebug/packageDebug thành công. Artifact hiện có: android-app/app/build/outputs/apk/debug/app-debug.apk. Đây là debug APK; không có cài đặt vào điện thoại.

    .\gradlew.bat lintDebug

Kết quả: thất bại. Báo cáo: android-app/app/build/intermediates/lint_intermediate_text_report/debug/lintReportDebug/lint-results-debug.txt. Tổng: 39 lỗi, 61 cảnh báo, 2 hint. Finding quan trọng gồm NewApi cho java.time khi minSdk 24, WrongConstant, thiếu bản dịch, và PropertyEscape ở local.properties trên Windows.

Lệnh tổng hợp ban đầu gọi unit test, assembleDebug, lintDebug cùng lúc; build/package hoàn tất nhưng lint làm task tổng hợp thất bại. Unit suite sau đó được ép chạy lại để không dựa vào trạng thái UP-TO-DATE.

### Backend

Từ thư mục backend, build và 8 class test đã chọn:

    .\gradlew.bat assemble test --rerun-tasks --no-daemon "-Djava.net.preferIPv4Stack=true" --tests vn.edu.hcmute.androidchat.backend.ApplicationTest --tests vn.edu.hcmute.androidchat.backend.AuthRoutesTest --tests vn.edu.hcmute.androidchat.backend.ChatRegressionD31D35Test --tests vn.edu.hcmute.androidchat.backend.media.CallRoutesTest --tests vn.edu.hcmute.androidchat.backend.media.MediaNettyUploadTest --tests vn.edu.hcmute.androidchat.backend.media.MediaRoutesTest --tests vn.edu.hcmute.androidchat.backend.media.MediaStorageTest --tests vn.edu.hcmute.androidchat.backend.media.PushTokenRoutesTest

Kết quả: BUILD SUCCESSFUL. XML ở backend/build/test-results/test: 8 suite, 64 tests, 64 pass, 0 failure/error/skipped. Build output cho thấy DB_URL không được đặt; các test liên quan dùng in-memory/test host hoặc tệp tạm.

Không chạy DevServerTest: backend/src/test/kotlin/vn/edu/hcmute/androidchat/backend/DevServerTest.kt gọi Netty start(wait=true) trên cổng 8080; đây là test có khả năng mở server kéo dài. Không khẳng định backend toàn bộ suite pass.

### Runtime, thiết bị và database

    Invoke-RestMethod http://127.0.0.1:8080/health

Kết quả: connection refused. Ktor không chạy tại thời điểm audit. Không khởi động server để tránh tác dụng tồn tại ảnh hưởng công việc khác.

    & 'C:\Users\huy\AppData\Local\Android\Sdk\platform-tools\adb.exe' devices -l

Kết quả: không có thiết bị vật lý; không dùng emulator. Không cài APK, chạy UI test, lấy logcat hay xác nhận adb reverse.

Docker được đọc chỉ: postgres-android-chat Up, PostgreSQL 16 Alpine, bind 127.0.0.1:5432, volume pgdata_android_chat. pg_isready báo accepting connections. Docker log tail có lần recovery sau shutdown không sạch rồi server ready. Không restart container.

SQL chỉ đọc dùng để đếm bảng và kiểm tra schema; không chọn PII, không INSERT/UPDATE/DELETE. Bảng hiện tại có 15 tên: call_sessions, conversation_members, conversations, device_push_tokens, friend_relationships, friend_requests, media_objects, message_hidden, message_reactions, message_receipts, messages, pinned_messages, sessions, user_blocks, users. Counts tổng hợp: users 3; sessions 11; conversations 1; members 2; messages 5; receipts 1; media_objects 5; friend_relationships 2; friend_requests/user_blocks/call_sessions/device_push_tokens 0. Không có migration ledger, nên không suy ra thứ tự áp migration chỉ từ schema.

Không gọi API auth, không tạo account, không gửi message/media, không chạy seed_users.py, upload_test_media.py hoặc client_b_sim.py. Các script đó có dữ liệu demo hard-coded và/hoặc thao tác ghi bền vững.

## Files nguồn đã đối chiếu

- Android manifest/Gradle/config: android-app/app/src/main/AndroidManifest.xml, android-app/app/build.gradle.kts, app config, network security config.
- Android navigation/session: android-app/app/src/main/java/vn/edu/hcmute/androidchat/MainActivity.kt.
- Android auth/token: android-app/app/src/main/java/vn/edu/hcmute/androidchat/feature/auth/data/AuthHttpApi.kt; android-app/app/src/main/java/vn/edu/hcmute/androidchat/feature/auth/data/AuthRepository.kt; android-app/app/src/main/java/vn/edu/hcmute/androidchat/feature/auth/session/AuthSessionManager.kt.
- Android chat: android-app/app/src/main/java/vn/edu/hcmute/androidchat/feature/chat/viewmodel/ChatRoomViewModel.kt; android-app/app/src/main/java/vn/edu/hcmute/androidchat/feature/chat/data/OkHttpChatWebSocketClient.kt; android-app/app/src/main/java/vn/edu/hcmute/androidchat/feature/chat/data/ChatRealtimeParser.kt; android-app/app/src/main/java/vn/edu/hcmute/androidchat/feature/chat/data/ChatLocalCache.kt.
- Android media/voice: android-app/app/src/main/java/vn/edu/hcmute/androidchat/feature/media/data/MediaRepository.kt; android-app/app/src/main/java/vn/edu/hcmute/androidchat/feature/media/data/HttpMediaUploadService.kt; android-app/app/src/main/java/vn/edu/hcmute/androidchat/feature/media/voice/VoiceMessageViewModel.kt.
- Android call: android-app/app/src/main/java/vn/edu/hcmute/androidchat/feature/media/call/WebRtcCallClient.kt; Android call view models trong android-app/app/src/main/java/vn/edu/hcmute/androidchat/feature/media/call/.
- Backend wiring: backend/src/main/kotlin/vn/edu/hcmute/androidchat/backend/Application.kt.
- Backend authentication/session: backend/src/main/kotlin/vn/edu/hcmute/androidchat/backend/auth/AuthRoutes.kt; backend/src/main/kotlin/vn/edu/hcmute/androidchat/backend/auth/AuthService.kt; backend/src/main/kotlin/vn/edu/hcmute/androidchat/backend/auth/AuthRepository.kt.
- Backend chat/WebSocket: backend/src/main/kotlin/vn/edu/hcmute/androidchat/backend/chat/ChatWebSocketRoutes.kt; backend/src/main/kotlin/vn/edu/hcmute/androidchat/backend/chat/ChatRepository.kt.
- Backend migrations: backend/migrations/V001__chat_schema_draft.sql đến backend/migrations/V006__media_push_calls.sql.
- Contract: docs/api-contract.md.
- Historical records: docs/qa/BUG_REPORT.md, FINAL_QA_REPORT.md, TEST_MATRIX.md, RUBRIC_SCORE.md.
- Official rubric: docs/requirements/rubric_vn.pdf.

## Evidence integrity and limits

Test XML chứng minh đúng test case chạy trên runner, không chứng minh coverage hoặc hành vi trên sản phẩm. Screenshot và XML UI cũ chỉ phản ánh lúc được chụp. Một ảnh tên chat 1-1 hiển thị màn tìm kiếm/liên hệ. Không có video/demo A71 mới trong audit này.

Build ghi output vào build directories. Không sửa production source, PostgreSQL data, Git history hay cài đặt thiết bị.


