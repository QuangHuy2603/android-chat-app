# DANH SÁCH KIỂM TRA CHUẨN BỊ DEMO VÀ BẢO VỆ ĐỒ ÁN (DEMO CHECKLIST)

> **Dự án:** Android Chat Application  
> **Thời điểm cập nhật:** 16/11/2026 (Cập nhật sau Phase 4 Bug Fix & Real Device Regression)  
> **Thiết bị thật đã xác thực:** Samsung Galaxy A71 (`SM-A715F`), Android 11 (API 30)  
> **Mục tiêu:** Đảm bảo buổi demo trực tiếp trước Giảng viên diễn ra mượt mà, không gặp lỗi gián đoạn mạng, lỗi cơ sở dữ liệu hay crash ứng dụng.

---

## 1. HƯỚNG DẪN XỬ LÝ KHẨN CẤP TRƯỚC KHI NỘP BÀI (GIT & PACKAGING)

### A. Khắc phục BUG-10 (Lệch 110 files giữa Git và mã nguồn)
Trước khi đóng gói file ZIP nộp cho Giảng viên:
- Nhóm cần tổ chức commit theo tác giả hoặc tích hợp cẩn thận, không commit đè toàn bộ dưới 1 tên để tránh làm lệch tỷ lệ đóng góp cá nhân (0.9 - 1.1) theo rubric.

---

## 2. CHECKLIST CHUẨN BỊ MÔI TRƯỜNG TRƯỚC BUỔI DEMO (30 PHÚT TRƯỚC GIỜ G)

### A. Lựa chọn Chế độ chạy Backend

#### Phương án 1: Chế độ Production với PostgreSQL Docker (Đã kiểm thử thực tế đạt 100%)
1. Khởi động Docker container PostgreSQL 16 (Cổng `5432`):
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
2. Đảm bảo database `android_chat` đã chạy đủ 6 migration trong `backend/migrations/` (15 bảng).
3. Khởi động backend Ktor:
   ```powershell
   cd D:\HCMUTE\LapTrinhDiDong\mobile-main\backend
   $env:DB_URL = "jdbc:postgresql://127.0.0.1:5432/android_chat"
   $env:DB_USER = "chat_test_admin"
   $env:DB_PASSWORD = "ChatSecurePass2026!"
   $env:JWT_SECRET = "dev-secret-key-for-local-demo-do-not-leak"
   $env:MEDIA_ENABLED = "true"
   $env:MEDIA_STORAGE_DIR = "storage/media-dev"
   .\gradlew.bat run --no-daemon
   ```
4. Kiểm tra `http://127.0.0.1:8080/health` -> đảm bảo `"status": "UP"`, `"database": "UP"`.

#### Phương án 2: Chế độ In-Memory Dev Server (Dự phòng khẩn cấp khi không có Docker/PostgreSQL)
Nếu Docker hoặc PostgreSQL gặp sự cố, sử dụng kịch bản In-Memory dev server:
```powershell
cd D:\HCMUTE\LapTrinhDiDong\mobile-main\backend
.\gradlew.bat test --tests "vn.edu.hcmute.androidchat.backend.DevServerTest.runLiveDevServer" --no-daemon
```
Server sẽ chạy trên cổng `8080` với tài khoản test mà không phụ thuộc vào PostgreSQL.

---

### B. Thiết lập Điện thoại thật qua Cáp USB (Đã xác minh thành công trên Samsung Galaxy A71)
1. Cắm cáp USB nối điện thoại vào máy tính Windows.
2. Trên điện thoại, bật **"Gỡ lỗi USB" (USB Debugging)** trong Cài đặt nhà phát triển.
3. Mở PowerShell trên máy tính và kiểm tra kết nối thiết bị:
   ```powershell
   adb devices -l
   ```
4. **LỆNH BẮT BUỘC ĐỂ KẾT NỐI VỚI BACKEND TRÊN MÁY TÍNH:**
   ```powershell
   adb reverse tcp:8080 tcp:8080
   adb reverse --list
   ```
   *Giải thích:* Lệnh này ánh xạ cổng 8080 trên điện thoại về cổng 8080 của máy tính. Nhờ đó APK debug trỏ về `http://127.0.0.1:8080` sẽ kết nối thẳng vào server trên máy tính mà không bị lỗi chính sách bảo mật mạng (Cleartext HTTP).

5. **Lưu ý về bàn phím & Samsung Pass Autofill:**
   - Khi form đăng nhập hiện popup Samsung Pass Autofill, bấm nút **Back** một lần để đóng popup.
   - Chuyển bàn phím sang chế độ tiếng Anh khi gõ email và mật khẩu để tránh bị bộ gõ tiếng Việt (Telex) làm sai lệch ký tự.

---

### C. Chuẩn bị Tài khoản Demo có sẵn
- **Tài khoản A (Dùng trên Điện thoại thật):**
  - Email: `client_a@example.com`
  - Mật khẩu: `password12345`
  - Tên hiển thị: `Client A (Phone)`
- **Tài khoản B (Dùng trên Client B trên máy tính):**
  - Email: `client_b@example.com`
  - Mật khẩu: `password12345`
  - Tên hiển thị: `Client B (Tester)`
- **Tài khoản C (Tài khoản thứ 3 để test tạo nhóm):**
  - Email: `client_c@example.com`
  - Mật khẩu: `password12345`
  - Tên hiển thị: `Client C (Tester)`

---

## 3. KỊCH BẢN THỰC THI DEMO CHUẨN (10 - 15 PHÚT)

### Phần 1: Quản lý tài khoản & Danh bạ / Kết bạn (Đinh Công Huy)
1. **Đăng nhập & Validation:**
   - Mở ứng dụng trên điện thoại thật.
   - Nhập email sai hoặc mật khẩu ngắn (< 10 ký tự) -> Chỉ rõ thông báo lỗi inline.
   - Nhập đúng `client_a@example.com` / `password12345` -> Đăng nhập thành công, vào màn hình chính `Chats`.
2. **Danh bạ & Kết bạn:**
   - Mở tab `Danh bạ`.
   - Xem danh sách lời mời kết bạn đến từ Client B.
   - Bấm `Chấp nhận` -> Trở thành bạn bè ngay lập tức.
3. **Cài đặt cá nhân & Đa ngôn ngữ:**
   - Vào tab `Cá nhân`.
   - Đổi tên hiển thị / bio -> Bấm lưu thay đổi.
   - Tại mục `Ngôn ngữ ứng dụng`, chọn `English` -> Toàn bộ giao diện lập tức chuyển sang tiếng Anh ("My profile", "Change avatar", "Sign out").
   - Chọn lại `Tiếng Việt` để khôi phục tiếng Việt.

### Phần 2: Chat 1-1, Chat nhóm & Xoay màn hình (Xuân Hoàng)
1. **Chat trực tiếp 1-1:**
   - Mở phòng chat `Direct 1000` với Client B.
   - Nhập tin nhắn trên điện thoại thật và bấm `Gửi` -> Tin nhắn xuất hiện bên phải với trạng thái "Đã gửi".
   - Client B (PC) gửi tin nhắn phản hồi:
     ```powershell
     python docs/qa/client_b_sim.py
     ```
   - Tin nhắn phản hồi từ Client B lập tức xuất hiện bên trái màn hình điện thoại qua WebSocket.
2. **Tạo nhóm trò chuyện:**
   - Bấm nút Floating Action Button `Tạo nhóm`.
   - Nhập tên nhóm: `"Nhóm Đồ Án Di Động"`.
   - Chọn tối thiểu 2 bạn bè trong danh sách (chỉ rõ ràng buộc: nếu chỉ chọn 1 bạn thì nút tạo bị vô hiệu hóa).
   - Bấm `Tạo nhóm` -> Mở ngay phòng chat nhóm mới.
3. **Xoay màn hình (Configuration Changes):**
   - Nhập một đoạn tin nhắn nháp vào ô nhập liệu (ví dụ: `"Ban nhap thu nghiem"`).
   - Xoay ngang màn hình điện thoại (Landscape).
   - *Kết quả đã xác minh (Sau khi fix BUG-12):* Màn hình **giữ nguyên trong phòng chat**, không bị văng về danh sách chat, và **văn bản nháp vẫn được giữ nguyên vẹn 100%**, không bị mất chữ và không bị gửi trùng!
   - Xoay lại màn hình dọc (Portrait) -> Giao diện tự động thích ứng mượt mà.

### Phần 3: Đa phương tiện & Cuộc gọi WebRTC (Nguyễn Quang Huy)
1. **Tệp đính kèm & Đa phương tiện:**
   - Trong phòng chat, bấm icon kẹp ghim `Đính kèm`.
   - Trình bày hỗ trợ Storage Access Framework (ảnh, video, PDF, vị trí tĩnh, nhãn dán sticker).
2. **Tin nhắn thoại (Voice Message):**
   - Giữ icon micro để ghi âm tin nhắn thoại.
   - Nghe lại trước khi gửi và bấm gửi.
3. **Cuộc gọi WebRTC Audio & Video:**
   - Bấm icon Cuộc gọi thoại hoặc Video trên thanh Top Bar.
   - Chỉ rõ dialog xin quyền micro/camera của hệ thống Android (`Cho phép AndroidChat ghi âm?`).
   - Cấp quyền -> Màn hình chuyển vào phòng gọi WebRTC ở trạng thái `JOINED`.
   - Thao tác các nút: Mute Micro, Tắt Camera, và bấm nút đỏ `Rời cuộc gọi` để quay lại phòng chat an toàn.
