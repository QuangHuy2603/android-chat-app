# Hướng dẫn manual QA từ A đến Z — học theo từng chặng

**Thiết bị duy nhất:** Samsung Galaxy A71 qua USB. Không dùng emulator.  
**Nguyên tắc:** làm đúng một chặng, gửi kết quả/ảnh/log, chờ chẩn đoán rồi mới sang chặng kế tiếp. Tôi chưa thể ghi nhận PASS nếu bạn chưa tự chạy và xác nhận. Hiện tại ADB chưa thấy thiết bị.

## Quy tắc an toàn cho dữ liệu

Đăng ký, đăng nhập, gửi chat, tạo nhóm, block user, upload media và logout có thể ghi dữ liệu vào PostgreSQL hoặc thay đổi session. Chỉ chạy trên tài khoản test và database test được nhóm chấp thuận. Trước thao tác ghi, xác nhận rõ với người phụ trách DB. Không dùng tài khoản cá nhân hoặc production DB.

Không gửi password, access/refresh token, cookie, DB credential, khóa ký, private key hay ảnh chụp có các giá trị đó. Che serial khi chia sẻ log. Audio và cuộc gọi chỉ do bạn chủ động chạm trên điện thoại; không tự phát hoặc gọi tự động.

## Chặng 0 — kết nối ADB (làm đầu tiên, chưa cài APK)

### Mục đích

Xác nhận A71 được Windows/ADB nhận và lấy phiên bản Android trước khi kiểm thử tương thích. Trong lần audit, danh sách ADB rỗng.

### Chuẩn bị và thao tác

1. Cắm A71 bằng cáp truyền dữ liệu, mở khóa màn hình.
2. Nếu máy hỏi chế độ USB, chọn Truyền tệp / Android Auto hoặc chế độ truyền dữ liệu.
3. Bật Developer options và USB debugging nếu chưa bật. Khi hộp thoại hỏi cho phép USB debugging, chọn Allow.
4. Trong PowerShell chạy:

    & 'C:\Users\huy\AppData\Local\Android\Sdk\platform-tools\adb.exe' devices -l
    & 'C:\Users\huy\AppData\Local\Android\Sdk\platform-tools\adb.exe' shell getprop ro.build.version.release
    & 'C:\Users\huy\AppData\Local\Android\Sdk\platform-tools\adb.exe' shell getprop ro.build.version.sdk

### Kết quả mong đợi

Thiết bị xuất hiện trạng thái device, ví dụ:

    List of devices attached
    SERIAL_REDACTED device product:... model:SM-A715F ...

Sau đó có phiên bản Android (ví dụ 13) và API level dạng số. Gửi output thực tế; có thể thay serial bằng SERIAL_REDACTED.

### Nếu thất bại

- unauthorized: mở khóa điện thoại, chấp nhận hộp thoại USB debugging, chạy lại.
- Danh sách trống: thử cáp/USB port khác, chọn truyền dữ liệu, kiểm tra USB debugging và driver Windows.
- offline: rút/cắm lại cáp, mở khóa máy, chạy lại adb devices -l.
- Không cài app hay chạy tiếp nếu chưa có trạng thái device.

**Dừng tại đây và gửi kết quả để được chẩn đoán.** Chặng tiếp theo chỉ bắt đầu sau khi xác nhận kết nối.

## Chặng 1 — kiểm tra máy dev, Docker, PostgreSQL và backend

### Mục đích

Xác nhận dịch vụ trước khi tạo dữ liệu. Không reset DB, không restart container đang phục vụ công việc khác.

### Thao tác chỉ đọc

Trong PowerShell:

    docker ps --filter name=postgres-android-chat
    docker exec postgres-android-chat pg_isready
    Test-NetConnection 127.0.0.1 -Port 5432
    Invoke-RestMethod http://127.0.0.1:8080/health

Kỳ vọng: container Up, pg_isready báo accepting connections, cổng 5432 reachable, /health trả status UP và database UP. Tại audit container/DB đạt, backend 8080 connection refused. Nếu backend chưa chạy, xác định cấu hình local DB_URL/DB_USER/DB_PASSWORD/JWT_SECRET trong Android Studio Run Configuration hoặc secret store; không ghi secret ra terminal/history/chat.

Khi người phụ trách xác nhận được phép khởi động backend:

    Set-Location 'D:\HCMUTE\LapTrinhDiDong\mobile-main\backend'
    .\gradlew.bat run

Chỉ chạy sau khi xác nhận cổng 8080 chưa dùng và khởi động server được phép. Theo dõi log trong cửa sổ đó; từ cửa sổ PowerShell khác gọi /health. Không dùng DevServerTest thay lệnh này vì test có thể giữ server mở.

### Xác minh DB chỉ đọc

Dùng công cụ PostgreSQL đã cấu hình, không đặt credential vào command line. Truy vấn aggregate:

    SELECT COUNT(*) FROM users;
    SELECT conversation_id, COUNT(*) FROM messages GROUP BY conversation_id;
    SELECT COUNT(*) FROM media_objects;
    SELECT COUNT(*) FROM user_blocks;
    SELECT COUNT(*) FROM sessions WHERE revoked_at IS NOT NULL;

Ghi count trước/sau thao tác test được phép. Không dùng DELETE/TRUNCATE/UPDATE để dọn test.

### Thu thập bằng chứng

Chụp trạng thái Docker, /health không có credential và kết quả SQL aggregate. Che token, password, Authorization header, phone/email trước khi chia sẻ log.

## Chặng 2 — cấu hình build và cài đặt app

Cài hoặc ghi đè APK cần được xác nhận riêng trước khi tôi thực hiện thay bạn. Trong manual testing do bạn tự thao tác, chỉ cài sau khi nhóm đồng ý APK sẽ ghi đè app đang có; ghi lại version/package đang có.

### Cấu hình cho A71 qua USB reverse

Debug network config hiện cho phép loopback/emulator; không mặc định dùng IP LAN. Khi backend chạy local và cổng 8080 được xác nhận còn trống trên thiết bị:

    & 'C:\Users\huy\AppData\Local\Android\Sdk\platform-tools\adb.exe' reverse tcp:8080 tcp:8080
    & 'C:\Users\huy\AppData\Local\Android\Sdk\platform-tools\adb.exe' reverse --list

Build debug trỏ về loopback:

    Set-Location 'D:\HCMUTE\LapTrinhDiDong\mobile-main\android-app'
    .\gradlew.bat assembleDebug -PAUTH_API_BASE_URL=http://127.0.0.1:8080

Kỳ vọng BUILD SUCCESSFUL và APK ở app/build/outputs/apk/debug/app-debug.apk. Chỉ sau khi quyết định cài/ghi đè:

    & 'C:\Users\huy\AppData\Local\Android\Sdk\platform-tools\adb.exe' install -r 'D:\HCMUTE\LapTrinhDiDong\mobile-main\android-app\app\build\outputs\apk\debug\app-debug.apk'

Mở app thủ công. Cấp quyền chỉ khi cần và bạn đồng ý.

**Rủi ro đã biết:** minSdk 24 nhưng lint báo API java.time yêu cầu 26. Ghi Android version/API từ Chặng 0; nếu Android 24/25, ưu tiên kiểm tra crash khi mở app và dừng nếu runtime lỗi. Build thành công không đồng nghĩa app chạy được.

## Chặng 3 — đăng ký, đăng nhập, phiên và hồ sơ

**Tiền điều kiện:** backend health xanh; có DB test và hai tài khoản thử đã được phép dùng. Tạo account mới là thao tác ghi; xin xác nhận trước.

1. Mục tiêu: kiểm tra validation, trạng thái đăng nhập, session restore và logout.
2. Mở app, chọn tiếng Việt nếu đang ở English. Mở Đăng ký, nhập dữ liệu test hợp lệ theo validator, submit một lần.
3. Kỳ vọng: account tạo một lần, app chuyển sang authenticated; backend có user row mới. Chụp màn hình nhưng che thông tin cá nhân.
4. Đăng xuất; nhập sai password một lần. Kỳ vọng: thông báo lỗi, không lộ stack trace, không tạo session.
5. Đăng nhập đúng. Đóng/mở app thủ công. Kỳ vọng: session restore theo thiết kế.
6. Đổi tên/avatar bằng ảnh test nếu có quyền và xác nhận upload; kiểm tra UI và aggregate row count, không xuất thông tin cá nhân.
7. Logout; với PC API client, chỉ trên account test, kiểm tra REST/WebSocket dùng session đã revoke bị từ chối. Không paste token.

Evidence: ảnh trạng thái thành công/lỗi, backend log đã redact, DB aggregate trước/sau. Bug nếu UI báo thành công nhưng API/DB không đổi, tạo duplicate, crash hoặc session vẫn hoạt động sau revoke.

## Chặng 4 — tìm kiếm, contact, số điện thoại và block

1. Mục tiêu: tìm username, gửi/nhận/accept/reject request, block và quyền riêng tư.
2. A71 đăng nhập User A. PC làm User B bằng account test được phép.
3. Tìm B theo username, gửi request. Ở PC B kiểm tra request, accept hoặc reject; quay về A và refresh.
4. Kỳ vọng state hai phía nhất quán, không tạo relationship duplicate; xác minh bằng API/aggregate count.
5. Tìm bằng số chỉ với account có số verified được provision hợp lệ. Source hiện không có onboarding/OTP để tạo trạng thái đó; người mới có thể không qua được. Ghi PARTIAL/FAIL, không tự sửa DB.
6. Block B từ A. Sau block, thử direct message chỉ khi test DB được phép. Theo contract backend phải từ chối; source audit cho thấy đường WS có thể không enforce block nên test có thể FAIL.
7. Evidence: screenshots hai phía, response đã bỏ authorization, aggregate count. Bug nếu blocked pair vẫn gửi được hoặc privacy setting không có tác dụng.

## Chặng 5 — chat 1:1 với một điện thoại và PC Client B

### Lưu ý về client B hiện có

docs/qa/client_b_sim.py đã được đọc nhưng không chạy. Script có thông tin đăng nhập demo hard-coded, mặc định gửi vào conversationId 1 và ghi message bền vững vào DB. Đây không phải client tương tác hai chiều đã được xác nhận. Không chạy trên DB hiện tại hoặc chia sẻ output nguyên bản.

Nếu người phụ trách cho phép test DB riêng: tạo bản sao local của harness, mở bản sao trong editor, thay thông tin đăng nhập demo và conversationId mặc định bằng account/conversation test đã được phép, không commit bản local, rồi đọc lại source để xác nhận action. Lệnh tạo bản sao và chạy là:

    Copy-Item docs/qa/client_b_sim.py docs/qa/client_b_sim.local.py
    python docs/qa/client_b_sim.local.py

Không chạy docs/qa/client_b_sim.py nguyên bản trên database hiện tại. Harness hiện tại chỉ phù hợp kiểm PC gửi một message khi được cấu hình. Để xác minh app gửi và PC nhận, cần listener/receiver PC chạy trước và giữ WebSocket mở. Nếu harness không có receive loop, đánh dấu chiều đó BLOCKED, không suy ra PASS từ ACK.

### Kiểm tra message

1. A71 User A mở direct conversation với B.
2. Nhập “QA text A to B 001”, bấm gửi một lần. Kỳ vọng bubble, ACK, PC B nhận một message; DB count tăng đúng một.
3. Từ PC B gửi “QA text B to A 001” bằng listener đã được kiểm tra. Kỳ vọng A71 nhận realtime.
4. Thử Unicode tiếng Việt, emoji, chuỗi dài hợp lý và khoảng trắng. Thử dedup clientMessageId chỉ trên DB test.
5. Disconnect/reconnect mạng theo cách thủ công; mở lại conversation. Kỳ vọng history REST và realtime không duplicate; ghi trạng thái offline/retry.
6. Kiểm receipts, reply, forward, edit/delete/recall, reaction, pin theo nút có UI. Với từng thao tác xác minh trạng thái bên nhận và server. Nếu UI không có thao tác, ghi NOT_TESTED.
7. DB chỉ đọc: so sánh COUNT(*) messages trước/sau, GROUP BY conversation_id; không SELECT body/text nếu không cần. Không gửi dữ liệu cá nhân.

## Chặng 6 — nhóm và quyền thành viên

1. Mục tiêu: tạo nhóm, add/remove member, role và membership authorization.
2. Tạo nhóm test trên A71 chỉ sau khi được phép ghi DB. Thêm PC B; dùng tên giả lập.
3. Gửi message A→B và B→A; kiểm tra nhận realtime ở cả hai client.
4. Thử add/remove hoặc đổi role theo UI. Kỳ vọng quyền đúng; người bị remove không nhận message mới và không gửi vào nhóm.
5. Với test client được phép, user không phải member truy cập group ID phải nhận FORBIDDEN.
6. Evidence: ảnh group settings, response status, aggregate conversation/member counts. Cleanup chỉ theo quy trình được duyệt, không tự DELETE.

## Chặng 7 — media tệp, ảnh, PDF, batch và download

1. Mục tiêu: SAF picker, metadata, progress/cancel/retry, validation, ACL và nhận message.
2. Chọn JPEG test nhỏ trong chat attachment. Theo dõi progress; kỳ vọng media message/thumbnail ở A71 và PC.
3. Thử PDF/TXT nếu UI hỗ trợ, mở preview/download ở recipient. Video chỉ thử trong MIME/size hiện hành.
4. Trên DB test được phép, dùng file rỗng, MIME/extension không khớp và file vượt giới hạn. Kỳ vọng validation error, không publish object; media_objects count không tăng.
5. Cancel/retry một file thử; kiểm tra không upload duplicate. Thử download bằng account ngoài conversation chỉ nếu test API được phép.
6. Evidence: loại/size file, progress screenshot, backend status và aggregate media_objects/messages count. Không mở file riêng tư.
7. Source upload đã nối nhưng chưa có live evidence; không đánh dấu pass trước khi recipient nhận và DB row tương ứng.

## Chặng 8 — voice message (audio do bạn chủ động thao tác)

1. Mục tiêu: microphone permission, record/cancel/preview/upload/queue/playback.
2. Chỉ bắt đầu nếu bạn muốn kiểm tra audio và đang ở môi trường yên tĩnh. Chỉ bạn chạm Record, Stop, Preview/Play và Send.
3. Trong chat, giữ nút voice theo UI. Cấp microphone chỉ khi Android hỏi và bạn đồng ý. Dừng recording; preview chỉ do bạn bật.
4. Gửi chỉ khi test DB được phép. Kỳ vọng voice attachment bên sender, PC nhận metadata/audio.
5. Thử cancel và từ chối mic ở ca riêng. Kỳ vọng file tạm được hủy, app báo lỗi quyền và không crash.
6. Không tự phát/điều chỉnh volume/khởi tạo call. Nếu không muốn audio, ghi BLOCKED/NOT_TESTED.
7. Evidence: ảnh trạng thái record/sent, duration/size đã redact, aggregate row count.

## Chặng 9 — call signaling/WebRTC (không thể hoàn tất với A71 đơn độc)

- Có thể kiểm UI/signaling invite, accept, decline/end/mute bằng PC nếu PC có WebRTC peer thật và account test. WebSocket harness chỉ có signaling không phải media peer.
- Ghi PC stack và ICE/TURN config. Không bắt đầu call nếu bạn chưa sẵn sàng kiểm audio/video.
- Chỉ VERIFIED_PASS hai chiều khi hai WebRTC peer thật cùng nhận media track thành công. Với một A71 và chưa xác nhận peer/TURN: BLOCKED.
- Group call cần peer/architecture được hỗ trợ; không suy ra từ màn hình join/leave.
- Kết thúc call thủ công, kiểm tra state ở hai client. Không tự bật camera/microphone hoặc gửi notification.

## Chặng 10 — ngôn ngữ, xoay màn hình, draft, background và offline

1. Đổi VI/EN trong Settings. Đi qua login, contacts, chat, media và settings; ghi chuỗi còn tiếng Việt khi chọn English.
2. Trong chat gõ draft chưa gửi, xoay A71 bằng tay. Kỳ vọng route/draft giữ nguyên. Lặp ở Contacts/Settings. Test hiện tại không khởi tạo Activity thật.
3. Đưa app ra background rồi foreground. Kiểm socket reconnect/session/UI. Không phát audio.
4. Tắt mạng tạm thời chỉ khi được phép thử; gửi một message test nếu DB đã cho phép. Kiểm pending/error/retry và duplicate; phục hồi mạng.
5. Force-stop/reopen chỉ khi hiểu session/data effect. Không clear storage.
6. Evidence: ảnh dọc/ngang, draft, language, logcat đã redact, message count trước/sau.

## Chặng 11 — log và chẩn đoán

- Logcat không xóa buffer. Lệnh:

    & 'C:\Users\huy\AppData\Local\Android\Sdk\platform-tools\adb.exe' logcat -v time | Select-String 'AndroidRuntime|FATAL EXCEPTION|ktor|WebSocket|SQLite'

  Dừng bằng Ctrl+C. Không gửi dòng có token, phone/email hoặc Authorization header.

- ADB state, reverse và package:

    & 'C:\Users\huy\AppData\Local\Android\Sdk\platform-tools\adb.exe' devices -l
    & 'C:\Users\huy\AppData\Local\Android\Sdk\platform-tools\adb.exe' reverse --list
    & 'C:\Users\huy\AppData\Local\Android\Sdk\platform-tools\adb.exe' shell dumpsys package vn.edu.hcmute.androidchat

- Backend: quan sát cửa sổ Gradle run; chỉ gửi stack/error đã redact. PostgreSQL:

    docker logs --tail 80 postgres-android-chat
    docker exec postgres-android-chat pg_isready

  Không dùng docker restart/stop hoặc đọc environment credentials trong audit.

- Gradle reports: Android XML ở android-app/app/build/test-results/testDebugUnitTest; lint text report dưới app/build/intermediates/lint_intermediate_text_report/debug/lintReportDebug; backend XML dưới backend/build/test-results/test.
- Debugger: breakpoint tại ViewModel action, repository return/error, WS parser/ACK. Không dừng thread lâu khi đang test; không inspect/copy token. So sánh expected/actual trước khi sửa source.

## Chặng 12 — regression, Git, ZIP và demo

1. Sau khi code thay đổi, chạy Android unit tests và backend suites an toàn; tránh DevServerTest nếu không có cleanup server rõ ràng. Đọc XML mới, phân biệt rerun với UP-TO-DATE.
2. Build APK đúng URL/variant. APK debug mặc định có thể trỏ emulator; A71 dùng USB reverse và loopback. Không đưa APK trong build output vô ý.
3. Xác minh repo canonical, branch, working tree, commit SHA và author thật; không copy .git từ checkout khác, không rewrite author.
4. Tạo staging package chứa .git của repo canonical, source, report, screenshot, APK. Loại build directories, node_modules, keystore. Dùng công cụ ZIP giữ thư mục ẩn .git; kiểm danh sách ZIP và mở thử artifact.
5. Thêm AI disclosure theo rubric. Không đưa secret, local.properties riêng tư, signing key hoặc test credentials.
6. Rehearsal demo: login, peer chat, media, rotation, report và Q&A; khai báo tính năng chưa chạy. Chỉ trình bày WebRTC media hai chiều khi có peer test thật.
7. Ghi từng ca trong MANUAL_TEST_RESULT_TEMPLATE.md. Không đánh dấu PASS khi chỉ xem source/ảnh lịch sử.

## Cách làm tương tác

Bây giờ chỉ làm Chặng 0. Gửi output ba lệnh ADB/API Android và mô tả trạng thái điện thoại. Tôi sẽ chẩn đoán trước khi hướng dẫn Chặng 1.


