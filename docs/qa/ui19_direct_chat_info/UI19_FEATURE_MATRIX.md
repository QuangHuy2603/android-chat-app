# UI19 — 40 test cases và mức kiểm chứng

Không gộp unit/API/render-only thành UI thật. Suite A71 cuối 10 instrumentation methods PASS; mỗi method bao phủ nhiều bước.

| Case | Yêu cầu | Kết quả / evidence |
|---|---|---|
| 1 | Topbar mở Direct Info | PASS A71 Ui19DirectInfoLiveTest; xem a71_final_suite.log và screenshots |
| 2 | Back về đúng room | PASS A71 Ui19DirectInfoLiveTest; xem a71_final_suite.log và screenshots |
| 3 | Pencil đúng hai mục | PASS A71 Ui19DirectInfoLiveTest; xem a71_final_suite.log và screenshots |
| 4 | Đổi alias Save/Cancel | PASS A71 Ui19DirectInfoLiveTest; xem a71_final_suite.log và screenshots |
| 5 | Wallpaper đúng scope | PASS A71 Ui19DirectInfoLiveTest; xem a71_final_suite.log và screenshots |
| 6 | Mở in-room search | PASS A71 Ui19DirectInfoLiveTest; xem a71_final_suite.log và screenshots |
| 7 | Kết quả search thuộc current conversation | PASS A71: đợi kết quả thật, assert content và conversation ID |
| 8 | Mute đúng bốn lựa chọn | PASS A71 Ui19DirectInfoLiveTest; xem a71_final_suite.log và screenshots |
| 9 | Mute persistence | PASS A71 Ui19DirectInfoLiveTest; xem a71_final_suite.log và screenshots |
| 10 | Mở gallery | PASS A71 Ui19DirectInfoLiveTest; xem a71_final_suite.log và screenshots |
| 11 | Ảnh render trong preview | PASS A71 Ui19DirectInfoLiveTest; xem a71_final_suite.log và screenshots |
| 12 | TXT/PDF render và Back | PASS A71: TXT/PDF có content node và screenshot render cuối |
| 13 | Unsupported-handler không crash | PARTIAL: handler/download error guard có source; chưa ép tình huống không có viewer ngoài trên A71 |
| 14 | Common groups số lượng thật | PASS A71 Ui19DirectInfoLiveTest; xem a71_final_suite.log và screenshots |
| 15 | Zero common groups ẩn hàng | PASS render-only trên A71: zero-common, Dark, font1.5; không giả là live API zero-group |
| 16 | Mở danh sách common groups | PASS A71 Ui19DirectInfoLiveTest; xem a71_final_suite.log và screenshots |
| 17 | Mở nhóm có thể thêm | PASS A71 Ui19DirectInfoLiveTest; xem a71_final_suite.log và screenshots |
| 18 | Không thêm trùng | PASS A71 Ui19DirectInfoLiveTest; xem a71_final_suite.log và screenshots |
| 19 | Thêm nhóm và cập nhật | PASS A71 Ui19DirectInfoLiveTest; xem a71_final_suite.log và screenshots |
| 20 | Notifications page | PASS A71 Ui19DirectInfoLiveTest; xem a71_final_suite.log và screenshots |
| 21 | Message OFF mở mute sheet | PASS A71 Ui19DirectInfoLiveTest; xem a71_final_suite.log và screenshots |
| 22 | Call OFF trực tiếp | PASS A71 Ui19DirectInfoLiveTest; xem a71_final_suite.log và screenshots |
| 23 | Hide ON yêu cầu password | PASS A71 Ui19DirectInfoLiveTest; xem a71_final_suite.log và screenshots |
| 24 | Password sai giữ OFF | PASS A71 Ui19DirectInfoLiveTest; xem a71_final_suite.log và screenshots |
| 25 | Password đúng bật hidden | PASS A71 Ui19DirectInfoLiveTest; xem a71_final_suite.log và screenshots |
| 26 | Hide OFF không password | PASS A71 Ui19DirectInfoLiveTest; xem a71_final_suite.log và screenshots |
| 27 | Mở block sheet | PASS A71 Ui19DirectInfoLiveTest; xem a71_final_suite.log và screenshots |
| 28 | Đúng hai kênh block | PASS A71 Ui19DirectInfoLiveTest; xem a71_final_suite.log và screenshots |
| 29 | Không có lựa chọn nhật ký | PASS A71 Ui19DirectInfoLiveTest; xem a71_final_suite.log và screenshots |
| 30 | Apply persist typed block | PASS A71 typed calls Apply/revert; hai kênh có unit/Backend + real PostgreSQL regression |
| 31 | Delete dialog | PASS A71 Ui19DirectInfoLiveTest; xem a71_final_suite.log và screenshots |
| 32 | Cancel không xóa | PASS A71 Ui19DirectInfoLiveTest; xem a71_final_suite.log và screenshots |
| 33 | Confirm xóa đúng local conversation | PASS A71 Ui19DirectInfoLiveTest; xem a71_final_suite.log và screenshots |
| 34 | Direct/group messaging | PASS live WebSocket hai tài khoản: direct A→B, group hai chiều; reverse direct tôn trọng privacy |
| 35 | Direct topbar regression | PASS A71 UI18 regression |
| 36 | Group không ảnh hưởng | PASS A71 UI18 navigation + render và WS group |
| 37 | Account isolation | PASS unit/store namespaces + A71 owner isolation; logout/account-switch UI toàn bộ không chạy lại |
| 38 | Light/Dark/System | PASS A71 Light/Dark/System và isolated large-font render |
| 39 | Build | PASS final assembleDebug + test APK |
| 40 | Lint 0 errors | PASS final lintDebug: 0 errors (82 warnings, 4 hints) |

## Bổ sung ngoài 40 bước

- Ẩn: back về Chat List không thấy alias; tìm tên trong Unified Search → mở lại → OFF không password.
- Xóa local: back Chat List không còn row; query tên/alias → mở lại, deleted=false và lịch sử server giữ nguyên.
- Xóa alias sau mở lại từ search: trở về đúng tên gốc, không đổi peer profile.
- PNG/PDF/TXT recipient download SHA256, outsider/unauth denied và password recheck không tạo sessions: live_api_verification.json.
- Link hiện đúng gallery và code ACTION_VIEW; browser success chưa kiểm chứng. Voice/video và system SAF upload không nằm trong PASS gallery này.
