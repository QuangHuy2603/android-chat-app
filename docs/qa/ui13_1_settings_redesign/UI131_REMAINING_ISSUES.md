# UI-13.1 remaining issues

## Remaining scope

- Information, My QR, and Account management are intentionally preview-only, as requested.
- The design and live flow were validated on one physical device: Galaxy A71, Android 11/API 30. Other device sizes, system font-scale settings, and Android versions still need visual review.
- Logout requires network access to complete the existing session revocation flow.
- Android lint has 0 errors but reports 66 warnings and 2 hints; these include existing warnings outside the UI-13.1 changes.

## Device and account state

- The app remains installed and ADB reverse `tcp:18080` remains active.
- Backend and database health were UP at final verification.
- The test restored the initial logged-out state. It did not restore an authenticated session because the app had no saved session at test start; sign in again with a QA account before manual use.
- Temporary QA login material and test-only app-cache files were removed. No profile, friend, chat, or database content was changed by the draft-cancel test.

## Manual review recommendation

Review the Settings screen at the user's preferred font size and confirm the row spacing and fixed bottom Logout placement feel right before wider manual QA. The Privacy, Appearance/Language, and profile editor screens were exercised through the A71 UI test; the screenshots show the Settings entries plus light/dark theme states.
