# UI-13.1 Settings redesign

## Delivered layout

The Profile V1 screen remains separate. Its Settings action opens a dedicated Settings screen with a blue top bar. The title uses the authenticated display name and falls back to the username when the display name is blank. Back returns to Profile V1.

The Settings screen contains the requested groups:

| Group | Row | Behavior |
|---|---|---|
| Thông tin | Thông tin | Preview only |
| Thông tin | Đổi ảnh đại diện | Opens the existing profile editor |
| Thông tin | Cập nhật giới thiệu bản thân | Opens the existing profile editor |
| Cài đặt | Mã QR của tôi | Preview only |
| Cài đặt | Quyền riêng tư | Opens the existing privacy screen |
| Cài đặt | Quản lý tài khoản | Preview only |
| Cài đặt | Giao diện và ngôn ngữ | Opens the preference screen |
| Bottom action | Đăng xuất | Pinned at the bottom and requires confirmation |

The seven menu rows keep their existing click boundaries. Preview-only entries have no click action. The menu area scrolls independently; Logout remains visible at the bottom on shorter and taller layouts.

## Appearance and language

Theme choices remain Device, Light, and Dark. Language choices remain Device, Vietnamese, and English. Both use the existing `AuthAppSettingsStore` DataStore. A preference update starts immediately from the tap callback, performs disk work on IO, updates the app theme/localized resources, and survives Activity recreation.

## A71 screenshots

- [Settings light, Vietnamese](screenshots/settings_top.png)
- [Logout pinned at screen bottom](screenshots/settings_bottom_logout.png)
- [Appearance and language controls](screenshots/appearance_language.png)
- [Privacy entry in Settings](screenshots/privacy_entry.png)
- [Settings in dark theme and English](screenshots/settings_dark.png)

All screenshots were captured from the Samsung Galaxy A71 (SM-A715F, Android 11/API 30) during the final successful live test. The display contains the QA demo account name only.
