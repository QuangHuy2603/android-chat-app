# UI19 — Thay đổi

## Production

- `MainActivity.kt`: nối DirectInfoScreen vào route hiện có; giữ topbar ba icon và title→Info. Overlay alias theo owner/conversation, lọc hidden/deleted khỏi Chat List và preview message search; chỉ cho tìm lại cuộc trò chuyện bằng tên gốc/alias với query >=2 ký tự. Mở lại từ Danh bạ phục hồi local deletion. Wallpaper dùng namespace owner. Incoming call vẫn cập nhật lifecycle nhưng không tự đưa màn gọi lên khi call alerts off/hidden.
- `feature/chat/data/DirectConversationPreferences.kt`: lưu alias, mute deadline, call alerts, hidden, local deletion theo cặp owner+conversation. Không lưu mật khẩu/token. Local deletion không xóa lịch sử server.
- `feature/chat/viewmodel/DirectInfoViewModel.kt`: lấy nhóm chung/quyền từ API thật, thêm nhiều nhóm chỉ sau xác nhận, chặn độc lập hai kênh, gallery phân trang, xác minh password. Cancel job cũ khi chuyển conversation; session ViewModel bị clear khi đổi tài khoản.
- `feature/chat/ui/DirectInfoScreen.kt`: menu hai mục, ba quick actions, notifications page, mute sheet bốn thời hạn, password dialog, block sheet hai lựa chọn, xóa local có xác nhận. Bỏ bốn hàng preview không cần thiết khỏi route production. Common groups chỉ hiện khi >0.
- `feature/chat/viewmodel/ChatRoomViewModel.kt`: chặn search response cũ ghi sang query/conversation mới, lọc conversation ID kết quả.
- `feature/media/wallpaper/WallpaperPreferences.kt`: hỗ trợ owner namespace; luồng chọn màu hiện có vẫn chọn để lưu, mở/dismiss không ghi.
- `feature/media/push/ChatNotificationManager.kt`: gate WS/FCM notifications bằng settings của owner trong encrypted session; hidden chặn nội dung thông báo; call alerts độc lập message mute.
- `feature/media/MediaImagePreviewActivity.kt` + manifest: viewer private cho ảnh/PDF/TXT, URI FileProvider hẹp, decode có giới hạn, PDF chuyển trang, không liệt kê ảnh/tệp của máy. Kiểm tra session khi resume. Video/voice/định dạng khác tái sử dụng ACTION_VIEW với lỗi rõ nếu không có handler.
- `strings_ui19.xml` (VI/EN): nhãn, lỗi, xác nhận, mô tả local persistence.
- Backend `auth/AuthService.kt`, `AuthRoutes.kt`: thêm `POST /auth/verify-password`, lấy user từ JWT; BCrypt hiện có; trả verified boolean, no-store, giới hạn 5 lần/5 phút, không tạo session.

## Tái sử dụng

ChatApiService và parser/model, in-room search/jump, group membership/add endpoints, typed block endpoints UI17, wallpaper picker, authenticated download + FileProvider, theme và session owner của app. GroupInfoScreen và contract topbar UI18 giữ nguyên.

Không migration/schema mới. Không thay container/DB nhóm. Không Git commit/history. Code có AI hỗ trợ; thành viên cần review trước merge.

## Lỗi thực tế đã xử lý trong lượt kiểm chứng

- Lượt mở gallery download thành công nhưng không giữ viewer; chuyển launch qua chính MainActivity (không dùng localized Compose Context) và bắt lỗi handler. A71 xác nhận native Activity thật đã mở và còn hoạt động cho đúng session.
- Bổ sung chờ `media_preview_image_content` / `media_preview_text_content`: screenshot cuối có ảnh/PDF/TXT đã render, không dùng screenshot spinner để ghi PASS.
- Tên gợi nhớ được overlay để không ghi đè nguồn tên gốc khi mở lại từ Chat List/search; test xóa alias về tên gốc PASS.
- Mở lại được chat ẩn/xóa local kể cả peer chưa là bạn, qua tìm tên trong Unified Search. A71 xác nhận ẩn khỏi danh sách, mở lại, bỏ ẩn không password; xóa local rồi tìm lại vẫn còn lịch sử.
- Khi thêm nhiều nhóm có kết quả từng phần, loại các nhóm đã thành công khỏi selection để retry phần còn lại; không thêm trùng.
