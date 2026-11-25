# Đánh giá rubric độc lập

Nguồn chính thức: docs/requirements/rubric_vn.pdf. Ước tính kỹ thuật bảo thủ, không phải điểm giảng viên. Không chấm 40 điểm trình bày khi chưa dự buổi demo/Q&A.

| Tiêu chí | Tối đa | Ước tính | Confidence | Căn cứ |
|---|---:|---:|---|---|
| Bài nộp | 5 | 2 | Cao | Có source, docs, ảnh và APK debug; snapshot thiếu .git, thiếu ZIP cuối/DOCX hợp nhất; APK đang ở build output. |
| Chức năng cơ bản | 20 | 9 | Trung bình-thấp | Auth, contacts, chat, groups, backend/DB source và tests có; phone verification thiếu, block không ngăn WS direct-message, chưa live integration. |
| Chức năng nâng cao | 15 | 7 | Thấp | Media/voice/call/location/push source từng phần; không live verify; FCM boundary chưa hoàn tất; WebRTC hai chiều BLOCKED. |
| Sáng tạo | 5 | 1 | Thấp | Có sticker/location/wallpaper/call POC nhưng chưa xác minh demo hoặc mức hoàn thiện. |
| Chất lượng UI và unit tests | 15 | 7 | Trung bình | Compose UI, 124 unit tests pass; lint lỗi; không có UI/instrumentation run; một ảnh tên sai; localization chưa đầy đủ. |
| **Tổng kỹ thuật ước tính** | **60** | **26** | Thấp-trung bình | Điểm tham khảo; cần đối chiếu với giảng viên và rubric chi tiết. |
| Trình bày, demo và hỏi đáp | 40 | **CHƯA CHẤM** | — | Chỉ đánh giá sau buổi trình bày thực tế. |
| **Tổng chính thức** | **100** | **CHƯA CHẤM** | — | Không cộng mặc định điểm chưa đánh giá. |

## Bằng chứng theo tiêu chí

### Bài nộp — 2/5
Có source Android/backend, tài liệu, 55 PNG trong docs (50 screenshots + 5 qa), một DOCX AUTH và APK debug tại android-app/app/build/outputs/apk/debug/app-debug.apk. Snapshot không có .git. Không thấy ZIP nộp hoặc DOCX tổng hợp ba thành viên. Rubric yêu cầu Git/source, báo cáo, screenshots và APK; build bị loại khỏi ZIP nên cần đặt APK vào thư mục đóng gói được quy định. Không sửa lịch sử để tăng điểm.

### Chức năng cơ bản — 9/20
Source có auth, contacts, chat, nhóm, session, receipts và schema. Có test Android/backend tự động. Điểm bị giới hạn vì backend không chạy, không có thiết bị, không có DB integration, không có luồng phone verification và block không thi hành ở đường nhắn trực tiếp.

### Chức năng nâng cao — 7/15
Có UI/source cho tệp, media, voice, sticker, location, calls và push boundary. Upload source nối từ UI tới HTTP service và chat queue; server tests dùng host/test storage, không phải server sống/Postgres/điện thoại. Call chưa đạt tiêu chí hai chiều WebRTC; group calls, TURN/FCM và thiết bị chưa xác minh.

### Sáng tạo — 1/5
Có ý tưởng/source, chưa đủ bằng chứng chạy để đánh giá độ ổn định, tác động hay hoàn thiện. Điểm là ước tính bảo thủ, không dự đoán điểm giảng viên.

### UI và tests — 7/15
124 unit tests đạt trong lần chạy mới. Không chạy instrumentation/UI test. Lint task thất bại (39 lỗi, 61 cảnh báo, 2 hint); UI chưa quan sát trực tiếp trên A71; localization và screenshot mapping có vấn đề. Test pass không phải coverage.

### Trình bày/demo/Q&A — chưa chấm
Chỉ chấm sau buổi thật. Hai chiều WebRTC phải ghi BLOCKED cho đến khi peer WebRTC thứ hai tham gia thành công.

## Điều kiện đánh giá lại

1. Có repository nộp chứa lịch sử Git thật và giải thích provenance của file.
2. Tạo ZIP đúng danh sách rubric, mở thử ZIP và xác minh APK/report/screenshot.
3. Khắc phục hoặc giải thích lint API24/java.time, block bypass và phone verification.
4. Chạy backend với DB test cô lập, xác minh health/auth/chat/media mà không phá dữ liệu hiện có.
5. Manual QA trên A71, ghi outcome thực tế; kiểm tra WebRTC với peer thứ hai.
6. Đánh giá presentation/Q&A chỉ sau buổi trình bày.
