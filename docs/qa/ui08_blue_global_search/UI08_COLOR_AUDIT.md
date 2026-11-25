# UI-08 — Color audit

Scope: Android production UI, ColorScheme/semantic tokens/Main Scaffold/navigation/search entry/resources/tests. Không thay Backend/API/DB/Auth business logic/friendship/transport/WebRTC/media upload/voice recorder/player.

Root cause: Theme.kt chỉ override primary/background/surface/secondary/tertiary, vẫn dùng Purple/PurpleGrey/Pink và các default Material3 containers mang tint tím. ChatStitchTokens và phần lớn feature UI đã trỏ MaterialTheme nên sửa global scheme đúng chỗ thay vì hardcode từng screen. Color.kt có6 constants tím/hồng; resources có3 template purple colors không dùng. Startup XML background cũng mang purple-white/near-purple.

Đã đổi toàn bộ role palette sang blue/navy, gồm primary/secondary/tertiary + on/container, all surfaceContainer roles, outline, inverse/surfaceTint và error pairs. Bỏ unused purple XML colors; startup light/night khớp background mới. Color.kt chỉ còn BrandBlue/OnBrandBlue. Không tạo theme manager; giữ AndroidChatTheme/DataStore LIGHT/DARK/SYSTEM. Bỏ nhánh dynamic wallpaper palette không được app UI sử dụng để API31+ không tự lấy purple từ wallpaper thay brand Blue.

Static scan production .kt/.xml không còn Purple/purple hoặc6hex palette tím cũ, #141218/#FFFBFE. Color literals mới chỉ nằm trong Theme.kt/Color.kt/bootstrap colors.xml; AppStatusColors.success giữ green semantic cũ. Call/voice/media/app dialogs dùng semantic roles sẵn có; không sửa recorder/player/WebRTC.

Không tint/recolor bitmap/video/sticker hoặc thay wallpaper người dùng chọn. Những màu vốn nằm trong nội dung ảnh, media hoặc swatch chọn wallpaper không bị quy thành lỗi theme. Avatar URL thật của QA user giữ nguyên, chỉ fallback avatar dùng primary mới. Launcher icon/system UI assets không được thay bộ icon.

AGENTS/rubric/40-day plan/contracts và source UI03/UI06/UI07 đã được đọc trong chuỗi làm việc. Scope cross-module UI được user giao rõ. Ảnh Stitch không có trong attachment hiện tại (chỉ Pasted text), nên dùng hex #0096FA do user chỉ định và existing semantic tokens; UI reference NOT VERIFIED, không tuyên bố pixel match hoặc sao chép ảnh. Không vẽ khung đen đánh dấu hoặc thêm QR.
