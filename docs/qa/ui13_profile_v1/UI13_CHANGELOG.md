# UI-13 — Changelog

Production changes under android-app/app/src/main/:

- java/vn/edu/hcmute/androidchat/feature/settings/ui/ProfileScreen.kt (new): ProfileTopBar, read-only ProfileScreen and uniform personal/work rows.
- java/vn/edu/hcmute/androidchat/core/session/MainTabScaffold.kt: optional custom profile topbar slot; PROFILE no longer renders MainSearchTopBar; Chat/Contacts unchanged; one scaffold and three equal navigation items retained.
- java/vn/edu/hcmute/androidchat/MainActivity.kt: existing PROFILE_SETTINGS enum is now the main read-only Profile destination; new SETTINGS detail uses existing ProfileSettingsScreen. Settings Back returns main Profile; Privacy Back returns Settings; UI10 synchronous discard policy now watches the editor SETTINGS route. Existing auth session-key/store fencing retained.
- java/vn/edu/hcmute/androidchat/feature/settings/ui/ProfileSettingsScreen.kt: optional settingsMode labels header Cài đặt and existing editor heading Chỉnh sửa hồ sơ. Existing fields/avatar/Save/theme/language/privacy/logout callbacks and logic unchanged.
- res/values/ui13_strings.xml and res/values-vi/ui13_strings.xml: localized profile section labels, not-provided and Settings/editor headings.

No AuthRepository/ViewModel/Backend/DB/Media/WebRTC changes. No new user-data cache, personal models or setters. AI assistance used for source/tests/reports; team review and explanation required. No Git operations (workspace snapshot is not a Git checkout).

Existing live navigation tests are updated for the explicit change: Profile has no Search/+; editor/Privacy/logout are reached through gear. Search/Plus assertions remain on Chat/Contacts, editor Save assertions remain in Settings, and no business assertion is removed to conceal a failure. Controlled old combined-editor tests remain usable as component coverage.


Tests added: Ui13ProfileRenderTest (2 controlled cases) and Ui13ProfileLiveTest (real MainActivity). Ui06UnifiedSearchLiveTest follows new Profile gear/Settings/Privacy/logout navigation while keeping Chat/Contacts Search/Plus assertions. Ui10FormIntegrityDeviceTest helper follows relocated editor/back for future reuse (the unrelated group creation portion was not rerun in this task). Existing AuthViewModel181unit regression remains unchanged and PASS.
