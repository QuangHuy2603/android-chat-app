# UI-03 — Root cause và giải pháp

## Nguyên nhân thực tế

1. DataStore và enum LIGHT/DARK/SYSTEM đã có, MainActivity đã truyền lựa chọn vào AndroidChatTheme. Không phải thiếu một theme manager mới.
2. `ChatStitchTokens` là object chứa palette sáng cố định, dùng bởi 9 Composable màn hình. Các consumer này bỏ qua ColorScheme nên đổi theme ở Settings không đổi nền/text/card/menus của CHAT, GROUP và nhiều MEDIA screens. Direct và group room chung một Composable.
3. Outgoing bubble/selected chip/avatar dùng foreground trắng cố định. Khi background đổi thành primary tím nhạt ở Dark, foreground phải đổi theo onPrimary, không được giữ trắng.
4. Call/GroupCall có palette navy/dark riêng, không theo explicit LIGHT. Success/error/fallback media containers cũng có màu light-only ngoài scheme.
5. MainActivity luôn truyền hex wallpaper DEFAULT, vô tình ghi đè background room dù token đã sửa. Solid wallpaper được chọn cũng cần tint phù hợp Dark; bitmap/media thật là nội dung và giữ nguyên.
6. Root trước đây khởi đầu bằng SYSTEM trong lúc chờ DataStore, native theme chỉ có platform Light và system bars không theo explicit app choice. Debug hosts tự dùng system-default thay vì app preference. Text không có Surface cần default onBackground chung.

## Một nguồn theme được tái sử dụng

Nguồn lựa chọn vẫn là AuthAppSettingsStore/DataStore hiện có. Không thêm preference store hoặc theme ViewModel song song. MainActivity đọc initial theme/language bằng lifecycleScope ngoài Compose trước first app draw; các flow tiếp tục cập nhật root theo lựa chọn. AndroidChatTheme sở hữu ColorScheme, local default content color và window bars. Tokens cũ trở thành composable getters từ scheme; không có isDark riêng trong screen. SYSTEM vẫn resolve từ system configuration; không thay Samsung system setting.

Giữ palette tím Purple40/Purple80. Dynamic color theo wallpaper Android12 không bật mặc định để các thiết bị dùng cùng phong cách tím; không thêm option/UI mới. AppStatusColors cung cấp semantic success và wallpaper tint theo chính resolved scheme. Không sửa typography/layout/icon/callback/network.

## Startup đã kiểm lại sau lỗi phát hiện trong quá trình sửa

Phiên bản first-draw guard đầu lấy ready từ Compose SideEffect tạo phụ thuộc vòng với draw khi recreate, làm App Root bị kẹt. Đã bỏ thiết kế đó. Bản cuối đọc DataStore độc lập bằng lifecycleScope, tạo Compose với initial values đã đọc rồi mới cho app draw; ready không phụ thuộc frame/SideEffect. Root recreate và cold process probes được chạy lại, không chỉ kiểm compile. IO read failure có fallback trong bộ đọc store, không xóa preference file.

Starting window/splash do Android có thể theo device theme trước frame app đầu tiên; không tuyên bố đổi được UI bên ngoài AndroidChat hoặc loại mọi frame hệ thống ở mọi OEM. Phần UI app dùng preference đã nạp ngay từ composition đầu.
