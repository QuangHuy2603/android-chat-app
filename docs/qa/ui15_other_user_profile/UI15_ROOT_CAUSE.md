# UI-15 — Nguyên nhân

DirectChatTopBar trước đây chỉ render Text tại title, không có callback mở profile. Icon ba gạch đã có onConversationInfoClick riêng và không phải nguyên nhân. roomState đã có peerUserId từ conversation metadata.

UI14 source thực tế có bảy PersonalField, filter theo owner/friend, kiểm block và PostgreSQL JSONB. Endpoint personal-information chỉ trả các fields, chưa gộp identity/avatar/bio. UI15 thêm endpoint đọc tối thiểu /users/{userId}/profile, không thay schema.
