# UI-04 — Nguyên nhân và ranh giới sửa

| Vấn đề | Nguyên nhân trong source | Giải pháp |
|---|---|---|
| Hiện/Ẩn mật khẩu | AuthForm luôn PasswordVisualTransformation, không có control | TextButton Show/Hide (Hiện/Ẩn), ephemeral remember, form keyed theo mode |
| State cũ khi đổi tài khoản | Activity-scoped Contacts/Chat/Group ViewModels vẫn sống sau logout; query/results trong StateFlow; local SQLite chat dùng một DB chung | SessionViewModels giữ ViewModelStore theo user + session; clear/cancel tại boundary; Compose key session; cache chat theo user ID |
| Friend click / unfriend | Friend row chỉ có block, không có onOpen; Backend chưa có remove-friend endpoint | Nối createOrGetDirectConversation hiện hữu; menu chữ và confirm dialog; DELETE /friends/{targetUserId} |
| Chat Search | Chỉ lọc title và tìm message; không nối public-user search. LIKE cũ còn thay underscore bằng space | Ghép conversation + people; cùng Contacts search state có debounce/revision; phone qua privacy endpoint; literal LIKE escaping |
| Danh bạ A–Z | Search/phone settings đứng đầu, friends nằm dưới các phần phụ; không có comparator VI ổn định | Friends là section mặc định; Collator vi + username + ID; Requests/Search/Privacy là phần phụ |

Contacts không có SavedStateHandle hay repository cache ngầm để xóa; state cũ nằm trong Activity ViewModel, không phải PostgreSQL. remember/rememberSaveable của navigation, selected filter, dialogs cũng được đặt dưới session key. Không xóa app data hay preferences để che lỗi.

Old Contacts jobs bị cancel khi ViewModelStore.clear. Revision và ensureActive bỏ response search cũ kể cả transport trả muộn; HTTP fences chạy trước lấy token và sau response. UI coroutine scope theo session; callback mở direct kiểm lại session trước navigation. WebSocket disconnect đồng bộ ở boundary trước khi tạo session models mới. Group/media hosts dùng cùng session lifetime ở MainActivity; không sửa source nghiệp vụ media/voice/WebRTC.

Legacy unscoped SQLite cache được giữ nguyên trên đĩa, không đọc vào authenticated MainActivity. Cache mới có filename theo user ID; old-account work không thể ghi vào cache account mới. Theme/language vẫn dùng DataStore cũ, ngoài phạm vi user cache.

Task thuộc AUTH (Đinh Công Huy), tích hợp CHAT (Xuân Hoàng), xử lý lỗi P0/P1 hiện hữu; không tự gán ngày Dxx của nhóm. Đã đọc AGENTS, kế hoạch, API contract và nguồn rubric hiện có. Không tuyên bố so khớp pixel Stitch: VISUAL_UNVERIFIED đối với Stitch; ảnh A71 được ghi riêng theo loại evidence. Snapshot workspace không có .git; không tạo hay sửa history.
