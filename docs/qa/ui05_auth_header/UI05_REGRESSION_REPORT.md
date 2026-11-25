# UI-05 — Regression report

Status: DONE trong phạm vi hai thay đổi UI-05 và các case ghi dưới đây. Owner AUTH, tích hợp header CHAT. Không sửa Backend/API/database schema hoặc SessionViewModels/cache architecture của UI-04.

| Kiểm tra | Actual | Evidence |
|---|---|---|
| Android assembleDebug + test APK | PASS | android-regression.txt |
| Full Android unit tests | 155 tests, 26 suites; 0 failures/errors/skipped | regression-counts.json và app/build/test-results/testDebugUnitTest |
| Lint | 0 errors; 59 warnings, 2 hints còn tồn tại, không suppress | app/build/reports/lint-results-debug.xml |
| Final A71 suite | 9 tests PASS, 25.609s | a71-tests.txt |
| Live header demo01 | Demo User 01 | ui05-live-device-results.json, chat_header_demo01.png |
| Live header demo02 | Demo User 02 | cùng JSON, chat_header_demo02.png |
| demo02 → demo01 lại | PASS; header kiểm lại đúng actual authenticated profile | live test |
| UI-04 search/session regression | demo01 search demo10 → demo02 query/results rỗng, quay demo01 rỗng; background/foreground PASS | live JSON/test |
| Profile completion identity guard | Current session/user success cập nhật; old UUID/wrong user/logout response bị bỏ | Ui05IdentityTest |
| Profile update / long name | A71 AuthViewModel + controlled repository; update không logout; ellipsis một dòng font1.3 trong Light/Dark | Ui05HeaderRenderTest và ảnh |
| Theme | LIGHT/DARK/SYSTEM root live/recreate/persistence PASS, không đổi Samsung theme | ThemeRootDeviceTest, theme-root-preference.json |
| Giữ dữ liệu QA | Demo profiles/relationships/messages digests trước-sau bằng nhau | qa-demo-before.json, qa-demo-after.json |
| Khôi phục chủ máy | Original session còn active, credentials/language/theme restored; private device input đã xóa | live JSON/evidence helper |
| Backend/PostgreSQL automated suites | NOT RUN trong UI-05 vì không sửa source/contract/server repository | Live authentication dùng server QA thật, không thay bằng In-Memory |

Lệnh build trong android-app: `gradlew.bat testDebugUnitTest lintDebug assembleDebug assembleDebugAndroidTest -PAUTH_API_BASE_URL=http://127.0.0.1:18080`.

Device suite: AuthEntryScreenTest (6: existing auth/navigation/IME + VI/EN eye/value/focus/selection/48dp), Ui05HeaderRenderTest (1), Ui05LiveHeaderDeviceTest (1), ThemeRootDeviceTest (1). Không chạy UI04 live unfriend fixture hoặc register device test; không cần ghi friends/messages hay tạo account.

Live test dùng MainActivity và production repositories với Backend 127.0.0.1:18080 / PostgreSQL QA 55484/android_chat_qa. Không nhập password thật qua shell/CLI args. Private input vào app-private cache qua stdin, không vào repository; finally khôi phục encrypted credentials gốc và kiểm session active. Initial demo login dùng production RemoteAuthRepository, các lần tiếp theo dùng production AuthViewModel.submit trên cùng Activity. Tất cả vẫn qua authentication thật; không fake UI state để công bố live account-switch.

Header/profile render test được phân biệt rõ: controlled repository chạy production AuthViewModel/Composable, chứng minh successful profile update đổi header; không phải live PATCH demo profile. Unit kiểm late profile response, không giả làm mạng chậm thật. TalkBack spoken output chưa chạy; semantic action/labels/click/size được kiểm, không phát audio.

APK cài bằng install -r, không clear data/uninstall; SHA256 bản cuối trong regression-counts.json. Chín ảnh trong screenshots/: password visible evidence để trống input sau khi đã assert glyphs, không lưu plaintext. Đã xem ảnh Login eye, live demo02 header, long-name Dark; subtitle và Bottom Navigation vẫn rõ.

Trong quá trình kiểm: build đầu thiếu import User cho profile guard, đã sửa. Fixture tên dài ban đầu vượt validation 80 ký tự nên save bị từ chối đúng; sửa thành tên hợp lệ, thêm assertion validation và giữ nguyên assertion ellipsis/profile propagation. Log lỗi fixture ban đầu giữ riêng, không coi là PASS. Resource chat_list_title trở thành unused sau thay header nên đã xóa đúng resource cũ, không suppress lint; nav_chats giữ nguyên.

Không dùng emulator, mở DocumentsUI, bật mic/camera/audio/call, sửa quan hệ/messages/profile demo, thay Windows/Samsung settings hoặc Git history. Login/logout tạo/revoke session QA hợp lệ và last-seen có thể đổi bình thường; không gọi đó là thay đổi profile nghiệp vụ. Giới hạn còn lại ở UI05_REMAINING_ISSUES.md.
