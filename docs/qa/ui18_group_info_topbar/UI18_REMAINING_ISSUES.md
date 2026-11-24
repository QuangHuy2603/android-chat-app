# UI18 — preview và manual gates

1. Group edit/rename/avatar editor, mute, invite link, bulletin, group notification settings, classify, translation và hide chưa có implementation được xác minh. Hiển thị preview/disabled, không ghi DB hoặc success giả. Không coi preview là feature PASS.
2. Media chỉ metadata của attachment đã tải và empty state; không phải gallery đầy đủ hoặc download/link archive. QA group hiện không có attachments; empty state đã kiểm, full real group media cần manual fixture phù hợp.
3. Avatar DTO/parser hỗ trợ URL thật nhưng fixture hiện dùng fallback; chưa có real group-avatar image tải thành công trong lượt A71 này. Component UserAvatar hiện có xử lý fallback khi thiếu/lỗi.
4. Phone/Video handlers giữ nguyên và callback độc lập được test bằng counter. Không gọi thật/mic/camera/audio; voice/video/group-media E2E cần manual devices sau này.
5. Add/remove/role/leave logic có unit regression; chỉ mở/Hủy Add sheet ở A71. Chưa mutation membership thật trong UI18 vì người dùng cấm agent tự thay.
6. Layout tham chiếu triển khai theo mô tả; chưa có ảnh gốc để đối chiếu pixel. Light/Dark/System/font1.3/tên dài có targeted tests, không claim mọi màn hình/thiết bị/process-death case.
7. Reverse direct receive bị giới hạn bởi privacy hiện có của QA recipient, không tự sửa settings. Live group hai chiều/direct một chiều đã kiểm riêng; full trò chuyện trên nhiều máy vẫn là manual QA.

Không có Backend/schema/container/team-data thay đổi. Status của phần UI/navigation cần đọc cùng final device_test.log và verification_summary.json; các gate trên không được gộp vào Done media/call/rubric100%.
