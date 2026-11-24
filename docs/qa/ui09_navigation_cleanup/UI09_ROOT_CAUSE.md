# UI-09 — Root cause và hướng sửa

Menu + UI08 còn Tìm/thêm bạn dù global Search đã cung cấp luồng đó. ContactsSearchScreen chứa3section FRIENDS/REQUESTS/PRIVACY và một hàng FilterChip tự thay section. Privacy chưa có entry trong Profile nên đang gắn với Danh bạ.

Thay vị trí entry, không xóa nghiệp vụ: bỏ hàng section chips; Contacts primary route luôn truyền FRIENDS. Existing ContactsSearchScreen nhận mode cố định để render đúng REQUESTS hoặc PRIVACY tại detail route. Không copy-paste Requests UI/Privacy UI, không thêm ViewModel/repository/cache độc lập. ContactsViewModel/loadConnections và toàn bộ callback business giữ nguyên.

Root có2 detail routes FRIEND_REQUESTS và PRIVACY trong currentRoute enum hiện hữu. Requests ghi origin primary tab và có guard không ghi origin mới khi đã ở detail, tránh self-return/duplicate entry. Privacy luôn trả PROFILE_SETTINGS. MainTab enum vẫn4entries; không thêm Activity/NavHost/framework.

Source đã audit MainActivity/Main Scaffold/Plus/Contacts/Profile/requests/privacy/ContactsViewModel và theme. Tuân thủ AGENTS/rubric/40-day plan/contracts đã đọc trong chuỗi công việc; scope AUTH/navigation UI được task giao rõ. Snapshot không có .git; không tạo/sửa Git history. Không đổi Backend/API/schema/Auth/media/voice/WebRTC/DEV-03.
