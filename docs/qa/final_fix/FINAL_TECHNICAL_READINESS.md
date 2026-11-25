> **Cập nhật mới nhất 16/11/2026:** Port 55484 đã được duyệt và QA PostgreSQL chạy thành công. Migrations PASS;15 tables,33 indexes,15 FKs. 43 live API/WS checks +11 persistence/oversize checks PASS. READY FOR FULL MANUAL QA; chưa production/submission. Các dòng BLOCKED do Docker/port bên dưới là lịch sử và được thay thế bởi POSTGRESQL_INTEGRATION_RESULTS.md / LIVE_API_TEST_RESULTS.md / FINAL_RUBRIC_GAP_ANALYSIS.md. Không sửa production source trong lượt này.

# Đánh giá mức sẵn sàng kỹ thuật

Ngày đánh giá: 16/11/2026. Phạm vi căn cứ source snapshot, các XML/lint report được tạo trong lượt sửa và rubric chính thức ở [`docs/requirements/rubric_vn.pdf`](../../requirements/rubric_vn.pdf).

## Trạng thái

**NOT READY FOR FULL MANUAL QA; NOT READY FOR 60/60 OR SUBMISSION.**

Android/backend builds và toàn bộ automated suite hiện có đều xanh; Android lint zero errors. Tuy nhiên, full technical handoff theo Definition of Done chưa đạt vì cổng QA 55432 thuộc Windows excluded range; QA DB chưa khởi chạy, nên migrations/live API/persistence/security integration chưa chạy; backend health endpoint không hoạt động. OTP/SMS production chưa có; `.git`/bộ hồ sơ nhóm chưa hoàn chỉnh; WebRTC media hai chiều chưa thử với peer thứ hai. Thiết bị không được điều khiển trong phiên này theo yêu cầu chủ máy. Docker đã truy cập được, exact container/volume names không xung đột; yêu cầu dừng vì conflict cổng đã được tuân thủ.

## Rubric 60 điểm kỹ thuật — ước tính thận trọng

| Tiêu chí | Tối đa | Ước tính | Tin cậy | Căn cứ / giới hạn |
|---|---:|---:|---|---|
| Bài nộp | 5 | 2–3 | Thấp | Có APK debug, 66 screenshot, một DOCX AUTH, PPTX, README có AI disclosure. Snapshot thiếu `.git`, chưa thấy DOCX nhóm/ZIP đúng tên. |
| Chức năng cơ bản | 20 | 14–16 | Thấp–trung bình | Auth/session, direct/group, search/contacts/block source + tests. Backend chưa live/PostgreSQL; số điện thoại chỉ verified qua dev adapter cho tới khi có SMS thật. |
| Chức năng nâng cao | 15 | 9–11 | Thấp | Localization, media/voice/file/call source và test tồn tại; thiết bị/live API chưa xác minh; PDF/voice/media path end-to-end pending. |
| Chức năng sáng tạo | 5 | 0–1 | Thấp | Có call signaling/WebRTC client source, nhưng không có peer WebRTC thứ hai hay bằng chứng media hai chiều. |
| UI và unit-test quality | 15 | 11–13 | Trung bình | 133 Android + 72 backend tests pass; lint 0 errors; chưa có instrumentation/visual QA, 59 warnings/2 hints còn. |
| **Tổng kỹ thuật** | **60** | **36–44** | **Thấp–trung bình** | Khoảng ước tính, không phải điểm giảng viên hoặc cam kết đạt. |

Rubric được chấm/đọc từ file chính thức trên; điểm demo/vấn đáp 40 không được đánh giá trong task này. Không được ghi 60/60 là đã đạt.

## Điều kiện để nâng readiness

1. Người dùng chọn/cho phép host port loopback thay thế ngoài Windows excluded ranges; chạy lại collision check, tạo DB/container test cô lập; chạy migrations và repository integration/restart tests ở môi trường disposable.
2. Khởi chạy backend với cấu hình đã review; kiểm health/AUTH/CHAT/CONTACTS/MEDIA trên API live.
3. Tự chạy [MANUAL_QA_HANDOFF.md](MANUAL_QA_HANDOFF.md) trên Samsung Galaxy A71; lưu kết quả thật.
4. Chọn SMS provider production hoặc xác nhận OTP không thuộc phạm vi release.
5. Tích hợp source vào canonical Git bằng commit/PR thật; hoàn thiện DOCX/ZIP/screenshots/APK theo nhóm và rubric.
6. Dùng peer WebRTC engine thứ hai cho media audio/video hai chiều; signaling pass không thay thế kiểm chứng đó.

Build và evidence chi tiết trong [FULL_REGRESSION_RESULTS.md](FULL_REGRESSION_RESULTS.md), [POSTGRESQL_INTEGRATION_RESULTS.md](POSTGRESQL_INTEGRATION_RESULTS.md), [LIVE_API_TEST_RESULTS.md](LIVE_API_TEST_RESULTS.md), [SECURITY_INTEGRATION_RESULTS.md](SECURITY_INTEGRATION_RESULTS.md) và [REMAINING_RISKS.md](REMAINING_RISKS.md).
