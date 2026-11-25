# DANH SÁCH LỖI VÀ VẤN ĐỀ KỸ THUẬT (BUG REPORT)

> **Dự án:** Android Chat Application  
> **Workspace:** `D:\HCMUTE\LapTrinhDiDong\mobile-main`  
> **Thời điểm thẩm định:** 16/11/2026 (Cập nhật sau Phase 4 Bug Fix & Real Device Regression)  
> **Tổng số lỗi / vấn đề ghi nhận:** 13 bugs & observations (Đã giải quyết: BUG-02, BUG-03, BUG-11, BUG-12)

---

## BẢNG TỔNG HỢP LỖI

| Bug ID | Mức độ nghiêm trọng | Module | Tóm tắt lỗi | Trạng thái |
|---|---|---|---|---|
| **BUG-01** | **CRITICAL** | Packaging / Submission | Thư mục `.git` bị thiếu trong workspace `mobile-main` | Đã xác minh — Cần xử lý cùng BUG-10 |
| **BUG-02** | **HIGH** | Android / Network | `network_security_config.xml` chặn Cleartext HTTP tới IP LAN cục bộ (`192.168.x.x`) | Đã xử lý qua ADB reverse `tcp:8080` & build property |
| **BUG-03** | **HIGH** | Backend / Database | Module AUTH trả lỗi `503 Service Unavailable` khi Backend chạy không có PostgreSQL | Đã giải quyết — Docker PostgreSQL `postgres-android-chat` |
| **BUG-04** | **MEDIUM** | Submission | Thiếu báo cáo Word (`.docx`) hợp nhất của cả 3 thành viên | Đang xử lý (Đã thu thập đủ ảnh screenshots thực tế) |
| **BUG-05** | **MEDIUM** | Android / Localization | Một số chuỗi thông báo Toast và Notification preview bị hardcode Tiếng Việt trong `MainActivity.kt` | Đã xác minh vị trí code |
| **BUG-06** | **MEDIUM** | Android / Concurrency | Hàm `tokenAccessor` trong `MainActivity.kt` sử dụng `runBlocking` có nguy cơ gây giật UI/ANR | Đã xác minh vị trí code |
| **BUG-07** | **LOW** | Android / Build | Compose Preview không thể render do cấu hình `isIncludeAndroidResources = false` | Đã xác minh trong `build.gradle.kts` |
| **BUG-08** | **LOW** | Android / Compiler | Các cảnh báo Deprecated API trong Android Studio (Material Icons, Firebase onNewToken, LocalLifecycleOwner) | Đã xác minh |
| **BUG-09** | **LOW / UX** | Android / OEM Keyboard | Samsung Pass Autofill và bàn phím Laban Key can thiệp vào form đăng nhập trên máy thật Samsung | Đã ghi nhận giải pháp xử lý trong Demo Checklist |
| **BUG-10** | **CRITICAL** | Git / Submission | Kho Git `android-chat-app` lệch 110 files so với mã nguồn thực tế `mobile-main` | **ĐÃ PHÂN TÍCH ĐÓNG GÓP & ĐỀ XUẤT** (Tạm hoãn commit theo phê duyệt) |
| **BUG-11** | **HIGH** | Infrastructure / Database | Dịch vụ PostgreSQL cổng 5432 và Docker Desktop daemon chưa được khởi chạy trên host | **ĐÃ KHẮC PHỤC (Phase 4)** — Docker PostgreSQL 16 `postgres-android-chat`, 15 bảng di chuyển thành công |
| **BUG-12** | **MEDIUM** | Android / Navigation | Xoay màn hình (Configuration Change) làm `MainActivity` tự động nhảy về `CHAT_LIST` | **ĐÃ KHẮC PHỤC & XÁC MINH TRÊN MÁY THẬT (Phase 4)** — Sửa `activeSessionId`, 5 regression tests PASS, test thực tế Samsung A71 PASS |
| **BUG-13** | **MEDIUM / SEC** | Backend / Security | Đăng xuất không thu hồi Access Token ngay lập tức (JWT Stateless không check session blacklist) | **ĐÃ PHÂN TÍCH ĐÁNH GIÁ (Phase 4)** — Tạm hoãn sửa code theo yêu cầu, đề xuất kiến trúc chi tiết |

---

## CHI TIẾT TỪNG LỖI

### BUG-01: Thư mục `.git` bị thiếu trong workspace `mobile-main`
- **Mức độ:** **CRITICAL** (Ảnh hưởng trực tiếp đến điểm nộp bài và hệ số đóng góp cá nhân theo Rubric).
- **Module:** Project Root / Git.
- **Vị trí:** `D:\HCMUTE\LapTrinhDiDong\mobile-main`
- **Mô tả:** Thư mục `.git` không tồn tại trong thư mục `mobile-main`. Lệnh `git status` trả về:
  `fatal: not a git repository (or any of the parent directories): .git`
- **Ảnh hưởng:** Giảng viên yêu cầu bài nộp phải có thư mục `.git` để đánh giá hệ số đóng góp cá nhân (0.9 - 1.1) dựa trên commit và pull request của từng thành viên. Nộp thiếu `.git` sẽ bị trừ điểm theo Tiêu chí 1 (Bài nộp: 5đ) và có nguy cơ không tính điểm cá nhân.
- **Nguyên nhân gốc:** Thư mục `mobile-main` là bản copy hoặc unzipped snapshot mà không bao gồm các thư mục ẩn (`.git`). Kho lưu trữ Git ban đầu nằm tại `D:\HCMUTE\LapTrinhDiDong\android-chat-app`.
- **Cách khắc phục đề xuất:** Xem chi tiết tại **BUG-10** để xử lý đúng cách, không copy đè thô bạo.

---

### BUG-02: `network_security_config.xml` chặn Cleartext HTTP tới IP LAN cục bộ
- **Mức độ:** **HIGH** (Nguy cơ làm ứng dụng crash hoặc không kết nối được khi demo trên điện thoại thật).
- **Module:** Android / Network Security.
- **Vị trí:** `android-app/app/src/debug/res/xml/network_security_config.xml` (dòng 4-8)
- **Tiền điều kiện:** Cài đặt ứng dụng trên thiết bị Android thật và kết nối tới máy tính chạy backend qua cùng mạng Wi-Fi LAN (ví dụ backend URL: `http://192.168.1.50:8080`).
- **Các bước tái hiện:**
  1. Cấu hình Gradle property `AUTH_API_BASE_URL=http://192.168.1.50:8080`.
  2. Build và cài đặt APK lên điện thoại thật.
  3. Mở ứng dụng và thực hiện Đăng nhập hoặc Đăng ký.
- **Hành vi thực tế:** Kết nối mạng bị từ chối ngay lập tức với exception:
  `java.io.IOException: Cleartext HTTP traffic to 192.168.1.50 not permitted by network security policy`.
- **Nguyên nhân gốc:** File cấu hình `network_security_config.xml` ở debug chỉ khai báo whitelist cho `10.0.2.2`, `127.0.0.1`, và `localhost`. Bất kỳ địa chỉ IPv4 LAN nào khác đều bị chặn do `base-config cleartextTrafficPermitted="false"`.
- **Cách khắc phục đề xuất:**
  - *Phương án A (Khuyến nghị cho demo qua cáp USB - Đã kiểm thử thành công):* Kết nối điện thoại với máy tính qua cáp USB, bật USB Debugging và chạy lệnh:
    `adb reverse tcp:8080 tcp:8080`
    Sau đó ứng dụng trỏ tới `http://127.0.0.1:8080` sẽ hoạt động hoàn hảo mà không cần sửa code.
  - *Phương án B:* Bổ sung subnet mạng LAN vào file `debug/res/xml/network_security_config.xml` nếu demo qua Wi-Fi.

---

### BUG-03: Module AUTH trả lỗi `503 Service Unavailable` khi Backend không có PostgreSQL
- **Mức độ:** **HIGH** (Gây blocker toàn bộ luồng Auth khi demo nếu quên bật PostgreSQL).
- **Module:** Backend / Auth Service.
- **Vị trí:** `backend/src/main/kotlin/vn/edu/hcmute/androidchat/backend/auth/AuthRepository.kt` (dòng 39-43) và `Application.kt`
- **Tiền điều kiện:** Chạy backend bằng lệnh `.\gradlew.bat run` mà chưa cấu hình biến môi trường `DB_URL` hoặc PostgreSQL server chưa được khởi động trên cổng 5432.
- **Các bước tái hiện:**
  1. Chạy backend mà không có PostgreSQL.
  2. Kiểm tra `GET /health` -> trả về `"status": "UP"`, `"database": "NOT_CONFIGURED"`.
  3. Gửi request `POST /auth/register` hoặc `POST /auth/login`.
- **Hành vi thực tế:**
  Backend trả về HTTP `503 Service Unavailable` với payload:
  `{"error":{"code":"SERVICE_UNAVAILABLE","message":"Authentication storage is unavailable"}}`.
- **Nguyên nhân gốc:**
  Khác với module CHAT có fallback `InMemoryChatRepository()`, module AUTH sử dụng `PostgresAuthRepository` phụ thuộc trực tiếp vào `DatabaseManager.dataSource`. Khi không có kết nối DB, hàm `withConnection` ném ra `DatabaseUnavailableException()`, làm StatusPages trả về lỗi 503.
- **Cách khắc phục đề xuất:**
  - Nhóm bắt buộc phải khởi động PostgreSQL service trước buổi demo và chạy đầy đủ các migration script từ `V001` đến `V006`.
  - Hoặc nếu demo không có PostgreSQL, sử dụng kịch bản In-Memory dev server (`DevServerTest.runLiveDevServer`).

---

### BUG-04: Thiếu báo cáo Word hợp nhất của cả 3 thành viên
- **Mức độ:** **MEDIUM** (Ảnh hưởng đến điểm bài nộp theo Rubric).
- **Module:** Documentation / Submission.
- **Vị trí:** `docs/submission/`
- **Mô tả:**
  - Hiện tại chỉ có file `docs/submission/auth-module-report-d36-d40.docx` (báo cáo riêng của thành viên Đinh Công Huy cho module AUTH). Chưa có báo cáo Word hoàn chỉnh tổng hợp kết quả của cả 3 thành viên (AUTH, CHAT, MEDIA/CALLS).
  - *Ghi chú cập nhật:* Phần ảnh chụp màn hình chức năng đã được giải quyết hoàn toàn với hơn **30 ảnh chụp màn hình và XML dump thực tế** trong `docs/screenshots/`.
- **Cách khắc phục đề xuất:**
  - Nhóm cần tổng hợp nội dung của Hoàng (CHAT) và Quang Huy (MEDIA) vào chung một file Word `.docx` hoàn chỉnh trước khi đóng gói nộp bài.

---

### BUG-05: Hardcoded chuỗi thông báo Toast và Notification preview Tiếng Việt trong `MainActivity.kt`
- **Mức độ:** **MEDIUM** (Ảnh hưởng đến trải nghiệm người dùng khi đổi sang Tiếng Anh).
- **Module:** Android / UI Localization.
- **Vị trí:** `android-app/app/src/main/java/vn/edu/hcmute/androidchat/MainActivity.kt` (dòng 381, 399, 525-531, 917, 1364, 1383, 1392)
- **Mô tả:**
  Các chuỗi văn bản sau đây được hardcode trực tiếp bằng Tiếng Việt trong mã Kotlin thay vì lấy từ `R.string.*`:
  - Dòng 381: `"Không thể bắt đầu cuộc gọi nhóm"`
  - Dòng 399: `"Không thể tham gia cuộc gọi nhóm"`
  - Dòng 525: `"Hình ảnh"`
  - Dòng 527: `"Video"`
  - Dòng 529: `"Tin nhắn thoại"`
  - Dòng 531: `"Tệp đính kèm"`
  - Dòng 917: `"Đã sao chép nội dung tin nhắn"`
  - Dòng 1364: `"Đã lưu tin nhắn thoại vào bộ nhớ máy"`
- **Ảnh hưởng:** Khi người dùng đổi sang giao diện tiếng Anh (`AppLanguage.ENGLISH`), các thông báo Toast và preview notification này vẫn hiển thị bằng Tiếng Việt.
- **Cách khắc phục đề xuất:** Đưa các chuỗi này vào `res/values/strings.xml` và `res/values-en/strings.xml` để tự động bản địa hóa theo `LocalContext.current.getString(R.string.*)`.

---

### BUG-06: Hàm `tokenAccessor` trong `MainActivity.kt` sử dụng `runBlocking`
- **Mức độ:** **MEDIUM** (Tiềm ẩn rủi ro ANR trên thiết bị cấu hình yếu).
- **Module:** Android / Concurrency & Performance.
- **Vị trí:** `android-app/app/src/main/java/vn/edu/hcmute/androidchat/MainActivity.kt` (dòng 293-298)
- **Mô tả:**
  ```kotlin
  val tokenAccessor: () -> String? = {
      cachedAccessToken ?: runBlocking(Dispatchers.IO) {
          authFeature.tokenProvider.accessToken()
      }
  }
  ```
- **Hành vi rủi ro:** Khối `runBlocking` chặn luồng UI (Main Thread) để thực hiện giải mã Keystore AES-GCM và đọc SharedPreferences trên `Dispatchers.IO`. Nếu thao tác giải mã Keystore bị trễ, giao diện Compose có thể bị đơ hoặc kích hoạt dialog ANR.
- **Cách khắc phục đề xuất:** Lưu trữ access token trong StateFlow hoặc memory cache, luôn đảm bảo `cachedAccessToken` được cập nhật bất đồng bộ mà không cần block UI thread.

---

### BUG-07: Compose Preview không thể render trong Android Studio
- **Mức độ:** **LOW** (Ảnh hưởng đến trải nghiệm phát triển của lập trình viên, không ảnh hưởng runtime APK).
- **Module:** Android / Tooling.
- **Vị trí:** `android-app/app/build.gradle.kts`
- **Mô tả:** Cấu hình unit test `isIncludeAndroidResources = false` và việc ViewModel phụ thuộc vào Context nội bộ khiến các hàm `@Preview` trong Android Studio báo lỗi `Compose Preview requires includeAndroidResources or MockContext`.
- **Cách khắc phục đề xuất:** Tạo các dummy stateless Composable không phụ thuộc ViewModel cho các preview màn hình.

---

### BUG-08: Các cảnh báo Deprecated API trong Android Studio
- **Mức độ:** **LOW** (Không ảnh hưởng đến chức năng hiện tại, cần bảo trì dài hạn).
- **Module:** Android / Dependencies.
- **Vị trí:**
  - `Icons.Default.MenuBook`, `Icons.Default.Tune` trong Compose Material Icons.
  - `LocalLifecycleOwner.current` trong Lifecycle Compose 2.8.
  - `FirebaseMessagingService.onNewToken` thiếu logging telemetry.
- **Cách khắc phục đề xuất:** Thay thế bằng API hiện đại hơn khi nâng cấp thư viện lên phiên bản mới.

---

### BUG-09: Samsung Pass Autofill và bộ gõ Telex can thiệp vào form đăng nhập
- **Mức độ:** **LOW / UX** (Trải nghiệm người dùng trên máy thật Samsung Galaxy).
- **Module:** Android / Device Specific UX.
- **Thiết bị:** Samsung Galaxy A71 (Android 11, One UI 3.1).
- **Mô tả:**
  Khi focus vào ô Email/Password, overlay Samsung Pass Autofill che khuất nút Đăng nhập. Nếu sử dụng bộ gõ tiếng Việt Telex, các ký tự mật khẩu có thể bị gõ nhầm dấu thanh.
- **Cách khắc phục đề xuất:**
  Trong `DEMO_CHECKLIST.md`, hướng dẫn presenter bấm nút Back để ẩn popup Autofill và chuyển bàn phím sang English khi nhập credentials.

---

### BUG-10: Kho Git `android-chat-app` lệch 110 files so với mã nguồn thực tế `mobile-main`
- **Mức độ:** **CRITICAL** (Nguy cơ nộp thiếu mã nguồn hoàn chỉnh hoặc mất lịch sử Git).
- **Module:** Git Repository Management / Submission.
- **Vị trí:** `D:\HCMUTE\LapTrinhDiDong\android-chat-app` vs `D:\HCMUTE\LapTrinhDiDong\mobile-main`
- **Phân tích đóng góp chi tiết (Phase 4 Audit):**
  - **Nhóm 1 — Module AUTH (Đinh Công Huy):** Các tệp liên quan đến xác thực, session Keystore, tra cứu số điện thoại E.164, chặn người dùng, bảo mật mật khẩu BCrypt.
  - **Nhóm 2 — Module CHAT (Xuân Hoàng):** Các tệp liên quan đến realtime WebSocket `/ws/chat`, offline SQLite cache, phân trang cursor REST, reaction emoji, pin, reply, forward.
  - **Nhóm 3 — Module MEDIA & CALLS (Nguyễn Quang Huy):** Các tệp liên quan đến SAF picker, kiểm tra magic bytes, upload streaming, voice message M4A, chia sẻ vị trí, sticker, WebRTC video/audio call.
- **Chiến lược tích hợp đề xuất (Không thực hiện tự ý per instruction):**
  1. Tạo các nhánh tính năng tương ứng hoặc stage file theo từng tác giả.
  2. Tạo commit riêng cho từng thành viên với thông tin `--author` chính xác để bảo toàn attribution.
  3. Tuyệt đối không squash toàn bộ 110 file thành 1 commit duy nhất của 1 người để tránh làm sai lệch hệ số đóng góp Rubric (0.9 - 1.1).

---

### BUG-11: Dịch vụ PostgreSQL cổng 5432 và Docker Desktop daemon chưa được khởi chạy
- **Mức độ:** **HIGH** (Nguy cơ sập chức năng Auth và Database khi nộp bài hoặc chấm điểm).
- **Trạng thái:** **ĐÃ KHẮC PHỤC HOÀN TOÀN (Phase 4)**.
- **Giải pháp đã thực hiện:**
  - Khởi chạy Docker container PostgreSQL 16 Alpine:
    ```powershell
    docker run -d `
      --name postgres-android-chat `
      -e POSTGRES_DB=android_chat `
      -e POSTGRES_USER=chat_test_admin `
      -e POSTGRES_PASSWORD=ChatSecurePass2026! `
      -v pgdata_android_chat:/var/lib/postgresql/data `
      -p 127.0.0.1:5432:5432 `
      postgres:16-alpine
    ```
  - Áp dụng đầy đủ 6 tệp migration (`V001__chat_schema_draft.sql` đến `V006__media_push_calls.sql`).
  - Tạo thành công 15 bảng trong cơ sở dữ liệu `android_chat`.
  - Khởi động Ktor backend với kết nối PostgreSQL và biến môi trường `MEDIA_ENABLED=true`.
  - Endpoint `/health` trả về: `{"status":"UP","service":"android-chat-backend","database":"UP"}`.

---

### BUG-12: Xoay màn hình (Configuration Change) làm `MainActivity` tự động reset về `CHAT_LIST`
- **Mức độ:** **MEDIUM** (Lỗi UX và luồng điều hướng khi xoay màn hình).
- **Trạng thái:** **ĐÃ KHẮC PHỤC & XÁC MINH TRÊN MÁY THẬT (Phase 4)**.
- **Nguyên nhân gốc:**
  - Tại `MainActivity.kt:468`, `LaunchedEffect(authState.authenticatedUser?.sessionId)` được kích hoạt mỗi khi Activity được tạo lại sau configuration change (xoay màn hình ngang/dọc).
  - Khối lệnh bên trong gọi vô điều kiện `currentRoute = SkeletonRoute.CHAT_LIST`, ghi đè tuyến đường hiện tại mà người dùng đang mở (`CHAT_ROOM`, `SETTINGS`, `CONTACTS`).
- **Bản sửa lỗi đã áp dụng (`MainActivity.kt`):**
  - Khai báo state lưu trữ session đã xử lý qua configuration change:
    ```kotlin
    var activeSessionId by rememberSaveable { mutableStateOf<String?>(null) }
    ```
  - Cập nhật logic `LaunchedEffect`:
    ```kotlin
    LaunchedEffect(authState.authenticatedUser?.sessionId) {
        val authenticated = authState.authenticatedUser
        if (authenticated == null) {
            activeSessionId = null
            currentRoute = SkeletonRoute.AUTH
        } else {
            val currentSessionId = authenticated.sessionId
            if (activeSessionId == null || activeSessionId != currentSessionId) {
                activeSessionId = currentSessionId
                currentRoute = SkeletonRoute.CHAT_LIST
            }
        }
    }
    ```
  - Logic phân biệt rõ:
    1. Khởi tạo / Đăng nhập mới / Đổi tài khoản: `activeSessionId` khác session hiện tại -> điều hướng về `CHAT_LIST`.
    2. Configuration change (xoay ngang/dọc): Activity recreate nhưng `activeSessionId` được `rememberSaveable` bảo toàn -> **GIỮ NGUYÊN MÀN HÌNH VÀ BẢN NHÁP**.
    3. Đăng xuất: `authenticated == null` -> reset `activeSessionId` và chuyển về `AUTH`.
- **Bằng chứng kiểm thử tự động (Regression Tests):**
  - Tạo test suite: `android-app/app/src/test/java/vn/edu/hcmute/androidchat/NavigationRotationRegressionTest.kt` với 5 test cases:
    1. `testColdStart_NavigatesToChatList`: PASS.
    2. `testScreenRotation_PreservesChatRoomRouteAndDraft`: PASS.
    3. `testScreenRotation_PreservesOtherRoutes_SettingsAndContacts`: PASS.
    4. `testAccountSwitch_ResetsRouteToChatList`: PASS.
    5. `testLogout_ResetsRouteToAuth`: PASS.
  - Toàn bộ 124 Android tests và 64 Backend tests (188/188) đạt 100% PASS.
- **Bằng chứng kiểm thử thực tế trên Samsung Galaxy A71 (`SM-A715F`):**
  - Mở phòng chat `Chat #1`, nhập bản nháp: `"Draft_BUG12_Rotation_Test"`.
  - Xoay máy sang ngang (`user_rotation: 1`): Màn hình vẫn ở `ChatRoomScreen`, bản nháp còn nguyên vẹn. Ảnh: `gap_fix_bug12_landscape.png`.
  - Xoay máy về dọc (`user_rotation: 0`): Màn hình vẫn ở `ChatRoomScreen`, bản nháp còn nguyên vẹn. Ảnh: `gap_fix_bug12_portrait.png`.
  - Bấm gửi tin nhắn: Tin nhắn được gửi lên Ktor backend, lưu vào PostgreSQL `messages` (id: 1), trạng thái hiển thị "Đã gửi".

---

### BUG-13: Đăng xuất không thu hồi Access Token ngay lập tức (JWT Stateless)
- **Mức độ:** **MEDIUM / SECURITY** (Lỗ hổng bảo mật phiên).
- **Trạng thái:** **TẠM HOÃN THEO YÊU CẦU PHÊ DUYỆT (Giữ nguyên mã nguồn production)**.
- **Đánh giá kiến trúc chi tiết:**
  - *Bản chất thiết kế:* JWT Access Token được thiết kế theo mô hình **Stateless** với thời hạn ngắn (15 phút). Refresh Token có thời hạn dài (30 ngày) và được quản lý **Stateful** trong bảng `sessions` của PostgreSQL.
  - Khi gọi `POST /auth/logout`, server cập nhật `revoked_at = NOW()` trong bảng `sessions`, hủy ngay lập tức khả năng cấp lại token của Refresh Token.
  - *Đánh giá giải pháp Blacklist In-Memory:*
    1. **Backend Restart:** Toàn bộ bộ nhớ blacklist bị xóa trắng khi server khởi động lại.
    2. **Multi-instance Scaling:** Nếu hệ thống chạy nhiều worker/node, blacklist in-memory không đồng bộ được giữa các node nếu thiếu Redis/distributed cache.
    3. **Session ID Validation qua DB:** Nếu mỗi request REST JWT phải query PostgreSQL để kiểm tra `sessions.revoked_at`, lợi ích phi tập trung (stateless) của JWT sẽ mất hoàn toàn, tạo bottleneck I/O cho cơ sở dữ liệu.
  - *Kết luận & Khuyến nghị:*
    - Thời hạn sống của Access Token là 15 phút, nằm trong ngưỡng an toàn tiêu chuẩn của hệ thống OAuth2/OIDC.
    - Sau khi Refresh Token bị thu hồi, phiên sẽ hoàn toàn chấm dứt tối đa sau 15 phút.
    - Giữ nguyên thiết kế hiện tại, không sửa code để tránh rủi ro phá vỡ hiệu năng và kiến trúc của đồ án.
