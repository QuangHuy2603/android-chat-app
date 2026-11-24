# UI-08 — Navigation evidence

MainActivity live test sử dụng QA17/18 qua Backend18080/PostgreSQL QA55484. Không seed history UI, không create request/group/message/call để có screenshot.

Trong cả LIGHT và DARK, với từng tab CHATS/CONTACTS/CALLS/PROFILE:

1. Assert chỉ một main bottom nav, current selected đúng, reselect no-op.
2. Assert đúng một main_search_top_bar/main_search_entry; bounds bằng nhau giữa cả8 root scenes.
3. Reset content scroll, chụp ảnh, swipeUp nội dung và assert bounds top bar không đổi. Profile có nội dung dài thực; live Chats/Contacts ngắn và Calls empty, nên không claim pagination/live long-list cho các tab đó. Synthetic long call list có coverage riêng.
4. Tap Search → một UnifiedSearchScreen, một editable field focused và Samsung IME; Back → đúng main_tab origin.
5. Tap + → menu có2actions. Chọn Tạo nhóm chỉ mở form, main chrome ẩn; Back về đúng tab. Không click Submit. Menu Tìm/thêm bạn mở shared search/IME và Back đúng origin.

Giữ các ca UI06 thật: demo02/demo03 username, displayName, allowed synthetic phone/public DTO, existing conversation/direct57, empty/stale query behavior, Recent only explicit selection, dedup/order, QA A→B→A history isolation; Search/Room/Login không giữ bottom bar. UI05 header/account assertions còn nguyên.

Full device suite15 tests PASS; rerun live evidence suite2/2 PASS (75.453s) tách filenames được ghi riêng để không lẫn gallery fixture. Ảnh live có cache prefix ui08_ và export về tên yêu cầu. synthetic_theme_gallery/ và theme-render-results.json là60 controlled render captures, không thay cho MainActivity evidence.

ThemeRoot kiểm LIGHT/DARK/SYSTEM/recreate giữ session/language và exact owner preference. cold_start_verification.py kiểm set Light→force-stop→verify, set Dark→force-stop→verify, finally restore exact original preference; không đổi OS settings. Kết quả cuối xem a71 logs/cold-start-results.json/final-environment.json.
