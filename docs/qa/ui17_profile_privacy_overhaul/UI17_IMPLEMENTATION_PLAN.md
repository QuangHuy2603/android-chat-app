# UI17 — Kế hoạch thực thi

1. Thêm PATCH field nguyên tử, typed preferences/typed blocks, avatar history; migration mới additive trên QA, giữ blocks cũ hiệu lực cả hai kênh.
2. Danh sách bảy hàng + một FieldEditor tái sử dụng, draft/value/privacy chỉ Save mới commit. Tách Bio và avatar source/preview, giữ route đổi displayName.
3. QR profile identifier ổn định, không secret; tạo/resolve có auth và block checks. Friend-source proof do server ký, bind viewer/target/source/expiry; contact-card source có proof riêng. Không tin source string client tự khai.
4. Privacy UI mới với sheets độc lập, phone flow inline và block lists server thật; mỗi mutation có loading/error và session guard.
5. Enforce direct message creation/send/forward, direct call invitation/signaling và read receipt disclosure trên REST/WS/history. Không thay quyền group messages/calls. Read nội bộ/unread vẫn hoạt động.
6. Unit/full backend/real PostgreSQL/REST/WS/signaling tests; A71 chỉ QA fixtures riêng, không camera/call thực; ảnh và báo cáo theo feature.

Defaults preserve existing communication behavior: read receipts ON; messages/calls EVERYONE; discovery sources ON. Field privacy giữ ONLY_ME. Known contact cho CALLS_CONTACTS được định nghĩa bằng message direct hợp lệ trước đây do chính người được gọi gửi cho caller, không tính spam một chiều của caller và không đọc danh bạ máy. History vẫn đọc được khi message permission đổi; gửi mới phải thỏa policy hiện tại.

Legacy friend-request không có source proof được giữ khi cả ba source options bật; khi privacy bị giới hạn sẽ yêu cầu server discovery proof để không bypass lựa chọn mới. Existing blocks không tự giải phóng; unblock một mode giữ mode khác.

Policy refinement from integration review: call-only blocks preserve friends/search/profile access and the message channel. Existing global blocks map to both flags; message blocks retain existing profile/discovery protection. Generic legacy blocked-user responses represent message blocks; typed call lists remain independent.
