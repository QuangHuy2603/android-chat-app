# Phase 7 — Fix report

Ngày: 16/11/2026 (Asia/Saigon). Workspace mobile-main. Thiết bị thật Samsung A71 SM-A715F/API 30, QA Ktor18080/PostgreSQL55484.

## DEV-04: FIXED / VERIFIED

Root cause: DIRECT lưu conversations.name=NULL; repository trả c.name nguyên trạng; client dùng fallback Chat #id. Sửa projection trong PostgresChatRepository.fetchConversationSummaries: DIRECT lấy display_name của peer ACTIVE và active membership, loại user hiện tại; GROUP giữ c.name. Không thay schema hoặc thêm trường API bắt buộc. Truy vấn chỉ trả conversation mà viewer là active member. Peer DELETED/không hợp lệ trả name NULL, giữ fallback tương thích.

Đã xác minh hai góc nhìn A/B, rename peer, group name, outsider không thấy direct và peer DELETED bằng regression chạy repository PostgreSQL thật. Live QA API direct6 trả QA PC Peer, group7 giữ QA6B-Managed-Group. A71 chat list và room cùng hiển thị QA PC Peer. Evidence: evidence/fixed-live-titles.json, screenshots/direct_group_titles.png và direct_room_title.png.

## Source/test files thay đổi

- backend/src/main/kotlin/vn/edu/hcmute/androidchat/backend/chat/ChatRepository.kt — production fix duy nhất.
- backend/build.gradle.kts — explicit integrationTest source set/task, không skip khi thiếu QA config.
- backend/src/integrationTest/kotlin/vn/edu/hcmute/androidchat/backend/PostgresConversationTitleTest.kt — real DB regression, guard chỉ cho exact QA JDBC URL.
- android-app/app/src/test/java/vn/edu/hcmute/androidchat/feature/chat/ChatRestParserTest.kt — ba tests tên direct, fallback peer unavailable, group title.
- android-app/app/src/androidTest/java/vn/edu/hcmute/androidchat/Phase7LongMessageDeviceTest.kt — nhập/read-back/gửi tin dài qua Compose semantics trên app thật.
- docs/api-contract.md, README.md — ghi semantics của name API và AI disclosure.
- QA scripts/reports/evidence trong thư mục này. Android production source không cần đổi vì parser đã dùng name đúng.

## Tin dài: VERIFIED

Instrumentation nhập và read-back 2.071 ký tự, Send qua UI, kiểm composer trống, cuộn LazyColumn tới bubble và assert bubble. PC nhận event WebSocket đầy đủ; SHA256 khớp PostgreSQL. Evidence long-instrumentation.txt, long-message-pc.json và long-message-db.json. Test cuối OK(1 test). Lượt đầu timeout ở assertion bubble ngoài vùng LazyColumn dù DB đã nhận đủ 2.057 ký tự; đã sửa harness để cuộn đúng, không bỏ assertion input/send. Dữ liệu synthetic của các lượt thử được giữ trong QA DB, không coi các lần chạy lại là duplicate-send bug.

## Giới hạn

DEV-03 là permission denial của system DocumentsUI. Người dùng đã duyệt rollback bản cập nhật;factory đã khôi phục nhưng grant vẫn thiếu và picker crash. Đã reboot theo phê duyệt và thử lại nhưng crash vẫn tái hiện;không tự sửa permission nhạy cảm. Media E2E vẫn BLOCKED ở chọn file. Không claim voice/WebRTC/media PASS từ API-only. Không đổi Git history hoặc container/volume/database nhóm.
