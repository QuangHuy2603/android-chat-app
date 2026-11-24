# Phase 8 — Media device integration

## Kết quả

**DEVICE_INTEGRATION_PASS cho JPEG, PNG, PDF và TXT trên A71 thật.**

**PICKER_UI_E2E_BLOCKED.** Test cung cấp URI trực tiếp bằng provider QA; không thao tác chọn file qua picker, không bấm upload/send trong UI và không gọi đây là full UI E2E.

Chuỗi đã chạy: test provider riêng → URI grant read cụ thể → Android ContentResolver → production AndroidMediaSource/StreamMediaRepository/HttpMediaUploadService → HTTP QA 18080 → PostgreSQL QA 55484 và storage → production Android WebSocket transport gửi attachment message → PC peer nhận WebSocket → Android và PC download qua API → SHA256.

## Thiết kế an toàn

Chỉ thêm source/manifest/assets trong `android-app/app/src/androidTest/`; không đổi production/debug/release picker hoặc backend. Provider nằm trong APK `vn.edu.hcmute.androidchat.test`, `exported=false`, grantUriPermissions bật. Allowlist đúng bốn URI `/fixture/<filename>`; không prefix/tree grant, không write, không filesystem path từ URI, không external storage permission. Các file là fixture tổng hợp Phase 7 đã kiểm tra ảnh/PDF/hash, được đóng gói trong test APK.

Activity riêng của provider-owner cấp read cho đúng package Android Chat. Instrumentation startup sẽ force-stop target và làm mất grant cũ, nên xin bốn grant sau startup. Test guard user 0, tài khoản synthetic id 11/email `@example.invalid`, conversation 6 có peer 9 tên QA PC Peer trước upload. Token lấy qua AUTH Keystore store và session manager production, không ghi ra source/log/report. Cleanup thu hồi cả bốn URI. `dumpsys activity permissions` cuối không còn authority fixture; log cleanup được lưu. Test URI ngoài allowlist bị SecurityException. Không cấp quyền storage rộng hoặc impersonate system picker.

## Bằng chứng bốn định dạng

| Fixture | MIME | Bytes | Message QA | Kết quả |
|---|---|---:|---:|---|
| QA7_test_image.jpg | image/jpeg | 46.268 | 82 | DEVICE_INTEGRATION_PASS |
| QA7_test_image.png | image/png | 12.604 | 83 | DEVICE_INTEGRATION_PASS |
| QA7_test_document.pdf | application/pdf | 704 | 84 | DEVICE_INTEGRATION_PASS |
| QA7_test_document.txt | text/plain | 2.220 | 85 | DEVICE_INTEGRATION_PASS |

Mỗi case xác minh tên/MIME/size từ ContentResolver; progress bắt đầu 0, tăng đơn điệu và kết thúc bằng đúng số byte; repository upload trả metadata hợp lệ; production WS nhận ACK ACCEPTED. PC peer user 9 nhận message id/mediaRef đúng, metadata và download 200. User 10 ngoài direct chat nhận download 404; anonymous nhận 401.

PostgreSQL có đủ bốn `media_objects` owner 11/conversation 6/upload_state READY và bốn `messages` sender 11/media_ref đúng, IMAGE cho JPEG/PNG và FILE cho PDF/TXT. SHA256 fixture = download trên A71 = download PC = storage file. Không dùng In-Memory thay PostgreSQL.

Evidence:

- `evidence/device-instrumentation.txt`: OK (1 test), bốn record không chứa credentials.
- `evidence/media-results.json`: metadata, download hash, PC reception, ACL của từng file.
- `evidence/pc-ws-events.json`: bốn message.created thật.
- `evidence/postgres-storage.json`: DB rows, metadata và hash storage, `verified=true` cả bốn.
- `evidence/room-visible-labels.json`, `qa-media-room.png`: đã mở đúng hội thoại QA và cuộn đến bốn attachment trên UI thật. JPEG/PNG render thumbnail, PDF/TXT có tên và dung lượng. Không mở viewer và không dùng ảnh này làm bằng chứng picker hoặc UI upload/send.

## Source và replay

- `androidTest/AndroidManifest.xml`: provider và Activity chỉ ở APK test.
- `androidTest/java/vn/edu/hcmute/androidchat/qa/Phase8FixtureProvider.java`: nguồn URI tổng hợp/read-only.
- `.../Phase8QaActivity.java`: caller picker độc lập, grant/cleanup đúng URI.
- `.../Phase8MediaDeviceTest.kt`: bài integration dùng production classes.
- `androidTest/assets/phase8/`: bốn fixture tổng hợp.
- `phase8/diagnose.py`, `run_media.py`: diagnostics chỉ đọc và PC receiver/ACL verifier; private continuation state vẫn ngoài repository.

Từ `android-app`: `gradlew.bat assembleDebugAndroidTest -PAUTH_API_BASE_URL=http://127.0.0.1:18080`. Cài cập nhật riêng test APK bằng `adb install -r`; giữ reverse tcp:18080. Từ workspace root chạy `python docs/qa/device_e2e_agent/phase8/run_media.py` chỉ khi đúng môi trường/tài khoản QA. Replay tạo thêm media/message QA, không xóa lượt trước. Sau replay chạy `python docs/qa/device_e2e_agent/phase8/verify_postgres.py` để đối chiếu DB/storage chỉ đọc.

## Regression và harness failures

Test APK build PASS. MediaFoundationTest 11 + BatchMediaViewModelTest 3 = **14 tests PASS**, 0 fail/error/skip. `lintDebug`: **0 errors, 59 warnings, 2 hints**, không suppress. Evidence `related-regression.txt`, `regression.json`, `test-apk-build.txt`. Backend/production source không đổi nên không chạy lại full backend/Android regression Phase 7.

Harness ban đầu gặp copy fixture sai working directory, caller Kotlin độc lập thiếu Kotlin runtime và grant bị xóa lúc instrumentation startup. Đã sửa harness: đúng assets path, Activity/Provider Java thuần, cấp grant sau startup. Không quy các lỗi này cho production upload, không bỏ assertion để đổi kết quả. Lượt cuối instrumentation OK (1 test), PC/ACL PASS 4/4; DB/storage verifier PASS 4/4.

## Chưa được chứng minh

Picker chọn file, UI upload progress/cancel/retry, UI Send attachment, viewer mở PDF/TXT và ảnh ở máy nhận chưa phải full E2E. Video, batch, oversized/invalid file trên device, mất mạng trong upload và persistence sau restart riêng các media mới chưa chạy ở Phase 8. Không suy ra các case đó PASS từ bốn upload thành công. Không phát media/audio.

Lượt cuối sau khi siết cleanup trong finally: message 82–85, instrumentation OK (1 test), PC/ACL 4/4 và PostgreSQL/storage 4/4. Evidence lượt thành công trước (message 78–81, gồm screenshot UI) được giữ trong `evidence/first-successful-run/`; không xóa dữ liệu QA cũ và không coi rerun là duplicate-send bug.
