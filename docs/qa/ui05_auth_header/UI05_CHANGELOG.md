# UI-05 — Thay đổi source

Task AUTH/UI, tích hợp header CHAT; không redesign. Yêu cầu icon mắt ở UI-05 thay thế ràng buộc không thêm icon của UI-04 riêng cho password toggle. Dùng Material Icons extended đã có trong project, không thêm dependency.

## Production files

Tất cả dưới android-app/app/src/main/:

1. java/vn/edu/hcmute/androidchat/feature/auth/ui/AuthEntryScreen.kt: thay trailing TextButton bằng IconButton 48dp + Visibility/VisibilityOff, tint onSurfaceVariant. Giữ remember boolean, keyed form, transformation, validation và IME handling.
2. java/vn/edu/hcmute/androidchat/feature/chat/ui/ChatListScreen.kt: title từ authenticated displayName, username fallback, neutral localized placeholder; maxLines1/ellipsis và Column weight; avatar initial đồng bộ tên. Không đổi Search/filters/navigation/subtitle.
3. java/vn/edu/hcmute/androidchat/MainActivity.kt: thêm một argument username từ authState.authenticatedUser.user, cùng nguồn displayName hiện có. Không sửa SessionViewModels/cache.
4. java/vn/edu/hcmute/androidchat/feature/auth/viewmodel/AuthViewModel.kt: guard profile/avatar response bằng owner session và user ID trước cập nhật Auth state; stale failure không sửa state phiên mới. Không đổi login/register flow hay API.
5. res/values/strings.xml và res/values-vi/strings.xml: accessible Show password/Hide password, Hiện mật khẩu/Ẩn mật khẩu, neutral account placeholder. Xóa resource title header cũ không còn dùng; **nav_chats / Đoạn chat ở Bottom Navigation giữ nguyên**.

Tests: Ui05IdentityTest (mới), Ui05HeaderRenderTest (mới), Ui05LiveHeaderDeviceTest (mới), cập nhật AuthEntryScreenTest để tìm icon qua contentDescription thay cho text và kiểm actual transformed glyphs. Không làm yếu assertions value/cursor/focus; thêm EN/48dp và register glyph checks. README khai báo AI và thư mục này lưu evidence.

Không sửa Backend source/API, DB schema, friendships, messages, group/search logic, theme palette, typography hoặc icon trang trí khác. Không sửa Git history; workspace snapshot không có .git để cung cấp diff/commit thật. Chưa đối chiếu pixel Stitch, không gắn nhãn Stitch visual verified.
