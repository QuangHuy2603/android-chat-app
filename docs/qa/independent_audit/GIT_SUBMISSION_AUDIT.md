# Kiểm toán Git và khả năng nộp bài

## Kết luận

mobile-main hiện là snapshot source không có .git. Đây là blocker nộp bài nếu rubric yêu cầu lịch sử Git/đóng góp. Checkout android-chat-app là repository khác; không thể mặc định đó là lịch sử chính xác của mọi nội dung trong snapshot. Không tạo commit giả, không đổi author, không cherry-pick từ log không có object gốc.

## Bằng chứng kiểm tra

- mobile-main: Test-Path .git = False.
- Checkout sibling android-chat-app: branch hiện tại feature/media-foundation; working tree sạch tại thời điểm đọc. Có local main/feature/media-foundation và remote-tracking origin/main, origin/feature/auth, origin/feature/chat-realtime, origin/feature/media-foundation.
- Không fetch, checkout, commit hay đổi branch.
- Một commit hash được nhắc trong docs/contribution-log.md không có trong object store của checkout sibling; không đủ bằng chứng xác minh hash đó ở repository này.
- Checkout đang mở ban đầu là java-chat-app, khác với target mobile-main và có thay đổi người dùng chưa commit. Không sửa checkout đó.

## Đối chiếu file

Phép so sánh là path-level cho android-app/backend/docs, loại build, .gradle, reference-repos, .git, local.properties và google-services.json; không phải so sánh nội dung từng dòng hay lịch sử tác giả.

| Nguồn | Số path đã đếm | Chỉ có trong snapshot mobile-main | Chỉ có ở Git ref |
|---|---:|---:|---:|
| android-chat-app feature/media-foundation | 98 | 241 | 0 |
| android-chat-app main | 40 | 299 | 0 |
| origin/feature/auth | 114 | 233 | 8 |
| origin/feature/chat-realtime | 78 | 261 | 0 |

Snapshot có 339 path trong phạm vi so sánh. Counts bao gồm code, docs và ảnh. Vì vậy tuyên bố lịch sử “khoảng 110 file khác” không tái hiện bằng phương pháp path-count này. Đây không phải kết luận file 241 nào do ai viết; path-only không nhận diện rename, nội dung khác, hoặc file được tạo ở branch chưa fetch.

## Bằng chứng đóng góp

- Log hiện có nêu ba owner/module, nhưng tài liệu không thay thế commit thật.
- Checkout sibling có các commit tác giả khác nhau trên branch; chỉ chứng minh lịch sử của repository đó.
- Không có PR metadata trong snapshot. Không gán điểm cá nhân theo danh sách file tự khai.
- Không copy thư mục .git của android-chat-app vào mobile-main: commit tree có thể không khớp working tree và tạo cảm giác provenance sai.
- Không dùng git commit --author, filter-branch, rebase hay reset để “tái tạo” lịch sử.

## Quy trình nộp bài trung thực, không phá dữ liệu

1. Giữ nguyên snapshot mobile-main và checkout có Git. Tạo bản sao/branch làm việc riêng theo quy trình của nhóm; không ghi đè checkout người khác.
2. Xác định repository canonical do nhóm/giảng viên công nhận và xác nhận remote/branch/commit thật. Không tự đoán remote.
3. So sánh source hiện tại với từng commit/branch thật bằng diff, kiểm từng file và hỏi owner khi provenance chưa rõ. Giữ lại commit có tác giả thật; nếu nội dung snapshot chưa có commit gốc, nói rõ với giảng viên/nhóm thay vì tạo author giả.
4. Đưa thay đổi vào repository canonical bằng patch/commit mới bởi người thực hiện thực tế; nội dung commit mô tả rõ là tích hợp/khôi phục snapshot, không gán cho người khác.
5. Tạo báo cáo Word tổng hợp nhóm và bổ sung báo cáo kiểm thử, ảnh evidence mới. Khai báo AI theo rubric và quy định môn học.
6. Đóng gói đúng rubric: .git, source, report, screenshots, APK. Không đưa build, node_modules hoặc keystore vào ZIP. APK hiện tại nằm trong build output; cần build/copy bản được nhóm chấp thuận vào thư mục package riêng.
7. Mở ZIP cuối để kiểm tra đủ file; xác minh APK cài được trên thiết bị thật khi có sự cho phép; ghi checksum và commit SHA thật. Không đưa secret/config credential vào ZIP.

## Trạng thái tài sản nộp

- .git trong target: thiếu.
- APK debug: có ở android-app/app/build/outputs/apk/debug/app-debug.apk, 65,894,409 bytes.
- DOCX: một tài liệu AUTH; chưa thấy báo cáo hợp nhất ba người.
- Screenshots: 55 PNG trong docs theo kiểm kê (50 screenshots, 5 qa); một ảnh có tên/mô tả không khớp nội dung.
- ZIP cuối: chưa thấy trong snapshot.
- Repository canonical/provenance đầy đủ: chưa được xác nhận.

