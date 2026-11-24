# Nhật ký thay đổi mã nguồn

Phạm vi: source Android, backend Kotlin, test và tài liệu trong `mobile-main`. Không có thay đổi DB đang chạy, Git history, `.env`, credential, APK cài trên thiết bị hay media capture.

## Backend

- `backend/src/main/kotlin/vn/edu/hcmute/androidchat/backend/chat/ChatRepository.kt`: repository hỗ trợ kiểm tra block giữa hai user ở cả Postgres và in-memory implementation.
- `backend/src/main/kotlin/vn/edu/hcmute/androidchat/backend/auth/AuthService.kt`: API/service kiểm tra block pair; thêm phone normalization/update verified number và rate limit phone lookup.
- `backend/src/main/kotlin/vn/edu/hcmute/androidchat/backend/chat/ChatRoutes.kt`: kiểm quyền trước khi tạo direct conversation/forward direct message.
- `backend/src/main/kotlin/vn/edu/hcmute/androidchat/backend/chat/ChatWebSocketRoutes.kt`: từ chối direct WS send khi cặp user bị block; giới hạn frame ở 256 KiB tại Ktor wiring.
- `backend/src/main/kotlin/vn/edu/hcmute/androidchat/backend/Application.kt`: truyền callback block; bỏ qua block callback chỉ trong dev/test in-memory không auth override; production session validation không bị bỏ qua khi không cấu hình DB và fail-closed.
- `backend/src/main/kotlin/vn/edu/hcmute/androidchat/backend/auth/PhoneVerificationService.kt`: adapter OTP `SecureRandom`, in-memory; code chỉ trả về khi `APP_ENV=dev|test` và `PHONE_VERIFICATION_DEV_ENABLED=true`; hết hạn 5 phút, tối đa 5 lần thử, 3 request/user/15 phút.
- `backend/src/main/kotlin/vn/edu/hcmute/androidchat/backend/common/AppConfig.kt`, `auth/AuthRepository.kt`, `auth/AuthRoutes.kt`: config guard, lưu verified E.164, API request/verify và lỗi chuẩn. Endpoint additive; không đổi phá vỡ endpoint hiện hữu.
- `backend/src/test/kotlin/vn/edu/hcmute/androidchat/backend/BlockedDirectMessagingTest.kt`, `PhoneVerificationRoutesTest.kt`, `AppConfigTest.kt`, `DevServerTest.kt`, `AuthRoutesTest.kt`: negative/positive regressions, production fail-closed, phone privacy assertion và harness teardown-safe.

## Android

- `android-app/gradle/libs.versions.toml`, `android-app/app/build.gradle.kts`: `desugar_jdk_libs`/core-library desugaring để minSdk 24 dùng `java.time`.
- `android-app/app/src/main/java/vn/edu/hcmute/androidchat/MainActivity.kt`: loại `runBlocking` khỏi `tokenAccessor`, token callback bất đồng bộ; localize Toast/fallback/notification text.
- `.../feature/chat/data/OkHttpChatWebSocketClient.kt`, `WebSocketReconnectTokenResolver.kt`: token mới cho mỗi kết nối, refresh tối đa một lần sau 401, dừng khi lỗi auth, giới hạn reconnect và bỏ callback từ socket cũ.
- `.../feature/chat/ui/ChatTimeFormatter.kt`, `.../feature/chat/data/HttpPushTokenClient.kt`, `.../feature/media/data/HttpMediaUploadService.kt`: locale theo thời điểm format và suspend token providers.
- `.../feature/contacts/data/ContactsRepository.kt`, `.../feature/contacts/viewmodel/ContactsViewModel.kt`, `.../feature/contacts/ui/ContactsSearchScreen.kt`: enrollment/verify E.164 trong Contacts; OTP dev được gắn nhãn rõ.
- `android-app/app/src/main/res/values/strings.xml`, `values-vi/strings.xml`, `src/debug/res/values-vi/media_debug_strings.xml`: English/Vietnamese cho UI và debug resources.
- `.../feature/chat/notification/ChatNotificationManager.kt`: importance constant hợp lệ.
- `android-app/app/src/test/.../ContactsRepositoryTest.kt`, `ContactsViewModelTest.kt`, `WebSocketReconnectTokenResolverTest.kt`, `OkHttpChatWebSocketClientTest.kt`: API OTP và fake transport regressions.
- `android-app/local.properties`: sửa escape `sdk.dir` cho checkout này để Gradle đọc đúng Windows SDK path; đây là local machine config, không đưa vào bộ nộp.

## Contract và tài liệu

- `docs/api-contract.md`: mô tả endpoint OTP/response, discovery privacy và throttling.
- `README.md`: nêu provider SMS production còn thiếu, cờ OTP dev/test, AI disclosure và các migrations V001–V006 chạy theo hướng dẫn thủ công.
- Các tài liệu mới trong thư mục `docs/qa/final_fix/` ghi evidence và giới hạn; báo cáo audit trước đó được giữ nguyên.

## Lưu ý phạm vi

`mobile-main` không phải Git working tree. Vì vậy danh sách trên là inventory của thay đổi trong phiên làm việc, không phải Git diff có thể kiểm toán; không được dùng để suy ra tác giả cá nhân. APK debug không phải release-signed artifact.
