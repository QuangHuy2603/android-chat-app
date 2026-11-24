# Danh sách lỗi và rủi ro độc lập

**Phạm vi:** source/configuration và bằng chứng sẵn có; không chạy API thật, không dùng thiết bị. “Đã xác nhận” có thể là xác nhận source, không đồng nghĩa tái hiện runtime.

## Lỗi mới và còn ảnh hưởng

| ID | Mức | Trạng thái | Vấn đề / ảnh hưởng | Bằng chứng và giới hạn |
|---|---|---|---|---|
| IND-01 | HIGH | VERIFIED_FAIL (source audit) | Đường gửi direct message kiểm tra thành viên hội thoại nhưng không kiểm tra cặp bị chặn. Người bị chặn có thể tiếp tục gửi nếu còn thành viên. | backend/src/main/kotlin/vn/edu/hcmute/androidchat/backend/chat/ChatWebSocketRoutes.kt; backend/src/main/kotlin/vn/edu/hcmute/androidchat/backend/chat/ChatRepository.kt; docs/api-contract.md. Chưa tái hiện API vì backend không chạy. |
| IND-02 | HIGH | VERIFIED_FAIL (source audit) | Có tìm kiếm số điện thoại và cờ discoverable nhưng register/profile không có luồng nhập và xác minh số; endpoint bật discoverable yêu cầu số verified. Người mới không có đường hợp lệ dùng tính năng. | backend/src/main/kotlin/vn/edu/hcmute/androidchat/backend/auth/AuthRoutes.kt; backend/src/main/kotlin/vn/edu/hcmute/androidchat/backend/auth/AuthService.kt; Android feature/auth sources. Chưa có OTP/provider. |
| IND-03 | HIGH | PARTIAL | minSdk 24 trong khi lint phát hiện java.time cần API 26; chưa thấy desugaring. Có thể lỗi trên Android 7.x. | android-app/app/build/intermediates/lint_intermediate_text_report/debug/lintReportDebug/lint-results-debug.txt; android-app/app/src/main/java/vn/edu/hcmute/androidchat/feature/auth/data/AuthHttpApi.kt; android-app/app/src/main/java/vn/edu/hcmute/androidchat/feature/chat/ui/ChatTimeFormatter.kt; android-app/app/src/main/java/vn/edu/hcmute/androidchat/feature/chat/data/ChatRealtimeParser.kt. Cần thiết bị API24/25 để xác nhận runtime. |
| IND-04 | MEDIUM | PARTIAL | Reconnect WebSocket có thể gửi lastAccessToken đã lưu dù session manager có khả năng refresh token hết hạn. Reconnect sau expiry có thể bị 401 và realtime ngừng. | android-app/app/src/main/java/vn/edu/hcmute/androidchat/feature/chat/data/OkHttpChatWebSocketClient.kt; android-app/app/src/main/java/vn/edu/hcmute/androidchat/feature/auth/session/AuthSessionManager.kt. Chưa đo trên mạng/thời gian thật. |
| IND-05 | MEDIUM | PARTIAL | maxFrameSize = Long.MAX_VALUE, không có giới hạn frame hữu ích ở server; có thể tăng rủi ro bộ nhớ/DoS. | backend/src/main/kotlin/vn/edu/hcmute/androidchat/backend/Application.kt. Chưa benchmark/fuzz. |
| IND-06 | MEDIUM | PARTIAL | tokenAccessor gọi runBlocking trong MainActivity để đọc token; nếu chờ I/O/lock có thể chặn UI hoặc ANR. | android-app/app/src/main/java/vn/edu/hcmute/androidchat/MainActivity.kt; chưa đo ANR runtime. |
| IND-07 | MEDIUM | VERIFIED_FAIL | Một số thông báo UI hard-code tiếng Việt nên không đổi theo lựa chọn English. | android-app/app/src/main/java/vn/edu/hcmute/androidchat/MainActivity.kt; android-app/app/src/main/res/values/strings.xml; android-app/app/src/main/res/values-vi/strings.xml; lint báo thiếu bản dịch. |
| IND-08 | MEDIUM | VERIFIED_FAIL (docs) | README hướng dẫn migration đến V004, còn source có V005 và V006; người dựng DB mới có thể thiếu schema media/push/calls. | README.md; backend/migrations/V001–V006. |
| IND-09 | MEDIUM | PARTIAL | Database/cache có thể được Android backup vì allowBackup và rules không loại trừ rõ ràng; cần xác minh backup/restore thực tế trước khi kết luận phạm vi privacy. | android-app/app/src/main/AndroidManifest.xml; android-app/app/src/main/res/xml/backup_rules.xml; android-app/app/src/main/res/xml/data_extraction_rules.xml; android-app/app/src/main/java/vn/edu/hcmute/androidchat/feature/chat/data/ChatLocalCache.kt. Chưa kiểm tra backup thiết bị. |
| IND-10 | MEDIUM | PARTIAL | Cấu hình dev có khóa JWT dự phòng; nếu deploy quên đặt APP_ENV khác dev, môi trường production có thể dùng khóa không phù hợp. | backend/src/main/kotlin/vn/edu/hcmute/androidchat/backend/common/AppConfig.kt; backend/src/main/kotlin/vn/edu/hcmute/androidchat/backend/Application.kt. Giá trị khóa đã được cố ý lược khỏi báo cáo. |

## BUG-01–BUG-13 trong báo cáo lịch sử

| ID | Đánh giá độc lập | Giải thích |
|---|---|---|
| BUG-01 | VERIFIED_FAIL | mobile-main không có .git; git status tại snapshot không thể dùng để theo dõi nộp bài. |
| BUG-02 | PARTIAL | Debug cleartext giới hạn loopback/emulator. USB reverse hợp lý theo source nhưng mapping ADB chưa kiểm tra do không có máy; IP LAN chưa thử. |
| BUG-03 | PARTIAL | Source AUTH xử lý DB unavailable; PostgreSQL hiện up nhưng backend tắt nên endpoint sống chưa kiểm tra được. |
| BUG-04 | VERIFIED_FAIL | docs/qa có một DOCX AUTH; không thấy DOCX hợp nhất cả nhóm trong snapshot. |
| BUG-05 | VERIFIED_FAIL | Chuỗi hard-code tiếng Việt còn trong MainActivity. |
| BUG-06 | VERIFIED_FAIL (source) | runBlocking còn trong tokenAccessor; runtime lag chưa tái hiện. |
| BUG-07 | NOT_TESTED | Không xác nhận Preview fail do isIncludeAndroidResources=false; cấu hình đó tự nó chưa chứng minh nguyên nhân. |
| BUG-08 | PARTIAL | Lint/build ghi nhận API deprecated như lifecycle owner/icons/Firebase; chủ yếu là rủi ro bảo trì. |
| BUG-09 | NOT_TESTED | Samsung Pass/Laban Key là báo cáo lịch sử; không có A71 để tái hiện. |
| BUG-10 | PARTIAL | Snapshot thiếu Git là thật; số 110 không tái hiện bằng path count. Không gán tác giả file snapshot chỉ từ tài liệu. |
| BUG-11 | PARTIAL | Database hiện up và có 15 bảng; migration history không có ledger, backend chưa chạy nên “khắc phục hoàn toàn” là kết luận quá mạnh. |
| BUG-12 | PARTIAL | rememberSaveable activeSessionId có trong MainActivity và có 5 test; test dựng NavStateController riêng, không khởi tạo Activity/Compose thật. Không có thiết bị để xác minh. |
| BUG-13 | DISPROVED trong cấu hình DB/session validation | Logout thu hồi session/refresh hash; middleware REST và kiểm tra WS xác minh session còn hiệu lực khi DB/auth session validation bật. Chưa kiểm API sống. |

## Media, call và ảnh

- Media picker, HttpMediaUploadService, StreamMediaRepository, view model và callback chat được nối trong source. Backend upload có kiểm MIME/signature/size/ACL. Trạng thái phù hợp là AUTOMATED_ONLY_PASS/PARTIAL: có wiring/test cục bộ nhưng không có server sống/PostgreSQL/điện thoại.
- Voice recorder/playback có adapter Android và luồng upload/queue. Chưa ghi âm/phát thử; thao tác audio cần do người dùng chủ động.
- Có WebRTC PeerConnection và signaling. Chưa xác minh TURN; test tập trung state/signaling; chưa có peer thứ hai. Media hai chiều: BLOCKED.
- Screenshot docs/qa/chat_two_way.xml và ảnh lịch sử không chứng minh transport hiện chạy. docs/screenshots/12_chat_room_1to1.png thực ra là màn tìm kiếm/liên hệ.

## Mức độ và giới hạn

HIGH là lỗi chặn quyền chat, thiếu đường xác minh số và tương thích API24 chưa xử lý. MEDIUM là reconnect token, frame không giới hạn, runBlocking, localization, migration docs; backup và secret config cần xác minh thêm. Chưa tạo test khai thác, chỉnh mã hay sửa DB.



