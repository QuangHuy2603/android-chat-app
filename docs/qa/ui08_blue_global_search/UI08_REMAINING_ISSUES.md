# UI-08 — Remaining issues

- Ảnh Stitch gốc không có trong attachment hiện tại; màu #0096FA và bố cục Search/+ lấy từ đặc tả user, không claim pixel-perfect/Stitch-verified.
- Gallery60ảnh chạy production Composables trên A71 với synthetic repo/state; không đồng nghĩa đã thao tác live mọi feature. Main4tabs/Search/Plus có evidence live riêng. Call/Voice được render idle/mocks, không kiểm mic/camera/audio/actual calling.
- Live Chats/Contacts ít rows, Calls empty; swipe không phải chứng minh long-list paging live. Shared top bar nằm ngoài LazyColumn và bounds được kiểm khi swipe; long Call History synthetic có scroll coverage. Font1.3 dùng LocalDensity override, không đổi font Samsung.
- Global search là user/conversation/allowed phone. Call-history search vẫn là local filter riêng có nhãn, mở từ Lọc lịch sử cuộc gọi và chỉ lọc pages đã tải. Không triển khai server full-history search.
- UI07 call recording gap còn OPEN: WS call.signal hiện chỉ relay, chưa ghi call_sessions. Missed/duration thiếu domain data. UI08 không sửa WebRTC/Backend nên không claim những mục đó đã được giải quyết.
- Theme SYSTEM dùng OS state hiện hành; không đổi system theme. Cold probes force-stop/relaunch riêng app và restore preference, không kiểm device reboot/đa hãng/mọi screen size hoặc TalkBack/audio.
- Các màu trong ảnh/video/sticker/wallpaper user và status error/success được giữ. Không suppress lint; còn57 warnings/2hints trong project.

Không cần thao tác Samsung settings để dùng UI08. Sau khi metadata restore được xác nhận, người dùng mở app để manual review4tabs/Plus/Search và theme selector. Giữ USB/ADB reverse hoặc chạy START_QA.cmd khi mất kết nối; môi trường QA hiện vẫn cần PC Backend.
