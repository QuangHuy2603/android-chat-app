# UI-03 — Kết quả kiểm chứng

Bản APK debug cuối đã build và cài đè giữ app data trên A71. SHA256 và counts lấy từ outputs thực tế trong `regression-counts.json`.

| Kiểm tra | Kết quả / bằng chứng |
|---|---|
| Android build + test APK | PASS — `build-test-lint.txt`, BUILD SUCCESSFUL |
| Unit tests | 145 tests, 25 suites; 0 failures/errors/skipped |
| Android lint | 0 errors; 59 warnings, 2 hints còn tồn tại, không suppress lint |
| Theme palette | Contrast các semantic pairs >= 4.5; incoming/outgoing phân biệt; wallpaper theo polarity |
| DataStore | Cold reopen giữ từng LIGHT/DARK/SYSTEM; không xóa prefs |
| A71 render + root + auth UI | 6 tests PASS — `a71-final-tests.txt`; 60 render states ở `theme-render-results.json` |
| Actual root live switching | PASS LIGHT/DARK/SYSTEM, không cần logout/force-stop hay recreation cho đổi theme |
| Activity recreation | PASS, giữ preference/root màu/system-bar flags |
| Process stop + relaunch | PASS riêng DARK và LIGHT — `cold-start-results.json`, `verify_dark.txt`, `verify_light.txt` |
| Khôi phục máy | SYSTEM (Theo thiết bị), language và session identity được giữ — preference JSON files |

Lệnh Gradle trong `android-app`: `gradlew.bat testDebugUnitTest lintDebug assembleDebug assembleDebugAndroidTest -PAUTH_API_BASE_URL=http://127.0.0.1:18080`.

Instrumentation suite gồm ThemeConsistencyDeviceTest (1), ThemeRootDeviceTest (1), AuthEntryScreenTest (4). Cold-start host script gọi thêm năm probe: set/verify DARK, set/verify LIGHT, restore SYSTEM. Probes đọc/ghi qua production AuthAppSettingsStore, không sửa trực tiếp file app data; host force-stop/relaunch để xác minh preference sau tiến trình mới. Session/language được so sánh không log giá trị nhạy cảm. Window background và light/dark bar flags được assert; ảnh sau khi native SystemUI ổn định xác minh icon tương phản.

## Phạm vi và giới hạn bằng chứng

Render suite dùng production Composables trên A71 thật với synthetic UI state, fake repository/callback thụ động. Đây là kiểm theme/device render, không phải gửi nhận chat, upload, gọi điện hoặc đăng ký thật. AuthEntryScreenTest là regression UI bằng fake dependencies; không chạy test đăng ký tạo account. Root/cold probes dùng MainActivity thật và preference/session thật hiện có.

Mọi lựa chọn theme vẫn dùng một DataStore hiện có. Test đổi radio thật và root đổi màu ngay; font 1.0/1.3 được cung cấp bằng Compose LocalDensity, không đổi font hệ thống. Không tự bật microphone/camera, phát audio, gọi điện, dùng emulator, clear data hoặc uninstall. Không sửa backend/schema/container/database nhóm. Không chạy backend test vì không đổi backend/contract.

SYSTEM được thử trên configuration hiện tại của A71; resolver được kiểm cả Boolean light/dark bằng unit tests. Chưa đổi theme Samsung để kiểm chu kỳ system light→dark vật lý. Starting window do OS trước frame app nằm ngoài kiểm chứng app-frame; không khẳng định mọi frame OEM không thể flash.

## Lỗi phát hiện trong quá trình kiểm thử và sửa lại

- Guard first draw bản đầu phụ thuộc Compose SideEffect gây kẹt khi recreate. Đã sửa thành preload DataStore trong lifecycleScope, tạo content rồi mở guard độc lập draw. Log lỗi ban đầu được giữ riêng trong `a71-initial-root-gate-failure.txt`; không dùng làm bằng chứng PASS. Root/cold đã chạy lại sau sửa.
- System bar của ảnh cold quá sớm có thể chưa cập nhật. Bản cuối dùng cùng applyThemeWindow trước first app draw và khi theme cập nhật; probe assert flags và đợi native SystemUI ổn định trước ảnh.
- JVM DataStore trên Windows gặp rename-overwrite khi test ghi nhiều lần cùng file. Cold-reopen unit test dùng file mới cho từng lựa chọn; repeated writes và giữ language được kiểm qua production store thực trên Android. Không sửa chính sách lưu trữ production để chiều test.
- Leave dialog ban đầu dùng owner fixture, không có action hợp lệ. Đổi fixture thành member để kiểm dialog đúng permission; không sửa source role/permission.

Các kiểm chứng này không thay cho full manual QA ba máy thật. Ma trận chính xác và phần còn thiếu nằm trong hai báo cáo kèm theo.
