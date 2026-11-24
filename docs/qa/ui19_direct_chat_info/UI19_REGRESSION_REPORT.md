# UI19 — Regression

2026-11-22, Windows, Samsung Galaxy A71/API30, package vn.edu.hcmute.androidchat. QA 18080 / PostgreSQL android_chat_qa:55484.

| Bộ kiểm tra | Kết quả | Evidence |
|---|---|---|
| Android assembleDebug + assembleDebugAndroidTest | PASS | android_final_verification.log |
| Android unit tests | 199 PASS, 0 failure/error/skip | app/build/test-results/testDebugUnitTest |
| Android lintDebug | PASS, 0 errors | android_final_verification.log; 0 errors, 82 warnings, 4 hints; không suppress |
| Backend test | 80 PASS | backend_test.log |
| Real PostgreSQL integrationTest | 5 PASS | postgres_integration.log |
| Live QA password/API/media authorization/hash | PASS | live_api_verification.json |
| WS direct A→B + group hai chiều | PASS | message_regression.json |
| Privacy reverse direct | PASS expected denial | message_regression.json |
| A71 UI19 toàn luồng | PASS | a71_final_suite.log, a71_result.json; có chờ media render |
| UI18/group/navigation/profile/topbar + zero-common/font lớn | PASS; toàn suite 10/10 | a71_final_suite.log |

## Tests bổ sung

- DirectConversationSettingsTest: mute expiry, hidden suppression, 8h boundary/múi giờ, thời hạn.
- DirectInfoViewModelTest: wrong/correct password, không auto ghi khi mở, owner/conversation isolation, membership/quyền/duplicate/add explicit, failed membership không lộ cache, typed blocks chỉ ghi khi Apply.
- AuthRoutesTest.passwordRecheckUsesJwtOwnerNoSessionCreationAndRateLimits: JWT bắt buộc, password của tài khoản khác sai, đúng mật khẩu, rate limit riêng owner, no-store, session cũ vẫn hoạt động.
- Ui19DirectInfoLiveTest: production root trên A71 với owner138/peer139 và fixture QA, restore session/theme/language/settings trong finally; không xóa app data/uninstall.
- Live API script kiểm tra session count trong PostgreSQL không tăng sau re-auth, profile không đổi; media recipient/outsider/unauth và hash.

## Lượt lỗi và xử lý minh bạch

- Build đầu thiếu import mutableIntStateOf và chèn nhầm biến conversation vào callback search: sửa source, build lại PASS.
- Backend test fixture username suy ra có dấu gạch nối không hợp lệ: sửa dữ liệu test thành username hợp lệ, không sửa policy production.
- Một lần chạy integration thiếu QA_DB_URL: FAIL đúng guard; chạy lại với đúng QA DB/secret ngoài repo, 5 PASS.
- A71 lần đầu assert title phải dùng unmerged semantics; sửa cách tìm node, giữ nguyên assertion giá trị.
- A71 các lượt tiếp theo tìm thấy lỗi đường launch viewer; dùng MainActivity context, test native ActivityMonitor và chờ content render. Lượt cuối PASS; ảnh PDF cuối có nội dung thật.
- Một lượt lint đứng ở PSI traversal khi source đang thay đổi: dừng đúng daemon của lượt agent và chạy lại sau khi source ổn định, không suppress detector. Log/thread dump được giữ để truy vết.

Không voice/WebRTC/camera/microphone test tự động. Không database/container nhóm. Unit/in-memory của Backend chỉ là unit evidence; PostgreSQL/live evidence tách riêng.

## Bản cuối trên thiết bị

`verification_summary.json`: SHA256 APK cài trên A71 trùng chính xác APK build cuối. Android 199/199, Backend 80/80, PostgreSQL 5/5, A71 10/10; không failure/error/skip trong automated suites. Backend/Database UP, ADB reverse tcp:18080 giữ nguyên. Test finally khôi phục phiên, theme, language và settings synthetic đã có; mở lại MainActivity cho người dùng.

A71 classes: Ui19DirectInfoLiveTest (1), Ui19DirectInfoRenderTest (1, zero groups/Dark/font1.5), Ui18NavigationLiveTest (1), Ui18InfoRenderTest (3), Ui15ProfileRenderTest (3), Ui16GroupTopBarRenderTest (1).

Không suy từ 10 instrumentation methods thành đã thao tác đủ 40 scenario riêng; chi tiết coverage và mục chưa chạy ở FEATURE_MATRIX. Read/reauth API giữ profile và session count; chỉ các login/logout QA của test tạo/revoke session. UI19 fixture thật: nhóm188, một helper user tổng hợp và PNG/TXT/PDF/link messages trong direct141. Các lượt message regression ghi 3 TEXT tổng hợp trên conversation QA cũ. Không xóa artifacts lịch sử QA.
