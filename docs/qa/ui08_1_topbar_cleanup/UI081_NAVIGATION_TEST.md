# UI-08.1 — Navigation và real-device proof

Samsung Galaxy A71/API30, MainActivity thật, production repositories → Backend QA18080/PostgreSQL QA55484. QA17/18/peers hiện hữu, không seed UI hoặc create relationships/groups/messages/calls.

Trong cả Light và Dark, trên cả4tabs:

- Assert main_search_top_bar/main_search_entry count1, current bottom tab selected đúng và reselect no-op; bar bounds bằng nhau giữa8 scenes.
- Idle entry không có EditableText; main_plus count1, không có old create-group FAB content description. Entry.right <= Plus.left, không chồng hit targets.
- Sample blank area của Idle entry bằng UiAutomation screenshot pixel: đúng màu parent blue, không phải white/surface pill. Đây là kiểm real MainActivity, không phải Compose preview.
- First-content tags chat_filters/contacts_sections/calls_content_title/actual_profile đo khi scroll ở top: gap không vượt40dp, loại trừ spacer app bar cũ64dp. Header chat tag absent, title Trang cá nhân absent, Danh bạ chỉ còn label bottom tab.
- Scroll content → top bar bounds không đổi. Live Chat/Contacts ngắn và Calls empty nên không claim live long-list pagination; Profile dài cuộn thật, long Calls có controlled render case riêng.
- Tap Search → một UnifiedSearchScreen/field focused, Samsung IME visible. Back → đúng tab, IME đóng, flat Idle pixel kiểm lại. Không mất session.
- Plus menu2actions; mở CreateGroup rồi Back đúng origin, không Submit; Tìm/thêm bạn mở cùng Search/IME và Back đúng origin.

Identity từ auth owner được assert qua editable profile_display_name, rồi quay Chats. Không giữ requirement UI05 chat header sau khi UI081 explicitly supersedes. Base live scenarios vẫn kiểm demo02/demo03 username/displayName, allowed synthetic phone/public DTO, existing direct57, Recent explicit selection/dedup/order, QA A→B→A isolation và Search/Room/Login chrome absence.

Ảnh required7 ở screenshots/, thêm Idle Dark4tabs và Plus menus để đối chiếu. Cache source ui081_* riêng để không bị synthetic gallery ghi đè. Idle/Active ảnh thật được xem trực quan; actual profile avatar do QA đã chọn không bị thay/tint. Source chỉ phản ánh mô tả tham khảo, không claim so pixel hai ảnh không được đính kèm.
