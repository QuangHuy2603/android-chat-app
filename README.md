# Android Chat Application (`android-chat-app`)

Đồ án cuối kỳ môn **Lập trình di động Android** — Trường Đại học Công nghệ Kỹ thuật TP.HCM (HCMUTE).

## 1. Công nghệ sử dụng

- **Android:** Kotlin, Jetpack Compose, Material 3, MVVM + `StateFlow` + Repository
- **Backend:** Kotlin, Ktor (Netty, WebSocket `/ws/chat`, ContentNegotiation, JWT)
- **Cơ sở dữ liệu:** PostgreSQL 16 (migrations `V001`–`V013` trong `backend/migrations/`, kèm fallback in-memory cho unit test)
- **Lưu trữ & Bảo mật local:** `SQLiteOpenHelper` (`SqliteChatLocalCache`), `AuthSessionStore` (Android Keystore AES-GCM)
- **Realtime & Thông báo:** WebSocket `/ws/chat`, Firebase Cloud Messaging (`google-services.json` & Firebase Admin SDK)
- **Gọi thoại / Video:** Google WebRTC (`io.getstream:stream-webrtc-android`) hỗ trợ 1-1 & Group Call

## 2. Thành viên & Phân công

| Thành viên | Git Author | Module phụ trách |
|---|---|---|
| Đinh Công Huy | `huydc7` | **AUTH** — Đăng ký/đăng nhập, JWT/session, khôi phục mật khẩu, danh bạ/tra cứu SĐT E.164, kết bạn, chặn 2 kênh, hồ sơ cá nhân & quyền riêng tư, QR profile, theme Light/Dark & đa ngôn ngữ VI/EN |
| Xuân Hoàng | `Tran Xuan Hoang` / `xuanhoangtr` | **CHAT** — Chat 1-1, chat nhóm, quản lý thành viên, WebSocket realtime, offline SQLite cache, phân trang cursor, reaction/reply/forward/pin/recall, tìm kiếm hợp nhất, xóa lịch sử cục bộ |
| Nguyễn Quang Huy | `QuangHuy2603` | **MEDIA & CALLS** — SAF picker & kiểm tra magic bytes/MIME, upload/download streaming, voice message, batch attachment, chia sẻ vị trí, sticker, hình nền hội thoại, FCM push, WebRTC 1-1 & Group Call |

## 3. Cấu trúc repository

- `android-app/`: Dự án Android (Kotlin + Jetpack Compose)
- `backend/`: Backend Ktor Netty (`Application.kt`, `auth/`, `chat/`, `groups/`, `media/`, `migrations/`)
- `docs/`: Tài liệu kỹ thuật (`api-contract.md`, tài liệu D21–D40 các module, `screenshots/`, `submission/`)

## 4. Hướng dẫn chạy Backend & Android

### 4.1. Chạy Backend (Ktor)

Yêu cầu: JDK 21, PostgreSQL 15+ (áp dụng tuần tự các file SQL trong `backend/migrations/` từ `V001` đến `V013`).

Cấu hình biến môi trường (tham khảo `backend/.env.example`):
- `DB_URL` (ví dụ `jdbc:postgresql://localhost:5432/android_chat`), `DB_USER`, `DB_PASSWORD`
- `JWT_SECRET`, `JWT_ISSUER`, `JWT_AUDIENCE`, `PORT` (mặc định `8080`)
- `MEDIA_ENABLED=true` (nếu bật upload/download media)

```powershell
cd backend
.\gradlew.bat test --no-daemon
.\gradlew.bat run --no-daemon
```

### 4.2. Chạy Android

Yêu cầu: Android Studio, Android SDK (API 35), JDK 17+.

1. Mở `android-app/` bằng Android Studio hoặc chạy qua terminal.
2. Backend URL mặc định cho debug emulator là `http://10.0.2.2:8080`. Khi chạy máy thật qua cáp USB, dùng `adb reverse tcp:8080 tcp:8080` với `AUTH_API_BASE_URL=http://127.0.0.1:8080` (hoặc HTTPS cho URL khác).
3. Build APK debug và chạy unit test trên Windows:

```powershell
cd android-app
.\gradlew.bat testDebugUnitTest assembleDebug --no-daemon "-Djava.net.preferIPv4Stack=true"
```

## 5. Khai báo sử dụng AI

Nhóm sử dụng công cụ AI hỗ trợ trong quá trình phát triển, rà soát lỗi, viết unit/integration test và tổng hợp tài liệu kỹ thuật. Toàn bộ mã nguồn tích hợp đều được các thành viên kiểm tra, chạy thử và chịu trách nhiệm giải trình khi bảo vệ đồ án.
