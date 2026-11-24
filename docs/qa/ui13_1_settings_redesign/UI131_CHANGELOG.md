# UI-13.1 change log

## Production changes

- `android-app/app/src/main/java/vn/edu/hcmute/androidchat/feature/settings/ui/SettingsScreens.kt`
  - Added the dedicated Settings list, preview-only entries, Logout confirmation, Appearance/Language screen, and shared blue route top bar.
  - Split the scrollable settings rows from the fixed bottom Logout action.
- `android-app/app/src/main/java/vn/edu/hcmute/androidchat/feature/settings/ui/ProfileSettingsScreen.kt`
  - Retained the existing profile editor as a separate route with explicit Save and draft discard on Back.
- `android-app/app/src/main/java/vn/edu/hcmute/androidchat/MainActivity.kt`
  - Wired Settings, Profile editor, Appearance/Language, and Privacy routes.
  - Routed logout through the existing auth session cleanup and push unregister flow.
  - Persisted theme/language taps through the existing DataStore on IO, starting the callback immediately.
- `android-app/app/src/main/res/values/ui131_strings.xml`
- `android-app/app/src/main/res/values-vi/ui131_strings.xml`
  - Added English and Vietnamese labels for the new Settings UI.

## Test and evidence changes

- Added `Ui131SettingsLiveTest.kt` for A71 Settings navigation, preference updates and Activity recreation, preview-only entries, privacy navigation, profile draft cancellation, and logout confirmation.
- Added `Ui131SettingsRenderTest.kt` for the menu and preference control rendering.
- Updated Profile V1 rendering and affected device tests to account for the separate Settings screen and pinned Logout row. Logout tests now assert that the fixed row is visible instead of scrolling it into view.
- Added `device_evidence.py` for private QA account staging, sanitized result collection, and removal of temporary app-cache artifacts.
- Captured five final A71 screenshots under `screenshots/`.

No backend, database schema, authentication policy, or chat data code was changed. No credentials were added to source, reports, or screenshots. Temporary QA credentials and test screenshots were removed from the app-private cache after collection.
