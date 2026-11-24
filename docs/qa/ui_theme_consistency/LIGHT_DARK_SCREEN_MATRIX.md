# UI-03 — Ma trận Light/Dark trên A71

Thiết bị thật Samsung SM-A715F, API 30. `PASS_RENDER` là production Composable được render bằng instrumentation với UI state tổng hợp; không phải navigation/backend E2E. Mỗi hàng dưới có ảnh Light/Dark trong `screenshots/`. `theme-render-results.json` lưu polarity assertions và loại bằng chứng cho từng ảnh.

| Scenario / tên ảnh | Light | Dark | Phạm vi thực sự kiểm |
|---|---|---|---|
| chat_list | PASS_RENDER | PASS_RENDER | Top/bottom bar, search, card, unread/preview |
| direct_chat | PASS_RENDER | PASS_RENDER | Incoming/outgoing, composer, reply/pin và trạng thái message fixture |
| group_chat | PASS_RENDER | PASS_RENDER | Cùng ChatRoom, tiêu đề/nội dung nhóm fixture |
| create_group | PASS_RENDER | PASS_RENDER | Form, lựa chọn thành viên |
| group_members | PASS_RENDER | PASS_RENDER | Danh sách, vai trò fixture |
| contacts | PASS_RENDER | PASS_RENDER | Search/list/avatar và controls từ fake repository |
| profile | PASS_RENDER | PASS_RENDER | ProfileSettingsScreen, thông tin QA tổng hợp |
| settings | PASS_RENDER | PASS_RENDER | Cùng ProfileSettingsScreen, radio theme thực sự ghi production store |
| wallpaper_room | PASS_RENDER | PASS_RENDER | ChatRoom với wallpaper sáng được chọn; Dark dùng tint |
| media | PASS_RENDER | PASS_RENDER | MediaPicker UI, không upload/chọn file hệ thống |
| batch | PASS_RENDER | PASS_RENDER | BatchMedia UI, không thực thi upload |
| sticker | PASS_RENDER | PASS_RENDER | StickerPicker UI |
| location | PASS_RENDER | PASS_RENDER | LocationShare UI, không lấy vị trí cá nhân |
| wallpaper | PASS_RENDER | PASS_RENDER | WallpaperPicker swatches/default preview |
| voice | PASS_RENDER | PASS_RENDER | VoiceMessage UI thụ động, không record/play |
| call | PASS_RENDER | PASS_RENDER | CallScreen idle, không signaling/mic/camera |
| group_call | PASS_RENDER | PASS_RENDER | GroupCallScreen thụ động, không gọi |
| call_permission | PASS_RENDER | PASS_RENDER | Explanation UI; không cấp permission |

18 scenario cơ sở trên tương ứng 15 UI components khác nhau: ChatRoom được dùng cho direct/group/wallpaper; ProfileSettings được dùng cho profile/settings. Không cộng các alias thành màn hình độc lập.

Các overlay thực sự đã mở và chụp ở cả hai theme: `attachment_sheet`, `message_menu`, `group_add_sheet`, `group_member_menu`, `group_leave_dialog`, `logout_dialog`. Leave dùng fixture thành viên; không đổi quy tắc owner. Logout chỉ mở dialog và hủy, không logout tài khoản. Các dialog khác chưa mở không được đánh dấu PASS.

Font: 18 scenario cơ sở dùng fontScale 1.0 trong Compose; thêm 1.3 cho chat_list, direct_chat, contacts, profile, media, call ở cả hai theme. Tổng 60 render states/ảnh: 36 cơ sở + 12 overlay + 12 font lớn. Không thay system fontScale. Polarity/scheme contrast được assert tự động; đã xem trực tiếp ảnh đại diện, không tuyên bố mọi pixel hay mọi trạng thái tương tác đã được kiểm thủ công.

App Root thật được kiểm riêng: live switching LIGHT/DARK/SYSTEM, recreate và cold process restart. `cold_start_light.png`/`cold_start_dark.png` là ảnh MainActivity thật sau relaunch, không phải gallery fixture. Không thay theme Samsung để thử cả hai SYSTEM configurations vật lý.
