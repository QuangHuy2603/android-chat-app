# UI-06 — Audit và nguyên nhân

| Trước sửa | Nguyên nhân | Bản sửa |
|---|---|---|
| Chat List co lại phía trên IME, search ở ngay màn home | OutlinedTextField và inline results nằm trong ChatListScreen cùng header/filter/bottom nav | Home chỉ là entry point; route UNIFIED_SEARCH chiếm toàn màn hình |
| Danh bạ Tìm bạn có hai fields và hai buttons | SearchFields tách name và phone, results nằm chung màn Contacts dài | Cùng UnifiedSearchScreen, một TextField và cùng ContactsViewModel search logic |
| Hai bố cục khác nhau | Mỗi feature render results riêng, Main chỉ chia sẻ data | Một Composable search chung, hai callback beginSearch có origin route |
| Back làm mất filter/section | Screens trong when bị dispose, rememberSaveable không có route state holder | SaveableStateProvider cho route bên trong authenticated session key |
| Chưa có Recent thật | Không có history của explicit selected users | Public-reference history per authenticated user ID, cap12, metadata revalidated |

Giữ source search/API/privacy/debounce của UI-04 và auth header/password icon UI-05. Không tạo backend history endpoint, không tải database users về máy, không đọc danh bạ điện thoại. Phần hình ảnh tham khảo không có trong attachment lượt này (chỉ Pasted text); thực hiện theo mô tả Back+Search/Recent của user, không tuyên bố đối chiếu pixel hay sao chép Zalo/Stitch.

Đã đọc các nguồn project/rubric/plan/contract/AGENTS trong chuỗi làm việc; scope AUTH/search, tích hợp CHAT navigation, không tự gán ngày Dxx hay điểm rubric. Snapshot không có .git; không tạo hoặc rewrite history.
