# UI-08.1 — Root cause

| UI dư sau UI08 | Vị trí | Sửa |
|---|---|---|
| Avatar/tên tài khoản/trạng thái kết nối trên Chats | ChatListScreen.topBar/TopAppBar | Bỏ cả slot topBar và nội dung, không dùng alpha/Invisible/empty Row. State kết nối/transport không đổi. |
| Title Danh bạ và Trang cá nhân ngay dưới global bar | ContactsSearchScreen/ProfileSettingsScreen.topBar vẫn render dù showBack=false | Điều kiện cho cả TopAppBar: tab chính showBack=false không compose header. Standalone/back-capable use vẫn tương thích. |
| Header riêng Gần đây trong Calls | CallHistoryScreen Scaffold.topBar | Giữ Gần đây/Làm mới là row nội dung đầu tiên, bỏ app bar riêng, không xóa tiêu đề hợp lệ. |
| Idle nhìn như input Active | Shared SearchEntry Surface dùng surface trắng/navy và radius16 | Surface transparent, icon/text dùng ink của blue parent; chỉ là navigation Button, không editable. |
| Hai dấu + cùng tạo nhóm trên Chats | ChatListScreen.floatingActionButton và MainSearchTopBar | Bỏ FAB và callback dư; menu MainSearchTopBar vẫn mở CreateGroupScreen thật. |

MainSearchTopBar và UnifiedSearchScreen đã có route mutually exclusive đúng UI08; không cần viết lại SearchScreen/ViewModel/Repository. UI08.1 thay thế yêu cầu layout UI05 về displayName Chat header, nên identity regression được chuyển sang Profile thật thay vì giữ một header bị yêu cầu xóa.

Đã đọc AGENTS/rubric/plan/contracts và source navigation/theme/4tabs/Search trong chuỗi công việc. Task cho phép chỉnh shared chrome/headers/navigation UI. Attachment hiện chỉ có Pasted text.txt; hai ảnh được nhắc không có file để đối chiếu pixel. Thực hiện theo cấu trúc được mô tả, không claim pixel-perfect/reference verified.
