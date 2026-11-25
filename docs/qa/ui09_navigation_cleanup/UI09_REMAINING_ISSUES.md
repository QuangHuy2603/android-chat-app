# UI-09 — Remaining issues

Không còn scope UI09 nào được xác nhận cần redesign/Backend changes. Các giới hạn phải giữ rõ:

- Accept/reject/cancel/unblock mutation callbacks kiểm trên controlled repository, không mutation demo01–demo10. Actual live Requests/Privacy dùng API đọc và navigation; chủ thiết bị có thể manual mutation bằng fixture QA riêng khi cần.
- Live QA17/18 so exact pending IDs/phone privacy/block lists với independent authenticated API snapshots. Controlled owner fixtures có dữ liệu khác nhau để chứng minh không reuse state khi các account live có flags giống nhau. Không claim chỉ render fixture là live account isolation.
- Requests mới giữ semantics pending-only trước đây; đã accept/reject/cancel không được đưa lại vào actionable pending list và không bị xóa khỏi DB.
- Danh bạ ngắn thực tế nên không claim live long-list stress. A–Z và empty state/direct/unfriend callback có controlled/unit coverage, existing direct57 kiểm live không tạo conversation cặp mới.
- Create Group kiểm entry/form/Back, không Submit để tạo data. Không rerun full chat/media/WebRTC E2E; gap call recording/missed/duration UI07 còn nguyên, ngoài scope.
- TalkBack, device reboot, mọi kích thước/font và3máy thật chưa kiểm. Font1.3/theme controlled coverage và System preference/root recreation có tests; không đổi OS theme.
- Lint0errors, còn60warnings/2hints; không suppress. No duplicate Requests/Privacy implementations: fixed modes trong existing ContactsSearchScreen, same session ViewModel/repository.

Đã chốt restore flags và final screenshots, mở lại app để chủ thiết bị manual review Plus/Contacts/Profile. Không cần cấp permission mới hoặc đổi privacy defaults. Môi trường QA USB vẫn cần PC Backend và reverse18080; nếu mất kết nối chạy START_QA.cmd.
