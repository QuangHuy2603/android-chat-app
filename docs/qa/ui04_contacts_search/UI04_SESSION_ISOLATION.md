# UI-04 — Account/session isolation

Nguồn identity là AuthViewModel.authenticatedUser (user ID + server session UUID). AuthViewModel và DataStore settings không bị dựng lại khi switch; authenticated feature ViewModels nằm trong SessionViewModels/ViewModelStore được thay khi identity đổi. Compose state và UI jobs nằm dưới session key. Điều này giữ configuration lifecycle cho cùng session và tạo state sạch cho login mới, kể cả cùng user ID.

Contacts query/results, selected state, pending dialogs, phone result/sync-consent, friends/requests/blocks không dùng một Activity instance sống xuyên tài khoản nữa. ContactsRepository không có cache kết quả. Query debounce/paging dùng revision và cancellation; HTTP kiểm cancellation trước lấy token và sau response. Connection refresh bị invalidate trước relationship mutation để không đưa bạn vừa xóa trở lại UI bằng response cũ. Chat message search cũng bỏ response cũ khi query thay.

Chat list/room/group state được scope cùng boundary. SQLite cache có namespace user ID; không đọc cache legacy chung vào tài khoản khác, không xóa dữ liệu cũ. UI route/filter/scroll/transient selection reset theo session. Realtime disconnect trước tạo models mới; direct callback kiểm lại session và origin route, không chuyển room theo request của phiên cũ. Theme/language vẫn giữ DataStore toàn app.

## Bằng chứng

- Unit: A search loading → logout boundary → B fresh model → response A non-cancellable trả muộn → B vẫn rỗng; B → A với session mới không dùng lại A cũ.
- Unit: query cũ trả sau query mới không ghi đè; refresh đang chạy không chèn lại friend đã unfriend.
- A71 MainActivity + API/PostgreSQL QA: demo01 tìm demo10, logout bằng UI, demo02 đăng nhập qua production AuthViewModel.submit (không gõ password qua shell), search UI/state rỗng; quay demo01 vẫn rỗng. Cùng Activity được giữ trong chuỗi này để test không che bug Activity scope.
- A71 background/foreground sau switch không đưa query cũ trở lại. Chat query/message search/room state được assert sạch khi session đổi.
- Test khôi phục encrypted credentials gốc ở finally; original session còn active, theme/language được khôi phục. Input private bị xóa. Chi tiết ở a71-live-results.json.

Đăng nhập demo đầu dùng production RemoteAuthRepository để tạo session test riêng; session đang có của chủ máy được giữ trong bộ nhớ để khôi phục, không revoke nó. Các lần switch tiếp theo dùng AuthViewModel.submit thật; không bypass authentication. Không thay relations của demo01–demo10.

Không gọi đây là chứng minh mọi timing mạng/OEM: race response muộn được điều khiển bằng unit test; request latency/packet loss thật chưa được cưỡng bức trên A71. Không tự đổi mạng hoặc system settings để tạo lỗi.
