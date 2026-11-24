# Mở Android Chat sau khi khởi động lại máy tính

## Cách dùng hằng ngày

1. Bật máy tính, đăng nhập Windows.
2. Cắm điện thoại bằng **cáp USB có truyền dữ liệu**, tự mở khóa. Nếu điện thoại hỏi cho phép USB debugging cho PC này, tự chấp nhận trên máy.
3. Mở thư mục `D:\HCMUTE\LapTrinhDiDong\mobile-main`.
4. Nhấp đúp **START_QA.cmd**. Không cần mở Android Studio hoặc cài lại APK.
5. Chờ thông báo **BACKEND UP / DATABASE UP** và **READY**. Nếu Docker Desktop chưa sẵn sàng, script thử mở Docker Desktop và chờ Engine.
6. Mở ứng dụng **Android Chat** trên điện thoại. Nếu phiên vẫn hợp lệ thì dùng tiếp; nếu app yêu cầu đăng nhập thì dùng tài khoản demo hiện có, không đăng ký lại.
7. Cửa sổ báo READY có thể đóng bằng một phím; Backend tiếp tục chạy ẩn. Giữ máy tính bật và cáp USB kết nối trong lúc dùng môi trường QA.

Mỗi lần tắt máy, Backend Java dừng. USB/ADB reverse cũng cần thiết lập lại sau reboot hoặc mất kết nối USB. PostgreSQL dùng persistent volume nên không phải tạo lại database/tài khoản sau mỗi lần mở máy.

## START_QA.cmd làm gì?

- Kiểm Docker Engine qua context desktop-linux, không thay context mặc định.
- Chỉ kiểm/start container QA có sẵn `android-chat-qa-postgres`, xác minh bind `127.0.0.1:55484` và persistent volume `android_chat_qa_pgdata`.
- Không tạo DB/container/volume mới; không sửa `postgres-android-chat`, `pgdata_android_chat` hoặc DB nhóm.
- Bật Backend build hiện có trên 18080 với đúng `jdbc:postgresql://127.0.0.1:55484/android_chat_qa` và storage QA hiện có. Nếu Backend QA đã chạy và kết nối 55484 thì giữ nguyên, không tạo process trùng.
- Kiểm `/health` cho Backend UP và Database UP.
- Thiết lập `adb reverse tcp:18080 tcp:18080` cho điện thoại USB ở trạng thái device; không điều khiển màn hình, cấp quyền nhạy cảm hoặc đọc dữ liệu cá nhân.
- Mật khẩu DB chỉ đọc từ file private ngoài repository. Lần đầu sao chép file QA hiện hữu sang `%LOCALAPPDATA%\AndroidChatQA\runtime\postgres_password`, thư mục chỉ cấp quyền cho tài khoản Windows hiện tại. Không đổi mật khẩu DB. Backend logs nằm trong thư mục runtime/logs này.
- Không đổi ExecutionPolicy toàn hệ thống; wrapper dùng tùy chọn chỉ cho process PowerShell đang chạy. Không tự cài lại app, xóa data, thay theme hoặc đăng ký tài khoản mới.

## Khi chưa thấy READY

| Thông báo / hiện tượng | Cách làm |
|---|---|
| Docker chưa truy cập được | Mở Docker Desktop, chờ Engine sẵn sàng rồi nhấp START_QA.cmd lại. Lỗi context/permission phải đọc đúng thông báo; không đồng nghĩa Docker Desktop đang tắt. |
| Không có container QA hoặc port/volume không đúng | Dừng theo thông báo, không tự tạo lại hoặc xóa container. |
| Port 18080 đang dùng nhưng không xác minh QA | Không kill process/đổi cổng. Kiểm tra service nào đang chạy. |
| Thiếu build Backend | Mở PowerShell trong thư mục `mobile-main\backend`, chạy `.\gradlew.bat installDist`, sau đó chạy START_QA.cmd. Cần Java 21/Gradle theo project. |
| Thiếu cấu hình private | Không tạo password mới; khôi phục file cấu hình QA hiện có. Không gửi credentials vào chat. |
| Điện thoại unauthorized/offline | Tự mở khóa, kiểm tra cáp, chấp nhận USB debugging nếu có; chạy START_QA.cmd lại. Không cần clear data/uninstall. |
| Backend UP nhưng chưa có điện thoại | Cắm USB rồi chạy START_QA.cmd lại; lần hai không tạo Backend trùng. |
| App vẫn báo mất kết nối sau khi READY | Đóng/mở lại Android Chat, kiểm tra đúng APK QA trỏ 18080; không dùng MEDIA debug/test runner. |

Có thể tự kiểm Backend bằng trình duyệt PC: `http://127.0.0.1:18080/health`. Mong đợi `status: UP`, `database: UP`. Trang này là health API, không phải giao diện web chat.

## Phạm vi bản QA hiện tại

APK QA dùng localhost 18080 trên điện thoại; ADB reverse chuyển kết nối đó về máy tính. Cùng Wi-Fi chưa đủ nếu không có cấu hình LAN riêng. Muốn kiểm ba điện thoại bằng cách hiện tại: cả ba cần đúng APK QA, cắm USB vào PC và ở trạng thái ADB device; chạy script để cấu hình từng máy. Chế độ Wi-Fi/Internet không cần USB hoặc Backend luôn online cần cấu hình/deploy riêng, không được tự bật bằng script này.

Data PostgreSQL nằm trong volume QA. Media QA hiện vẫn dùng thư mục `%LOCALAPPDATA%\Temp\android-chat-qa-postgres\media` từ các phase trước; routine này giữ nguyên vị trí và không dọn/move file cũ. File password runtime đã được đưa ra khỏi Temp để giảm phụ thuộc vào dọn thư mục tạm. Đây là môi trường development QA, không phải cấu hình deployment production.

## Kiểm chứng trên máy này

Script được chạy bằng Windows PowerShell 5.1 sau reboot, Backend QA khởi động thật, `/health` UP/database UP và A71 R58N221253X được thiết lập USB reverse. Có chạy lại để kiểm tra idempotence; kết quả cụ thể ghi trong STARTUP_VERIFICATION.json. Không thay production source, không cần chạy lại Android/Backend unit tests cho các file hướng dẫn/launcher này.
