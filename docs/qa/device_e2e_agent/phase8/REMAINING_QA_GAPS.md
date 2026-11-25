# Phase 8 — Remaining QA gaps

## Phân biệt kết quả

| Hạng mục | Kết luận |
|---|---|
| System DocumentsUI picker | **FAIL** — caller QA độc lập và Android Chat gặp cùng provider permission denial |
| Nguyên nhân trực tiếp | Xác nhận denial mở ExternalStorageProvider; nguyên nhân sâu của documenter/grant chưa xác định |
| Provider phục vụ app hệ thống hợp lệ | **NOT VERIFIED** — component enabled/registered nhưng chưa có positive control root query có quyền |
| Media repository/device integration | **DEVICE_INTEGRATION_PASS** — JPEG/PNG/PDF/TXT, ContentResolver/production repositories trên A71, PostgreSQL/storage/message/PC/hash/ACL |
| Full UI media E2E | **BLOCKED** — test URI không thay thế picker và UI upload/send |
| DEV-04 | Giữ FIXED/VERIFIED từ Phase 7; không sửa production code trong Phase 8 |
| Sẵn sàng nộp bài/60 trên 60 | **CHƯA ĐỦ BẰNG CHỨNG**; không cộng hoàn thành UI multimedia chỉ vì instrumentation PASS |

## Cần tiếp tục

- Chính chủ quyết định hướng xử lý hệ thống, xem SYSTEM_RECOVERY_OPTIONS.md. Chưa có phương án sửa cụ thể được chứng minh; không tự thao tác thêm đặc quyền hoặc reset.
- Sau khi SAF hoạt động: full UI JPEG/PNG/PDF/TXT, video nhỏ hợp lệ, preview/download/open, cancel/retry, invalid/oversized, batch nếu UI hỗ trợ và mất mạng; kiểm hash/recipient từ luồng UI thật.
- Persistence sau restart cho media mới chưa được kiểm ở lượt này; không thay thế bằng persistence text/API cũ.
- Voice vẫn cần manual audio test; WebRTC cần peer/permission riêng. Không bật mic/camera/call trong Phase 8.
- Các gap font/accessibility, monitoring DEV-01, bộ hồ sơ Git/DOCX/ZIP/demo còn theo Phase 7. Không đánh giá DEV-02 là accessibility bug từ bounds UIAutomator.

## Bàn giao môi trường và rủi ro

QA Backend 18080 và PostgreSQL 55484 được giữ; reverse tcp:18080 hoạt động. Font 0.8, accelerometer_rotation 0, user_rotation 0 không đổi. Test APK được cập nhật bằng install-r; Android Chat không uninstall/clear data. Provider chỉ trong test APK, URI grant tạm được cleanup. Không sửa container/volume/database nhóm hoặc lịch sử Git; không dùng emulator, dữ liệu cá nhân, audio/micro/call.

Chỉ test source/assets và tài liệu được thêm. Rubric media đã có bằng chứng integration thiết bị thật mạnh hơn Phase 7 nhưng vẫn thiếu đường chọn/gửi qua UI và một số media cases. Chưa thể bảo đảm điểm kỹ thuật tối đa hoặc tuyên bố full manual QA hoàn tất.
