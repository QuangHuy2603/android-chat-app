# Đăng nhập demo trên A71

## Bước 1 — Mở credentials riêng

Trong PowerShell:

```powershell
notepad.exe 'C:\Users\huy\AppData\Local\AndroidChatQA\manual-demo-accounts\credentials.json'
```

Tìm record username demo01. Dùng **email** demo01@example.invalid ở ô đăng nhập email của app và password tương ứng trong file. Username demo01 dùng để người khác tìm kiếm, không thay email ở form login. Không gõ tên field password hoặc chữ PASS làm mật khẩu. Phase 9B đã đổi cả mười tài khoản sang mật khẩu chung do chính chủ xác nhận; xem giá trị hiện tại trong file riêng. Mật khẩu phân biệt hoa/thường.

Muốn đổi tài khoản, tìm đúng record demo02…demo10 và dùng email/password cùng record. Tất cả đã Auth API login PASS, không cần tự đăng ký lại cùng email.

## Bước 2 — Môi trường

Health trên PC phải UP/database UP:

```powershell
Invoke-RestMethod http://127.0.0.1:18080/health
$adb = 'C:\Users\huy\AppData\Local\Android\Sdk\platform-tools\adb.exe'
& $adb devices -l
& $adb -s R58N221253X reverse tcp:18080 tcp:18080
& $adb -s R58N221253X reverse --list
```

Sau mỗi lần bật máy, cách nhanh nhất là nhấp đúp `START_QA.cmd` trong thư mục mobile-main, chờ BACKEND UP / DATABASE UP và READY rồi mở Android Chat. Script khởi động riêng QA 18080/DB55484 và thiết lập USB reverse. Xem [hướng dẫn sau reboot](../manual/START_AFTER_REBOOT.md). A71 cần trạng thái device; tự mở khóa/chấp nhận USB debugging nếu có, không gửi PIN vào chat.

## Bước 3 — Bắt đầu kiểm tay

1. Mở launcher **Android Chat chính**, không mở MEDIA debug hoặc test runner.
2. Nếu còn QA user cũ đang đăng nhập: logout bằng UI; không clear data/uninstall. Nếu thấy tài khoản cá nhân, dừng và tự quyết định trước khi thao tác dữ liệu.
3. Login email demo01@example.invalid và password record demo01.
4. Profile phải là Demo User 01; user ID QA 17. Chat/friends hiện phụ thuộc dữ liệu QA đã tạo khi kiểm thủ công; không cần seed hoặc đăng ký lại tài khoản.
5. Bắt đầu checklist docs/qa/manual/MANUAL_QA_ROADMAP.md: các case đăng nhập/list/profile trước; cần peer thì mở PC client demo02 theo hướng dẫn riêng.
6. Khi cần kiểm đăng ký mới, dùng identity QA mới do chính chủ chọn; không đăng ký lại demo01–demo10 vì đã tồn tại.
7. Sau mỗi lỗi, ghi case/steps/screenshot đã che mật khẩu. Không gửi file credentials cho Agent.

## Phone/OTP — hướng dẫn cho lượt sau, CHƯA thực hiện

Tất cả 10 user hiện chưa có phone, chưa verified, discoverability OFF. Không tự bật.

Nếu muốn kiểm dev/test phone, xác nhận Backend đang APP_ENV=test với PHONE_VERIFICATION_DEV_ENABLED=true, provider development không gửi SMS ra ngoài. Chỉ sau đó có thể dùng ví dụ tổng hợp dạng E.164 `+12025550101` cho demo01, `+12025550102` cho demo02. Phần 555-0100…0199 là dải fictitious/non-working theo [NANPA](https://nanpa.com/numbering/555-line-numbers); đây là dữ liệu QA, không phải sở hữu một số điện thoại thật và không dùng để gọi/SMS.

Yêu cầu code từ đúng phone-verification flow dev/test; code thay đổi theo request, không có code cố định. Không chụp/log code. Nhập sai một lần rồi code đúng nếu UI hỗ trợ. Nếu UI không hiển thị/nhận được code dev, ghi BLOCKED và nhờ Agent hướng dẫn kênh QA riêng; không chỉnh DB để đánh dấu verified. Chỉ khi chủ động test discoverability mới bật bằng UI sau verify, rồi kiểm OFF/ON bằng peer. Không dùng dev flow để tuyên bố SMS production PASS.

DocumentsUI A71 vẫn là blocker chọn file đã ghi Phase 8. Không reset/rollback/cấp quyền đặc biệt để cố tiếp tục; media instrumentation PASS không thay manual picker PASS.
