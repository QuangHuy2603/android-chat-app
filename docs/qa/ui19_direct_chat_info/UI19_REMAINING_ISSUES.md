# UI19 — Giới hạn và việc còn lại

- UI reference NOT VERIFIED: ảnh tham khảo không đi kèm attachment UI19; không khẳng định pixel-perfect/Stitch.
- Settings alias/wallpaper/mute/calls/hide/local delete chỉ trên thiết bị, theo tài khoản. Không đồng bộ đa máy. Block vẫn là backend thật.
- Local deletion giữ lịch sử; mở lại từ Danh bạ hoặc tìm tên/alias để khôi phục. Đây không phải xóa server.
- Wallpaper legacy chưa owner-scoped không tự migrate vì không xác định được chủ sở hữu; không xóa key cũ.
- Gallery cần tải thêm đến hết để xem lịch sử cũ. TXT preview giới hạn 128 KiB. Một số định dạng cần viewer ngoài; thiếu handler phải hiện lỗi.
- Không chạy phát voice/video, gọi máy thật hoặc FCM delivery thật trong lượt này. User tiếp tục QA 3 máy với hạ tầng/cấu hình thực.
- System SAF/DocumentsUI blocker cũ không được khôi phục hay coi là đã sửa bởi gallery viewer.
- Thử transport offline, font cực lớn và rotation trong từng sheet còn cần thêm lượt kiểm tra tay nếu chưa có evidence cụ thể.
- Native viewer PNG/TXT/PDF, zero common groups/Dark/font lớn và UI18 regression đã PASS trên A71. Browser link action, video/voice playback, offline/timeout UI và external unsupported-handler case chưa chạy thực tế trong lượt này.
- Workspace không có .git; review/cherry-pick vào repository nhóm và Git history thật là bước của thành viên, không tạo history giả.

## Mức sẵn sàng

Sẵn sàng cho người dùng kiểm tra tay UI19 và tiếp tục QA ba thiết bị. Production flows đã triển khai; automated build/lint/tests và target A71 PASS. Không tuyên bố 40/40 hoàn toàn thao tác tay, tất cả định dạng media hay rubric 100%.

Không còn bước phê duyệt hệ thống cần thiết cho UI19. Khi QA tay: thử link mở browser, handler không có/định dạng khác, video/voice theo cách người dùng chủ động, offline, rotation sheet và logout→account khác. Settings local sẽ không đồng bộ sang hai máy còn lại; backend block vẫn đồng bộ thật.
