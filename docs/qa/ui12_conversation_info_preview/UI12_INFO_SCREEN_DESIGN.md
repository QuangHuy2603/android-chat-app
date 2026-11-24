# UI-12 — Conversation info design

A separate full-screen Scaffold, no main bottom navigation. Blue TopAppBar contains real Back, title Thông tin, and a non-actionable Edit glyph with disabled semantics and localized unavailable stateDescription. The only OnClick action in this screen is Back. No fake callback/toast, not-even-hidden repository action.

Layout in scrollable LazyColumn:

1. Centered 88dp UserAvatar and conversationTitle, two lines/ellipsis. Avatar URL is from an already-loaded session-owned User whose ID matches roomState.peerUserId (friends/search/recent), otherwise existing initial fallback. No hardcoded name, personal fixture or new profile fetch. A failed avatar download falls back using existing UserAvatar behavior.
2. Visible concise preview notice, followed by equal-width quick actions: Tìm tin nhắn, Xem trang cá nhân, Tắt thông báo. Icons sit in semantic secondary containers; labels wrap and grow at large font. All merge disabled semantics and expose no click action.
3. Ảnh, file, link: show up to four already-loaded, unrecalled real attachments with their own type icon and sanitized message metadata. These are metadata preview cards, not downloaded image thumbnails or a complete gallery. No fake images, links, media counts or extra download. If none are loaded, the empty message explicitly says no attachments in loaded messages, not that the entire conversation has no media.
4. Nhóm chung (no invented count), Thêm [current name] vào nhóm (max2lines/ellipsis), Thông báo, Sắp xếp và phân loại, Dịch trò chuyện, Ẩn trò chuyện, Bảo vệ trò chuyện, Báo xấu. Consistent 56dp minimum rows, 20dp horizontal padding, 24dp semantic icons, standard typography/dividers. Rows are UI-only disabled semantics, not clickable controls.

Scaffold system insets + content padding keep the last item above navigation area. One LazyColumn scrolls everything below header; metadata has a small horizontal list when available. The profile/title comes from the current conversation, never an unrelated profile. No count of common groups is shown because no trusted source exists in current data. No notification/category/group/privacy mutation is connected. Backend/business functionality for every preview item remains NOT IMPLEMENTED BY DESIGN.
