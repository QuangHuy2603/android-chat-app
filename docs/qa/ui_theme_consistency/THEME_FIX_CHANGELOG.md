# UI-03 — Files và phạm vi thay đổi

Tất cả path sau nằm dưới `android-app/app/src/`:

Window helper `applyThemeWindow` được gọi trước first app draw sau preload và khi root theme cập nhật, để background và bar appearance cùng dùng resolved choice.

| File | Thay đổi |
|---|---|
| main/java/vn/edu/hcmute/androidchat/MainActivity.kt | Initial DataStore preload ở lifecycleScope; default wallpaper không còn override bằng hex; thumbnail fallback semantic. |
| main/java/vn/edu/hcmute/androidchat/ui/theme/Theme.kt | Root ColorScheme tím, local onBackground, window background/system-bar icon appearance theo resolved theme. |
| main/java/vn/edu/hcmute/androidchat/ui/theme/AppStatusColors.kt | Mới: semantic success roles và solid wallpaper tint theo scheme. |
| main/java/vn/edu/hcmute/androidchat/feature/settings/data/AuthAppSettingsStore.kt | Dùng nguyên store; IO read fallback không xóa prefs. |
| main/java/vn/edu/hcmute/androidchat/feature/chat/ui/ChatThemeTokens.kt | Giữ token API cũ, chuyển palette static thành scheme getters. |
| main/java/vn/edu/hcmute/androidchat/feature/chat/ui/ChatListScreen.kt | onPrimary cho selected/brand backgrounds. |
| main/java/vn/edu/hcmute/androidchat/feature/chat/ui/ChatRoomScreen.kt | onPrimary, semantic error, wallpaper rendering; không đổi message/WebSocket logic. |
| main/java/vn/edu/hcmute/androidchat/feature/auth/ui/UserAvatar.kt | Default primary/onPrimary. |
| main/java/vn/edu/hcmute/androidchat/feature/groups/ui/CreateGroupScreen.kt | Selected foreground onPrimary. |
| main/java/vn/edu/hcmute/androidchat/feature/media/ui/MediaPickerScreen.kt | Semantic error/success containers; giữ media/video scrim. |
| main/java/vn/edu/hcmute/androidchat/feature/media/batch/BatchMediaScreen.kt | Fallback surface và errorContainer/onErrorContainer. |
| main/java/vn/edu/hcmute/androidchat/feature/media/wallpaper/WallpaperPickerScreen.kt | Outline/chip roles và preview wallpaper theo theme. |
| main/java/vn/edu/hcmute/androidchat/feature/media/call/CallScreen.kt | Chỉ palette/tint: background/surface/foreground/controls; không đổi signaling/renderers. |
| main/java/vn/edu/hcmute/androidchat/feature/media/call/GroupCallScreen.kt | Chỉ palette/tint: group-call surfaces/header/controls. |
| debug/java/vn/edu/hcmute/androidchat/feature/media/debug/DebugAppTheme.kt | Mới: debug hosts đọc production preference store và dùng cùng AndroidChatTheme. |
| debug/java/vn/edu/hcmute/androidchat/feature/media/debug/MediaDebugActivity.kt | Dùng DebugAppTheme. |
| debug/java/vn/edu/hcmute/androidchat/feature/media/debug/BatchMediaDebugActivity.kt | Dùng DebugAppTheme. |
| debug/java/vn/edu/hcmute/androidchat/feature/media/debug/VoiceDebugActivity.kt | Dùng DebugAppTheme; không thay recorder/player. |
| main/res/values/colors.xml | Window background role. |
| main/res/values/themes.xml | Platform light window style. |
| main/res/values-night/colors.xml | Mới: dark window background. |
| main/res/values-night/themes.xml | Mới: platform night window style. |
| test/java/vn/edu/hcmute/androidchat/feature/settings/AuthAppSettingsStoreTest.kt | Thêm cold DataStore reopen cho từng theme choice. |
| test/java/vn/edu/hcmute/androidchat/feature/settings/ThemePaletteTest.kt | Mới: semantic contrast, outgoing/incoming separation, wallpaper polarity. |
| androidTest/java/vn/edu/hcmute/androidchat/ThemeConsistencyDeviceTest.kt | Mới: production Composables trên A71 với synthetic states, light/dark/font/dialog/sheet/menu. |
| androidTest/java/vn/edu/hcmute/androidchat/ThemeRootDeviceTest.kt | Mới: App Root live switching, recreate, bars, language/session preservation, restore. |
| androidTest/java/vn/edu/hcmute/androidchat/ThemeColdStartProbeTest.kt | Mới: production preference API cho quy trình force-stop/relaunch có finally restore ở host. |

GroupMembersScreen, ContactsSearchScreen, StickerPickerScreen, LocationShareScreen, ProfileSettingsScreen và VoiceMessageScreen được sửa hiệu lực qua shared tokens/root/local content color; không cần sửa logic của chúng.

Không thêm icon/logo/gradient/animation, không thay kích thước hay bố cục chung. Các màu white/black còn lại ở video/media scrim có cặp tương phản, không phải nền screen. Không thay WebRTC/voice/upload/auth/backend/schema. Không xóa preferences, không uninstall/clear data, không thay Git history.

Tài liệu/evidence trong thư mục này; README khai báo AI. Workspace snapshot không có .git để tạo diff/commit hợp lệ; không tự tạo lịch sử. Các source changes cần nhóm review như thường lệ.
