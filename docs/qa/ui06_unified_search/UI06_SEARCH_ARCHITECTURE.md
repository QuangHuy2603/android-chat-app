# UI-06 — Luồng và session boundary

Chat search pill hoặc Contacts → Tìm bạn → beginSearch(origin) → UNIFIED_SEARCH. Chỉ một currentRoute, không push Search lên Search. Entry xóa query/results hiện hành, giữ origin CHAT_LIST hoặc CONTACTS. Header Back thoát ngay; hardware Back khi IME mở cho phép đóng keyboard trước, lần sau về origin.

UnifiedSearchScreen collect existing ContactsViewModel.uiState. Main đồng bộ query vào ChatListViewModel để matching existing conversation titles; results không phụ thuộc home filter. People search dùng nguyên debounce350ms, cancellation/revision, pagination/dedup và repository HTTP. E.164/VN phone hợp lệ đi qua /users/by-phone hiện hữu; verified/discoverable/block/rate-limit và public DTO do Backend kiểm. Không client-side users catalogue hay phone bypass.

Result click: conversation → existing room; public user → revalidate via existing /users/search with ID match, load current friendship → explicit recent record → friend opens create-or-get direct, non-friend public/request sheet. Sheet không tự gửi request/block/accept; các action đó cần click xác nhận hành vi của user theo UI hiện có. Request/error/loading states dùng Contacts VM, không sửa repository protocol. Existing global message search giữ qua IME Search và matched-message results, không có second field/button lớn.

SaveableStateHolder nằm bên trong UI-04 authenticated session key. Home selected filter và Contacts section được giữ khi sang Search/room rồi Back, nhưng toàn state holder bị thay khi identity đổi. Query và pending selected-user job cancel/reset khi đổi query/session/dispose. Local pending public sheet chỉ là remember trong session UI. Callback mở direct còn kiểm session/origin route của UI-04.

Recent owner ID được lấy từ SessionViewModels.userId sau bind auth identity, không dùng ID của peer hoặc global current-user biến ngoài session. VM work cùng coroutine scope của Contacts, bị cancel khi old store.clear. Late non-cancellable response bị ensureActive/revision bỏ; local history writes vẫn keyed owner ID nên không đi vào account mới.

IME: Manifest MainActivity adjustResize giữ nguyên. Top row statusBarsPadding một lần; body padding(inner)/consumeWindowInsets(inner)/imePadding và LazyColumn, Recent dùng LazyRow. Không hardcode màn hình height. Content scroll về top khi query thay/clear và khi Recent nạp với query rỗng, để title không bị saved anchor che; same-query nonblank room return giữ vị trí. Auto FocusRequester + keyboard.show khi mount shared screen. No change system keyboard/theme/font/rotation setting.
