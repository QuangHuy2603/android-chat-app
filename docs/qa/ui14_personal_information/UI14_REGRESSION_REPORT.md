# UI-14 — Regression

Đã chạy full backend tests: 79 tests, 0 failure/error/skips. PostgreSQL integrationTest: 4 tests, 0 failure/error/skips, QA_DB_URL đúng 55484/android_chat_qa. Android testDebugUnitTest: 183 tests, 0 failure/error/skips. assembleDebug và assembleDebugAndroidTest PASS. lintDebug 0 errors, 72 warnings, 2 hints ở lượt full build. Không suppress lint.

Test mới: PersonalInformationTest (backend validation/filtering), PostgresPersonalInformationTest (repository/service thật), PersonalInformationViewModelTest (draft/discard, failure/retry, duplicate Save), Ui14PersonalInformationTest (form/privacy/back; compiled, NOT RUN trên A71). UI-13/13.1 instrumentation cập nhật kỳ vọng hàng Information nay có click action.

Logs build nằm trong backend/build/ui14-build.log, backend/build/ui14-integration.log, android-app/app/build/ui14-final.log, android-app/app/build/ui14-instrumentation-compile.log. test-counts.json và live-results.json là evidence không chứa credentials.

## Kết quả A71 cuối

Samsung Galaxy A71 R58N221253X, Android 11/API30. Cài APK bằng adb install -r, giữ app data; reverse tcp:18080 hoạt động. Chạy trực tiếp am instrument.

- Settings/Profile regression: Ui131SettingsRenderTest + Ui13ProfileRenderTest PASS 4/4 (12.258 giây).
- Ui14PersonalInformationTest: PASS 2/2 (5.355 giây), gồm draft/privacy/Save/Back và form dark với fontScale 1.3 qua CompositionLocal, không đổi system font setting.
- Ui14PersonalInformationLiveTest: PASS 1/1 (19.222 giây), MainActivity thực tế, fixture QA riêng ID111. Settings bỏ heading/preview; Back không mutation; nhập bốn text fields; chọn/xóa/chọn lại ngày sinh; ngày tương lai disabled; chọn relationship SINGLE và gender OTHER; đổi livingPlace sang FRIENDS; Save đủ bảy trường; Profile V1 hiển thị dữ liệu; Activity recreation và mở lại editor giữ giá trị; dark theme chụp thật.
- PostgreSQL QA row khớp đủ bảy giá trị sau Android Save, kiểm tra trực tiếp bằng collector, device-results.json ghi PASS.
- Sáu ảnh trong screenshots là ảnh A71 thật. Đã xem ảnh xác nhận Settings, editor, công việc, privacy dropdown, Profile sau Save và dark theme.
- Các lượt đầu dừng do locator test dùng nhãn Hủy hoặc số ngày; semantics thực tế dùng Thoát và nhãn ngày đầy đủ. Sửa locator, không thay production code để làm test xanh. Lượt cuối PASS.

Test finally đóng Activity QA, logout session test, ghi lại session/theme/language ban đầu. Cache UI14 test-only đã dọn sau thu ảnh; không uninstall/clear data hoặc thay đổi thông tin demo01–demo10. Chỉ test code và tài liệu được bổ sung ở lượt kết nối A71 này; production build/unit/backend kết quả lượt trước vẫn áp dụng. Final test APK build/lint PASS.

Chưa kiểm full process death/relaunch, toàn bộ English/System hoặc logout/login account switch/late response trên thiết bị trong lượt này. Activity recreation không được báo là process-death test.

Final health: Backend UP, Database UP; reverse tcp:18080 intact. Cả 10 IDs 17–26 vẫn có personal_information={} sau mọi test. Final lint 0 errors, 72 warnings, 2 hints. Đã mở lại ứng dụng sau kiểm thử bằng MainActivity với session/theme ban đầu được phục hồi.
