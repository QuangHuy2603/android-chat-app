# Phase 7 — Media E2E

## Trạng thái: BLOCKED — FACTORY PICKER RESTORED, SYSTEM PERMISSION STILL DENIED

Đã xác định nguyên nhân trực tiếp của việc không có storage roots: process com.google.android.documentsui bị SecurityException khi mở com.android.externalstorage.ExternalStorageProvider. Log ghi Failed to load some roots. Active DocumentsUI version16, minSdk30/targetSdk36, là updated system app; requested MANAGE_DOCUMENTS nhưng danh sách granted install permissions không có quyền này. Hidden factory aml_doc_302000000 có grant trong dump trước rollback; sau khi trở thành bản active, grant vẫn thiếu. Đây là denial ở system picker/provider, không phải HTTP upload failure.

Evidence: evidence/documentsui-permission-errors.txt và documentsui-grants.txt. Việc vì sao grant bị mất sau update chưa được thay đổi/khắc phục; không gán lỗi cho Android Chat.

## Intent và đường chọn file

App dùng ActivityResultContracts.OpenDocument cho PDF/TXT, categories/flags do contract Android cung cấp. Actual intent được quan sát: ACTION_OPEN_DOCUMENT, type */*, DocumentsUI PickActivity, có MIME extras. Source truyền application/pdf và text/plain. Ảnh/video dùng PickVisualMedia; avatar dùng GetContent. Các đường này đã được quan sát ở Phase6B; đổi sang GET_CONTENT cho avatar vẫn đi photo picker. Không có nguồn Downloads trong toolbar/overflow của DocumentsUI hiện tại, người dùng cũng tự thử không thấy fixture.

ADB query storage roots bằng shell bị Android từ chối là boundary bình thường, không được dùng để bypass. Phase7 lấy log từ PID picker thật mới xác nhận chính picker bị denial. Không cấp broad storage hoặc grant signature permission để vượt SAF.

## Fixture thực tế

Thư mục device mới: /sdcard/Download/AndroidChat_QA_Phase7_20261116. PNG/JPEG 960x640 có hình/grid/text QA; ảnh đã verify bằng PIL. PNG12.604 bytes, JPEG46.268 bytes; TXT2.220 bytes; PDF một trang704 bytes, xref hợp lệ. Các fixture chỉ chứa nội dung tổng hợp. evidence/fixture-hashes.json và device-fixture-hashes.txt lưu SHA256. Thư mục cũ không bị ghi đè; không mở file cá nhân.

## Matrix media

| Case | Expected | Actual | Status |
|---|---|---|---|
| JPEG/PNG | UI select→upload→DB/storage→message→PC→download/hash | Không chọn được file qua picker hiện tại | BLOCKED |
| PDF/TXT | UI select/upload/send/download;hash khớp | Fixtures sẵn sàng, chưa qua select | BLOCKED |
| Video nhỏ | Chọn MP4 hợp lệ, không tự phát âm thanh | Chưa chạy; chưa có fixture video mới vì picker bị chặn | BLOCKED |
| Metadata/PC recipient/ACL | Kiểm sau Android upload thành công | Không thay bằng PC API upload | BLOCKED |
| Invalid/oversized/upload cancel/retry/batch | UI validation và error/recovery | Phụ thuộc chọn file, chưa thực hiện | BLOCKED |
| Cancel picker | Trở app, không upload | Phase6B đã PASS; không lặp không cần thiết | PREVIOUS DEVICE PASS |

## Rollback và reboot đã được phê duyệt, thực hiện

Người dùng đã phê duyệt khôi phục DocumentsUI factory. Đã chạy đúng `adb shell pm uninstall-system-updates com.google.android.documentsui` (không bỏ tên package); kết quả Success. Package hiện ở /system/priv-app/DocumentsUIGoogle,version aml_doc_302000000. Không gỡ Android Chat hoặc tác động file cá nhân.

Sau rollback,grant MANAGE_DOCUMENTS vẫn thiếu. Bản factory crash AsyncTask khi query ExternalStorageProvider với cùng SecurityException; evidence/factory-documentsui-crash.txt. Quyền trên thiết bị có protection signature|documenter,không phải runtime permission có thể xin cho Android Chat. Người dùng đã phê duyệt Agent reboot A71;đã reboot đúng serial,người dùng tự mở khóa. Sau boot,mapping18080 được khôi phục. Reopen picker vẫn crash cùng SecurityException lúc21:40:49;grant vẫn thiếu. Evidence after-reboot-picker-crash.txt. Reboot đã được kiểm thực tế và không khắc phục permission state. Không tự grant quyền nhạy cảm hoặc đổi roles.

Media UI vẫn chưa đi qua file selection. Khi system picker truy cập roots được,mới tiếp tục toàn bộ chain;không ghi PASS trước đó.

## Kết luận sau hai thao tác được duyệt

Factory rollback SUCCESS và reboot SUCCESS,nhưng DocumentsUI/provider vẫn bị chặn. Không thể xin MANAGE_DOCUMENTS bằng runtime permission trong Android Chat vì protection signature|documenter. Chưa thực hiện grant/role/root hoặc reset. Cần xử lý cấu hình/quyền hệ thống của thiết bị bằng quy trình được chủ máy/admin duyệt trước khi chạy media. Không sửa Android picker contract đang hợp lệ để che lỗi hệ thống.
