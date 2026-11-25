# UI-03 — Theme audit trước sửa

Kết quả sau sửa: 11 screen Composables có palette độc lập sai theme (9 consumer của ChatStitchTokens và Call/GroupCall); direct/group room dùng chung nên tương ứng 12 luồng hiển thị. Contacts và Profile/Settings bị ảnh hưởng một phần ở avatar dùng chung. Không cộng các trạng thái/alias thành màn hình độc lập. Bản sửa dùng lại DataStore và App Root, đã kiểm 15 production UI components / 18 scenario cơ sở ở cả Light/Dark trên A71; chi tiết trong LIGHT_DARK_SCREEN_MATRIX.md. Ảnh render tổng hợp không được coi là functional E2E.

Đã đọc root Theme/Color, MainActivity, DataStore, enum preference, các Screen và tokens dùng chung, resources/style. Phạm vi màu/theme, không thay layout/icons/network. Source inventory chi tiết static-audit-before.json.

| Screen/component | Vấn đề | Root cause | Cách sửa | Ảnh hưởng |
|---|---|---|---|---|
| Root + startup | Initial SYSTEM trước DataStore; bars theo device | collect initial SYSTEM; enableEdgeToEdge chưa đồng bộ preference | Chờ preference trước first app draw, đồng bộ window bars từ resolved theme | Toàn app |
| Chat List | White cards/light background/blue tokens, selected white text | ChatStitchTokens static light-only | Semantic token getters + onPrimary | Cao |
| Direct/Group Room | Background/bubbles/menu/pins/composer light-only; white outgoing on dark primary | Tokens static; default wallpaper luôn override background | Global roles, paired foregrounds; default wallpaper theo theme | Cao |
| Create Group / Members | Tokens light-only, selected white text | Shared tokens | Semantic roles | Cao |
| Contacts + Profile/Settings | Material3 chrome đã đúng; avatar blue cố định | UserAvatar default colors độc lập root | primary/onPrimary mặc định | Cục bộ |
| Media Picker / Batch | Light error/status/fallback cards | Tokens + literal containers | errorContainer/onErrorContainer, semantic success/surface | Cao |
| Sticker / Location / Wallpaper picker | Tokens light-only, border/chip white | Tokens/literal containers | Roles; giữ màu swatch wallpaper như nội dung lựa chọn | Vừa |
| Call / Group Call UI | Luôn navy/dark dù chọn Light; labels trắng cố định | Screen tự palette | surface/onSurface/primary-container; giữ paired video scrim | Cao |
| VoiceMessageScreen | Material3 mặc định | Không có palette riêng | Kiểm render; không đổi nghiệp vụ | Kiểm chứng |
| Dialog/sheet/menu | Các dialog Material3 kế thừa root; nội dung chat dùng static tokens | Root và tokens bị chia cắt | Chuẩn hóa màu nguồn chung | Cao |
| Native style/window | Chỉ platform Light theme | Không có values-night/window background | Night resources + runtime bars + first-draw gate | Toàn app |

Các màu được giữ có chủ đích: nội dung ảnh/video, Color.Transparent, black/white scrim phủ media có cặp tương phản, màu swatch wallpaper do người dùng chọn; màu trạng thái cần mapping phù hợp theme. Không sửa DocumentsUI/system picker hoặc theme hệ thống Samsung. Không coi isSystemInDarkTheme tại App Root để resolve SYSTEM là lỗi; chỉ không dùng nó để bỏ qua explicit preference ở screen.
