# PC peer — REST/WebSocket Backend QA thật

Đã có real QA WebSocket client từ các Phase trước. Phase 9A chuẩn bị thêm `pc_peer.py` tương tác cho demo02/demo03: stdlib Python, localhost18080, JWT lấy từ Auth login thật, credentials chỉ đọc file ACL ngoài repo. Không dùng in-memory và không có automatic friend/chat/message seed.

**Đã kiểm syntax và --help; chưa chạy interactive demo peer hoặc gửi tin trong setup.** Các bước dưới do người kiểm chủ động chạy về sau và sẽ tạo dữ liệu QA khi nhập /accept hoặc /send.

## 1. Mở PC demo02

```powershell
Set-Location D:\HCMUTE\LapTrinhDiDong\mobile-main
python docs/qa/manual_demo_setup/pc_peer.py --account demo02
```

Không đặt mật khẩu/token vào command line. Script đọc đúng record từ file riêng, login thật và mở /ws/chat. Ban đầu chỉ kết nối, không tạo conversation/friend/message. Để terminal này mở, dùng A71 login demo01. Demo03 tương tự với --account demo03 khi cần, không mở cùng user02 ở A71 trong case hai user khác nhau.

## 2. Tự tạo quan hệ bằng thao tác kiểm tay

1. Trên A71 demo01, vào Contacts, search username demo02, kiểm Demo User 02 rồi gửi request bằng UI.
2. Trên PC nhập `/requests`. Ghi requestId từ đúng sender demo01/status PENDING.
3. Nhập `/accept ID_THAT` (thay ID thật từ bước trên). Đây là thao tác người kiểm yêu cầu, không tự accept lúc startup. Client chỉ cho accept incoming pending từ 10 demo users.
4. Trên A71 refresh Contacts bằng UI nếu cần, mở chat với Demo User 02. Client PC không tự tạo direct/group. Nếu UI chưa có cách mở chat, ghi lỗi và gửi Agent, không seed SQL.

## 3. Hai chiều

1. A71 gửi `QA-A71-to-PC-001` qua UI. PC phải hiện RECEIVED với senderId=17, conversationId và content đúng.
2. PC nhập `/conversations`, lấy đúng id của direct có peerUserId 17/tên Demo User 01; **không dùng conversation cũ 6 của Phase trước**.
3. Nhập `/send ID_THAT QA-PC-to-A71-001`. Chờ ACK ACCEPTED và nhìn A71 nhận đúng một tin từ Demo User 02.
4. ACK chỉ chứng minh server chấp nhận; phải nhìn UI A71 mới xác nhận nhận/hiển thị phía Android. Client chưa tự gửi delivered/read receipts, nên chưa dùng lượt này để claim đầy đủ receipt PASS.
5. Ghi screenshot QA/content/marker/thời điểm. So sánh sender, conversation, thứ tự, số tin. PC không giả thumbnail/UI/media peer.

Lệnh chỉ gửi TEXT, nội dung bắt đầu QA; không gọi audio/camera/voice/call. Không auto retry non-idempotent send. Nếu lỗi/ACK không đến, ghi actual rồi kiểm server/history trước khi quyết định gửi lại.

## 4. Dừng và session

Nhập `/quit` hoặc Ctrl+C: đóng socket và gọi logout riêng session PC; không logout session trên A71, không xóa history. Token chỉ trong RAM. Nếu dùng lâu tới lúc access token hết hạn (khoảng 15 phút), REST có thể 401/socket đóng; thoát và mở lại client để login mới. Không tự đổi đồng hồ hoặc dán JWT. Nếu logout không được xác nhận, ghi lại để thu hồi đúng QA session sau, không reset tất cả users.

Credentials không hiện khi chạy, không ghi vào logs hoặc gửi ra bên ngoài. Không quay màn Notepad credentials. Backend không UP thì dừng, không đổi URL sang production hoặc DB nhóm.

## 5. Phạm vi bằng chứng

A71 UI ↔ PC REST/WebSocket = một thiết bị Android thật + một client mạng thật. Hữu ích cho direct/group baseline khi chưa có ba điện thoại, nhưng không thay ba máy Android UI E2E, FCM production hay WebRTC. DocumentsUI A71 lỗi vẫn giữ picker BLOCKED.
