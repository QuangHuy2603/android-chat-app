# UI18 — Direct Info

Chat List → Direct room → vùng tên/blank title → ConversationInfoScreen hiện có → Back → đúng room. Không tự mở OtherUserProfile khi nhấn tên. Callback xem hồ sơ thật được chuyển vào quick action Xem trang cá nhân của Direct Info; hồ sơ vẫn dùng OtherUserProfileScreen/UI17 authorization hiện có, Back trở về Info.

Giữ layout Direct Info, các sections/media/preview actions. Caption nói rõ Profile khả dụng, các chức năng chưa hỗ trợ vẫn là preview. Avatar lấy đúng peer ID từ resolver hiện có khi cần, không lấy conversation ID làm user ID. Không sửa Profile/Privacy screen hay Backend.

Root hardware Back tách OTHER_USER_PROFILE khỏi CONVERSATION_INFO; Info luôn trở về ChatRoom, không dùng nhầm return route từ QR/profile. Direct room draft, conversationId và messages vẫn giữ khi đi qua Info/Profile/Back. Double tap không push screen trùng.

A71 live test kiểm blank-title touch, không có profile screen trước khi nhấn action Profile, chuỗi Back và unsent draft/ID. Count conversation và messages trước/sau navigation không đổi. Screenshot direct_conversation_info là UI thật trên tài khoản QA tổng hợp.
