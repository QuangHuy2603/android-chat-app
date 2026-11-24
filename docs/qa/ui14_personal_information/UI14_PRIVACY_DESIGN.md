# UI-14 — Field privacy

Mỗi field lưu {value,visibility}. Ba mode: PUBLIC, FRIENDS, ONLY_ME. Field mới/missing mặc định rỗng/ONLY_ME. Không dùng hoặc thay đổi phone discovery hay cột privacy_settings hiện có.

Backend AuthService xác định owner từ JWT/session. Đọc hồ sơ người khác phải qua current active user, block giữa hai user và friendship hiện tại. Pending không được coi là friend. Mỗi field được lọc trước khi serialize: owner thấy mọi giá trị; PUBLIC cho viewer hợp lệ; FRIENDS chỉ owner/friend; ONLY_ME chỉ owner. Hidden value là null, không gửi giá trị thật. Visibility của field ẩn trở về ONLY_ME. Cache-Control no-store.

Các endpoint Search/PublicUser/token/WebSocket/metadata hiện có không được bổ sung những trường mới; do đó không phát tán thông tin mới qua các đường này. Chỉ có PATCH /users/me/personal-information; không nhận target user ID trong body để quyết định owner. API cũ không đổi.
