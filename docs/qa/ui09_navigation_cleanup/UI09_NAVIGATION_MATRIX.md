# UI-09 — Navigation matrix

| Entry | Destination/component reuse | Header Back | Android Back |
|---|---|---|---|
| Chats + → Requests | existing ContactsSearchScreen REQUESTS | Chats | Chats |
| Contacts + → Requests | same REQUESTS renderer | Contacts/Friends-only | Contacts |
| Calls + → Requests | same REQUESTS renderer | Calls | Calls |
| Profile + → Requests | same REQUESTS renderer | Profile | Profile |
| Profile → Privacy dưới Language | existing ContactsSearchScreen PRIVACY | Profile | Hide IME first if needed, then Profile |
| Any primary tab → Search | existing UnifiedSearchScreen | origin tab | IME first, then origin |
| Any primary + → Create Group | existing CreateGroupScreen | origin tab | origin tab |
| Contacts friend | existing direct/create-or-get | Contacts on room Back | Contacts |

Current route enum quyết định selected main tab. Requests/Privacy không ánh xạ MainTab nên main top/bottom bars ẩn như detail screens UI07; trở lại primary route thì chrome hiện lại. Guard callback Requests chỉ nhận4primary routes, không đẩy detail lên detail. Không có stack nhân bản; live repeated-open test assert1Requests screen và back không bị loop.

Contacts route không có internal section state hoặc section buttons. First friend/empty content dưới shared bar được đo bằng row tag sau scroll reset, không còn hàng tabs hoặc spacer. Friend sorting vẫn dùng orderedFriends hiện hữu. Search entry ở global bar, không dựng Find Friends button mới.

Privacy row nằm sau toàn bộ language choices, trước Logout, có min48dp và cùng MaterialTheme/typography. Live test đo entry.top >= languageOptions.bottom với gap<=32dp rồi mở Privacy và Back. Settings/theme/language/profile draft/session không bị reset bởi route navigation.

Requests/Privacy dùng một session-owned ContactsViewModel. Independent HTTP baselines cho QA17/18 lấy từ authenticated GET friend-requests/users blocked/phone discovery. UI arrays phải khớp exact PENDING IDs, không chứa resolved IDs; phone flags/blocked IDs khớp đúng owner. Baseline không tạo friend requests hoặc privacy mutations, chỉ tạo rồi revoke riêng session chẩn đoán.
