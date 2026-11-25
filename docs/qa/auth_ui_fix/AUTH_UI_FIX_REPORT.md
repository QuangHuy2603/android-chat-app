# Login/Register UI & UX fix

Ngày 16/11/2026, Asia/Saigon. Phạm vi AUTH Android, theo yêu cầu trực tiếp của chính chủ. Tham chiếu AGENTS, kế hoạch 37 chức năng, API contract và báo cáo QA hiện tại. Stitch email/password: VISUAL_UNVERIFIED; thiết kế của lượt này theo yêu cầu cụ thể trong task, không claim khớp Stitch. Workspace snapshot không có .git; không tạo/đổi Git history.

## A. Files sửa

Production Android:

- app/src/main/java/vn/edu/hcmute/androidchat/feature/auth/ui/AuthEntryScreen.kt
- app/src/main/java/vn/edu/hcmute/androidchat/feature/auth/viewmodel/AuthViewModel.kt
- app/src/main/java/vn/edu/hcmute/androidchat/feature/auth/data/AuthRepository.kt
- app/src/main/res/values/strings.xml
- app/src/main/res/values-vi/strings.xml

Tests:

- app/src/test/java/vn/edu/hcmute/androidchat/feature/auth/AuthViewModelTest.kt
- app/src/test/java/vn/edu/hcmute/androidchat/feature/auth/RemoteAuthRegistrationTest.kt (mới)
- app/src/androidTest/java/vn/edu/hcmute/androidchat/feature/auth/AuthEntryScreenTest.kt
- app/src/androidTest/java/vn/edu/hcmute/androidchat/feature/auth/QaAuthRegistrationDeviceTest.kt (mới, chỉ chạy explicit trên QA)

Các path app/ ở trên nằm trong android-app/. Tài liệu: docs/api-contract.md, README.md (AI disclosure), docs/qa/auth_ui_fix/.

## B. UI đã bỏ

Xóa hẳn Row hai mode button Login/Register, không dùng tab/toggle thay thế. Xóa hai string resources auth_mode_login/auth_mode_register không còn được dùng. Mỗi form chỉ có một primary submit button và một TextButton điều hướng với label đầy đủ.

## C. Điều hướng

Login: AndroidChat, subtitle, Email, Password, Đăng nhập, “Chưa có tài khoản? Đăng ký”. Register: title/subtitle, display name/username/email/password, Đăng ký, “Đã có tài khoản? Đăng nhập”. Text links đổi mode trong ViewModel; Back từ Register về Login. Khi request đang chạy, submit lặp và mode change bị chặn. Đổi mode xóa password/error, giữ email; key(mode) tạo scroll/focus riêng nên form mới bắt đầu ở đầu trang. MainActivity vẫn chỉ điều hướng vào app khi authenticatedUser khác null.

## D. Keyboard/layout

Bỏ Arrangement.Center dọc, đặt form từ trên, giới hạn width 480dp và căn giữa ngang, spacing nhất quán. Scaffold system-bar insets được áp và consume; imePadding đặt ngoài vùng verticalScroll để viewport co theo keyboard, tránh padding system bars hai lần. Field dùng Compose scroll relocation hiện có; cuộn tới password, submit và link được kiểm trên IME thật. IME Done đóng bàn phím, không tự gọi submit. Primary button min-height 52dp, padding ngoài height; không còn nút chỉ cao 38dp do height bao cả padding. Màu theo MaterialTheme cho cả light/dark.

## E. Đăng ký thành công

Backend contract giữ nguyên. RemoteAuthRepository không save credentials đăng ký vào session manager/store; chỉ best-effort logout session do register response cấp, không dùng shared session manager.logout để tránh tác động account khác. ViewModel trở về LOGIN, loading=false, authenticatedUser=null, success message có live region, email trim/prefill, password/registration profile inputs được xóa. Chỉ submit Login tường minh sau đó mới gọi login/save credentials/authenticate.

Nếu account đã tạo nhưng cleanup logout bị lỗi mạng, không cài session cục bộ và vẫn báo registration success để tránh mời retry tạo trùng; server session chưa cleanup chịu expiry/policy hiện hành. Có unit regression cho nhánh 503 này. Không đổi backend policy, API, schema hoặc validation.

## F. Kiểm chứng

- `gradlew.bat testDebugUnitTest lintDebug assembleDebug assembleDebugAndroidTest -PAUTH_API_BASE_URL=http://127.0.0.1:18080`: BUILD SUCCESSFUL.
- Full Android unit tests: **142 tests, 24 suites, 0 failures/errors/skips**.
- Lint: **0 errors, 59 warnings, 2 hints**; không suppress. Hai warning unused toggle resources phát sinh trong lượt đầu đã được xử lý bằng xóa resources cũ.
- A71 SM-A715F/API30, targeted instrumentation: **OK (5 tests)**. Bốn Compose UI tests dùng fake repository để cô lập layout/state; một test dùng production RemoteAuthRepository/HttpApi và Backend QA thật. Không gộp fake UI tests thành network evidence.
- A71 PASS: không còn mode button pair; text links hai chiều; Back Register→Login; form submission register trở Login có success; password rỗng/email giữ; IME thực sự visible trong dark test và password/button/link đều cuộn tới được.
- Real QA test: tạo identity qa_ux_* bằng form thật, registration không ghi session store (writes=0), không authenticated; bấm Login riêng mới writes=1 và đúng user. Store test chỉ trong RAM, không đọc/ghi Keystore session đang có của chính chủ.
- Hai lượt real QA test tạo user IDs 27 và 28; PostgreSQL xác nhận profile tương ứng và active_sessions=0 sau cleanup. Không thay 10 demo users/passwords và không seed friend/chat/media. Hai accounts QA giữ lại để không xóa data test.
- APK đã update A71 bằng install -r, không clear/uninstall. Mở lại MainActivity sau test; reverse18080 giữ nguyên. Không đổi thiết lập hệ thống/font/rotation, không dùng emulator/audio/micro/camera/call.

Evidence: build-test-lint.txt, device-test-build.txt, a71-instrumentation.txt, regression-counts.json, real-qa-registration.json, health.json, screenshots/.

APK SHA256: 03d2099133054022c184036791fb6cd49e0a0050459143eeea3e97907cfe41c7

## G. Giới hạn và lỗi harness đã xử lý

Chưa chạy physical rotation/font matrix riêng cho bản AUTH mới trên A71; mode/form state vẫn nằm trong Activity-owned ViewModel như trước, nhưng không thay việc chính chủ kiểm lại xoay/ngang/font lớn. Chưa thay đổi process-death restoration, không ghi password vào SavedState hoặc preferences. Tests hiện tại kiểm A71 và real IME, không đại diện mọi thiết bị.

Trong quá trình viết test: thiếu import làm test APK compile fail; lệnh wrapper ban đầu vẫn đi tiếp và chạy APK test cũ, dẫn tới class-not-found. Đã thêm fail-fast build/install và chạy lại đúng APK. Back test ban đầu dispatch trước Compose cập nhật handler, làm Activity đóng; đã chờ form xuất hiện và runOnIdle rồi giữ assertion Back. Evidence ban đầu trong a71-initial-harness-failures.txt; không gọi các lỗi harness này là lỗi production. Final run PASS 5/5. Rà screenshot còn thấy scroll cũ sau đổi mode; đã sửa key(mode), bổ sung assert title visible và chạy lại full build/unit/lint + A71 tests.

Backend source không đổi, không chạy lại toàn bộ Backend tests; nhánh liên quan đã được kiểm bằng live API/PostgreSQL thật. Backend/Database QA vẫn UP. Không thao tác DB/container/volume nhóm hoặc dữ liệu production. UI current implementation theo yêu cầu task, chưa phải visual approval cuối của chính chủ.
