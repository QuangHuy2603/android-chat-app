# UI-07 — Root cause

Bottom Navigation trước đây là bottomBar của riêng ChatListScreen. MainActivity thay currentRoute sang CONTACTS hoặc PROFILE_SETTINGS khiến cả ChatListScreen/Scaffold bị dispose, đồng thời mất navigation. Item Calls có onClick rỗng. Selected Chats bị hardcode true, ba item khác false.

Sửa: một MainTabScaffold bao quanh route rendering trong authenticated subtree. Bốn primary routes ánh xạ MainTab và dùng chung selected state/callback. Details/Search/Room không có bottom bar; Login nằm ngoài authenticated Scaffold. Không thêm Activity, NavHost hoặc framework thứ hai.

Đã đọc AGENTS, rubric, kế hoạch/contract và call persistence/signaling source hiện hành. Scope cross-module navigation/calls được task UI07 cho phép. Không chỉnh Git history; workspace snapshot không có .git. Ảnh tham khảo iPhone không có trong attachment hiện tại (chỉ văn bản); UI reference NOT VERIFIED, bố cục theo đặc tả và Material3 hiện hữu, không tuyên bố pixel match/Stitch.
