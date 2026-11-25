# UI18 — GroupInfo mới

Trang Thông tin theo bố cục chữ của yêu cầu: blue header Back/Edit; avatar tròn96dp; tên thật căn giữa/xuống dòng; ba quick actions; Ảnh,file,link; Thành viên(N); Link nhóm; Bảng tin nhóm; Thông báo; Sắp xếp và phân loại; Dịch trò chuyện; Ẩn trò chuyện. Rows cuộn dọc, min64dp, text không giới hạn cứng ở một dòng. Không Stitch/reference-image pixel-perfect claim: ảnh gốc chưa có trong attachment hiện tại.

Group avatar: Backend đã có optional avatarUrl, Android mapper trước đây bỏ qua. ChatModels/ChatRestParser nay giữ property để GroupInfo dùng UserAvatar khi có URL thật; null dùng biểu tượng Groups theo theme. Không lấy member avatar trái phép, không giả ảnh. Fixture A71 không có group avatar nên screenshot là fallback thật.

| Mục | Trạng thái |
|---|---|
| Back / Thành viên(N) | Chạy thật, list GET được server authorize |
| Tìm tin nhắn | Chạy thật: mở InRoomSearchBar có sẵn, VM/API scope conversation hiện tại |
| Thêm thành viên | Chạy thật khi OWNER/ADMIN: mở sheet cũ; chỉ Confirm mới mutation |
| Ảnh,file,link | Preview metadata từ messages đã tải, đúng conversation, chưa recalled; empty nếu chưa có |
| Edit / mute | Disabled preview; chưa có rename/avatar editor/mute theo group hợp lệ |
| Link / bảng tin / thông báo theo nhóm / phân loại / dịch / ẩn | Disabled preview, badge/caption rõ; không callback giả/link giả/success giả |

Media section dùng lại ConversationInfoMediaSection; không thêm gallery, download, MediaRepository hoặc DocumentsUI. Link nhóm ghi Đang tắt — chưa hỗ trợ link mời. Chevron chỉ ở hàng có điều hướng thực. Dark dùng navy/theme hiện hành, không thêm ColorScheme/palette tím.

Sources: GroupInfoScreen.kt (new); ConversationInfoScreen.kt (shared media, optional profile callback); ChatModels.kt/ChatApiService.kt (existing avatar metadata); strings_ui18.xml VI/EN.
