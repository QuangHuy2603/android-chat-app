# UI-08.1 — Hai trạng thái Search

## Idle

MainScaffold selected là CHATS/CONTACTS/CALLS/PROFILE → một MainSearchTopBar. Parent nền BrandBlue ở Light hoặc primaryContainer navy-blue ở Dark. SearchEntry transparent: icon kính lúp + Tìm kiếm + vùng trống là một clickable target min48dp; bên phải gap8dp rồi nút +48dp. Không border, white pill, TextField, QR hoặc placeholder QR slot. Caption/icon Light dùng OnBrandBlue trên #0096FA (contrast5.025); Dark dùng onPrimaryContainer của palette đã kiểm UI08.

Bỏ FAB ở Chats nên chỉ một dấu +. Menu vẫn có Tạo nhóm và Tìm/thêm bạn, chỉ mở route; không tự submit group/request/call.

## Active

Tap Idle entry → beginSearch(origin) → UNIFIED_SEARCH hiện hữu. Main top/bottom bars ẩn theo cùng route logic; UnifiedSearchScreen render Back + TextField bo góc có auto FocusRequester/IME. Một editable search field, có Clear khi query không rỗng. Dark dùng resolved surface navy thay white cố định. Production UnifiedSearchScreen không sửa.

Back header xóa query/clear focus/hide IME và trả đúng origin. Hardware Back có thể đóng IME trước rồi về origin như UI06. Root trở lại Idle transparent, không tự mở bàn phím. Không thêm SearchScreen hoặc input state thứ hai. Recent/public metadata/account ID isolation/debounce/cursor/phone privacy giữ nguyên.

Title Gần đây vẫn là nội dung Calls. Profile actual avatar/name/settings là dữ liệu hồ sơ thật, không phải header lặp. Local call-history filter có nhãn riêng và collapsed mặc định như UI08, không biến thành global Search thứ hai.
