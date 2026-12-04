
# Android Chat Application

> Bản QA đang được ổn định trên branch `codex/stable-local-qa`. Xem [báo cáo hiện tại](docs/qa/stable_local/READINESS.md) trước khi dùng các báo cáo QA cũ. APK/backend phải được build cùng source; gọi nhóm và FCM trên thiết bị chỉ được nghiệm thu khi có bằng chứng thực tế.

Đồ án cuối kỳ môn Lập trình di động Android.

AI disclosure (2026-12-04): Codex hỗ trợ sửa đồng bộ CHAT, quyền forward media, danh bạ/Retry, voice playback, vòng đời REST/WebSocket cuộc gọi, shared WebRTC capture, foreground service, FCM và regression tests. Nhóm cần review các thay đổi liên module và giải thích được trước khi merge. Không tạo commit hoặc lịch sử đóng góp thay thành viên.

## 1. Công nghệ sử dụng

- Android: Kotlin + Jetpack Compose
- UI: Material 3
- Architecture: MVVM + Repository
- Backend: Kotlin + Ktor (Netty + WebSocket + ContentNegotiation + JWT)
- Database: PostgreSQL (có fallback `InMemoryChatRepository` cho unit/integration test CHAT; các route AUTH dùng PostgreSQL hoặc `InMemoryAuthRepository` trong test)
- Realtime: WebSocket (`/ws/chat`)
- Local Cache: Android `SQLiteOpenHelper` (`SqliteChatLocalCache`) & Encrypted Session Store (`AuthSessionStore`)
- Version Control: Git & GitHub

## 2. Thành viên

| Thành viên | Module |
|---|---|
| Đinh Công Huy | AUTH |
| Nguyễn Quang Huy | MEDIA / CALLS |
| Xuân Hoàng | CHAT |

## 3. Cấu trúc repository

- `android-app/`: Android Studio Project (Jetpack Compose, MVVM, AUTH/Contacts, CHAT/Groups, `SqliteChatLocalCache`, `OkHttpChatWebSocketClient`)
- `backend/`: Ktor Backend (`Application.kt`, AUTH/users, CHAT/groups, `migrations/`)
- `docs/`: Tài liệu kỹ thuật (`api-contract.md`, báo cáo D31–D40 của các module)
- `AGENTS.md`: Quy tắc dành cho AI Agent

## 4. Cách chạy Backend & Android

### 4.1. Chạy Backend (Ktor)

Yêu cầu: JDK 17+, (tùy chọn) PostgreSQL 15+ với các file migration trong `backend/migrations/`.

Cấu hình biến môi trường (tham khảo `backend/.env.example`):
- `JWT_SECRET` (khóa bí mật JWT, mặc định có giá trị dev nếu chưa set)
- `DB_URL`, `DB_USER`, `DB_PASSWORD` (nếu bỏ trống `DB_URL`, server tự chạy chế độ `InMemoryChatRepository` phục vụ test/demo nhanh)

Chạy server và unit/integration test trên Windows:

```powershell
cd backend
.\gradlew.bat test --no-daemon
.\gradlew.bat run --no-daemon
```

### 4.2. Chạy Android

Yêu cầu: Android Studio, Android SDK (API 35), JDK 17+.

Thực hiện:

1. Mở thư mục `android-app/` bằng Android Studio hoặc chạy qua terminal.
2. Backend URL mặc định cho debug emulator là `http://10.0.2.2:8080`. Đổi URL bằng Gradle property `AUTH_API_BASE_URL` (debug chỉ cho phép HTTP với `10.0.2.2`, `127.0.0.1`, `localhost`; mọi URL khác phải dùng HTTPS).
3. Trên Windows, build APK debug và chạy unit test:

```powershell
cd android-app
.\gradlew.bat testDebugUnitTest assembleDebug --no-daemon "-Djava.net.preferIPv4Stack=true"
```

4. Chọn emulator (`10.0.2.2:8080` trỏ tới localhost) hoặc thiết bị thật cùng mạng LAN để chạy ứng dụng.

Compose UI test trên emulator/thiết bị đang kết nối:

    .\gradlew.bat connectedDebugAndroidTest

## 5. Backend và migration

- Yêu cầu JDK 21 cho backend. Chạy từ PowerShell:

      cd backend
      .\gradlew.bat run

- Trước khi chạy các route cần dữ liệu, cấu hình `DB_URL`, `DB_USER` và `DB_PASSWORD` trong môi trường local. `DB_URL` dùng dạng JDBC, ví dụ `jdbc:postgresql://localhost:5432/android_chat`. Nếu thiếu `DB_URL`, server vẫn khởi động nhưng không tạo PostgreSQL pool; `/health` báo `NOT_CONFIGURED` và thao tác AUTH cần database không dùng được.
- Cấu hình `JWT_ISSUER`, `JWT_AUDIENCE` và `PORT` nếu cần giá trị khác mặc định. `JWT_SECRET` có secret development fallback khi `APP_ENV=dev` hoặc `test`; production yêu cầu secret được cấp qua môi trường. Không commit giá trị bí mật.
- Các migration hiện có phải áp dụng thủ công theo thứ tự V001–V006 trong `backend/migrations/`. Gradle chưa cấu hình migration runner/ledger; không chạy lại các migration trên cơ sở dữ liệu đã có dữ liệu nếu chưa kiểm tra schema.
- Chạy kiểm thử backend bằng `cd backend` rồi `.\gradlew.bat test`. Các Ktor route tests hiện dùng repository in-memory, không thay thế kiểm thử PostgreSQL.

OTP/password recovery chưa kết nối SMS provider vì nhóm chưa chọn dịch vụ. Để kiểm thử riêng luồng đăng ký số điện thoại trong máy local, có thể đặt `APP_ENV=dev` và `PHONE_VERIFICATION_DEV_ENABLED=true`; API chỉ trả mã thử nghiệm khi cờ này bật trong `dev` hoặc `test`. Không bật cờ này trong production. Production trả `503 PHONE_VERIFICATION_UNAVAILABLE` cho tới khi nhóm tích hợp SMS provider thật.
Luồng email/password hiện thực được dùng cho giai đoạn auth-foundation.

## 6. Giao diện thiết kế

Google Stitch:
https://stitch.withgoogle.com/projects/11111923560284449667

## 7. Quy trình làm việc nhóm

- Mỗi thành viên làm việc trên feature branch riêng.
- Không push trực tiếp vào main khi chưa review.
- Mỗi chức năng phải có commit và Pull Request rõ ràng.
- Tuân thủ AGENTS.md và kế hoạch 40 ngày.

## 8. Trạng thái dự án & Hạn chế đã biết

- **AUTH (Đinh Công Huy):** Đăng ký/đăng nhập email, session JWT/refresh có thể thu hồi, tìm kiếm/tra cứu SĐT, bạn bè, chặn, cài đặt ngôn ngữ VI/EN và theme. OTP provider thực và rate limiting tổng quát chưa triển khai.
- **CHAT (Xuân Hoàng):** Hoàn thiện backend Ktor REST/WebSocket, SQL migrations, Android UI/ViewModels, `SqliteChatLocalCache` và bộ test JVM/Ktor D01–D40.
- **MEDIA (Nguyễn Quang Huy):** Hoàn thiện picker/upload/download boundary, voice, batch attachment, sticker, vị trí, wallpaper và call signaling/state POC ở mức local source/build/test. WebRTC media thật, FCM provider, TURN/NAT, group media chưa claim hoàn thành (xem `docs/media-foundation.md`).
- **Tích hợp & kiểm thử thực địa:** Cần chạy PostgreSQL live với các file migration và kiểm thử chéo trên thiết bị Android thật.
## 9. Nguồn tham khảo và AI

Nhóm sử dụng các tài liệu và repository công khai
để nghiên cứu kỹ thuật.

Việc sử dụng công cụ AI phải được khai báo trong README hoặc báo cáo theo rubric. Mỗi thành viên chịu trách nhiệm hiểu và giải thích mã nguồn mình đóng góp:
- **AUTH (`feature/auth-email`):** AI hỗ trợ tạo và rà soát một phần mã AUTH, kiểm thử, tài liệu bàn giao, báo cáo và slide AUTH.
- **MEDIA (`feature/media-foundation`):** Source MEDIA Android/backend, MEDIA tests và tài liệu `docs/media-foundation.md` được xây dựng với hỗ trợ AI/Copilot trong task MEDIA D01–D40.
- **CHAT (`feature/chat-realtime`):** AI hỗ trợ triển khai và rà soát backend/Android CHAT, bộ test D01–D40 và tài liệu `docs/chat-d31-d35-report.md`, `docs/chat-d36-d40-handover.md`.
- **FINAL FIX (16/11/2026):** Codex hỗ trợ rà soát và sửa lỗi backend block/phone verification/session checks, Android token/WebSocket/lint/resources, bổ sung automated regressions và QA reports trong `docs/qa/final_fix/`. Nhóm cần review và hiểu các thay đổi trước khi tích hợp/nộp.
- **PHASE 7 (16/11/2026):** Codex hỗ trợ sửa tên direct conversation theo peer của viewer, regression PostgreSQL/Android và instrumentation tin dài trên A71. Evidence, giới hạn SAF hệ thống và kết quả thực tế nằm trong `docs/qa/device_e2e_agent/phase7/`.
- **PHASE 8 (16/11/2026):** Codex hỗ trợ diagnostics DocumentsUI chỉ đọc, provider/Activity QA trong APK kiểm thử và media integration JPEG/PNG/PDF/TXT qua production repository trên A71. Không đổi production picker; device integration PASS không thay thế full picker/UI E2E đang BLOCKED. Báo cáo và evidence: `docs/qa/device_e2e_agent/phase8/`.

- **AUTH UI FIX (16/11/2026):** Codex hỗ trợ bỏ Login/Register toggle, thêm text navigation/IME scroll, sửa đăng ký không auto-login, bổ sung unit và A71 UI/API regressions. Xem `docs/qa/auth_ui_fix/`.

- **UI-03:** Codex hỗ trợ thống nhất Light/Dark qua theme/store hiện có, semantic tokens/system bars và regression A71 chỉ render, không mic/camera/call. Audit, giới hạn và bằng chứng: `docs/qa/ui_theme_consistency/`.


UI-04: AI hỗ trợ sửa session/account isolation, Contacts A–Z/direct/unfriend, public search và text password visibility trong phạm vi giao việc. Source và tests do nhóm cần review; kết quả thật, loại evidence và giới hạn nằm trong docs/qa/ui04_contacts_search/. Không tạo commit/history hoặc điểm rubric thay cho đóng góp nhóm.


### Khởi động QA sau khi mở máy tính

Cắm điện thoại USB và nhấp đúp `START_QA.cmd` ở project root; chờ `BACKEND UP / DATABASE UP` và `READY`, rồi mở Android Chat. Hướng dẫn và giới hạn USB/LAN: [START_AFTER_REBOOT.md](docs/qa/manual/START_AFTER_REBOOT.md). Launcher chỉ dùng QA 18080/55484 hiện có, không tạo lại dữ liệu. AI hỗ trợ viết launcher/hướng dẫn; không sửa source nghiệp vụ.


UI-05: AI hỗ trợ thay password text toggle bằng Material eye icons, dùng authenticated displayName/username cho chat header và thêm regression/identity guards. Không đổi Backend API/DB hay UI-04 session architecture. Evidence và giới hạn: docs/qa/ui05_auth_header/.


UI-06: AI hỗ trợ UnifiedSearchScreen chung cho Chat/Contacts, route state retention và per-user Recent public references. Không thêm Backend/schema/history endpoint hay sửa media/call logic. Evidence thật, phân loại live/render/unit và giới hạn: docs/qa/ui06_unified_search/.

AI hỗ trợ bổ sung luồng lời mời kết bạn: WebSocket/FCM offline, điều hướng thông báo, badge đếm lời mời đến và thời gian tương đối VI/EN. Contract và giới hạn kiểm thử: `docs/api-contract.md`, `docs/qa/friend_requests.md`.

AI hỗ trợ sửa khôi phục phiên offline, tên người gửi trong thông báo và inset/bottom sheet màn chat. Lượt sửa này chỉ cập nhật code và test hồi quy, không build APK theo yêu cầu; xem `docs/qa/offline_notifications_insets.md`.

AI hỗ trợ bổ sung Snackbar ghim/bỏ ghim, đồng bộ nền cuộc trò chuyện qua backend/WebSocket, trạng thái hồ sơ trống và cập nhật biệt danh bằng StateFlow. Chỉ sửa code/test, chưa build hoặc chạy thiết bị; xem `docs/qa/chat_experience.md`.

AI hỗ trợ sửa các mục cuộc gọi 11–16: tên/biệt danh người gọi, timeout/cuộc gọi nhỡ, thẻ cuộc gọi trong chat, reset signaling và vòng đời renderer/WebRTC. Có migration mới V011; chưa áp dụng DB, chưa build APK hoặc chạy test/thiết bị ở lượt sửa này. Xem `docs/qa/call_experience.md`.

AI hỗ trợ các mục 17–23: gộp chọn/gửi ảnh, chụp ảnh/quay video, thời gian tìm kiếm, presence bạn bè và khi app vào nền, mô tả media và nút thao tác tin nhắn. Chỉ cập nhật source/test/tài liệu; chưa build APK hoặc chạy test/thiết bị. Chi tiết và giới hạn: [media_experience.md](docs/qa/media_experience.md).

AI hỗ trợ sửa 6 mục Nhóm: token hiện hành/retry 401, sự kiện hệ thống, giao diện và nhật ký gọi nhóm, người đã xem, đổi tên/chuyển nhóm trưởng. Chưa build APK, chạy test hoặc xác minh trên thiết bị; báo cáo và giới hạn đồng bộ: [group_experience.md](docs/qa/group_experience.md).

AI hỗ trợ các cải tiến QR/hồ sơ/thông báo: CameraX + ZXing quét camera/ảnh, sao chép/chia sẻ QR, nhãn quyền riêng tư và tùy chọn thông báo chat riêng/nhóm áp dụng cả foreground. Chỉ sửa source/test/tài liệu; chưa build APK hoặc chạy test/thiết bị. Xem [qr_profile_notifications.md](docs/qa/qr_profile_notifications.md).

AI hỗ trợ sửa ba lỗi còn lại sau review: token refresh lỗi mạng trong thao tác UI, WebSocket dừng reconnect và gọi nhóm tự đóng khi khôi phục. Chưa build APK hoặc chạy test/thiết bị ở lượt sửa này; xem [session_recovery_followup.md](docs/qa/session_recovery_followup.md).

AI hỗ trợ sửa tiếp reconnect gọi nhóm: yêu cầu OFFER mới từ peer và dọn membership khi join trả muộn sau thao tác rời. Bốn kiểm tra JVM đạt; chưa build APK, chạy bộ test đầy đủ hoặc kiểm tra thiết bị. Cần tích hợp Android/backend cùng nhau; xem [group_recovery_followup.md](docs/qa/group_recovery_followup.md).
