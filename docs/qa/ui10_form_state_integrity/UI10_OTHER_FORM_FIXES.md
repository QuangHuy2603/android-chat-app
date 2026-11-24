# UI-10 — Other forms and scope

Additional related repair: unsaved Profile display name/bio are discarded with the pending image on route departure instead of reappearing when the same session returns. Save/job races and AUTH refresh ownership checks are hardened alongside these two forms. Group HTTP failures now retain status information in ChatHttpException (IOException subtype), allowing known rejection vs unknown transport outcome without changing Backend contracts.

No evidence justified converting immediate theme, language, wallpaper, role/relationship or message actions into Save forms. Chat text/reply/edit drafts intentionally retain existing behavior. Membership add/remove/leave use their existing explicit action/confirmation; there is no separate rename/group-avatar form in current Android source. Single/batch attachments inspect selection without upload until their explicit upload action. No production changes to those flows, media/voice/WebRTC or search repository.

See UI10_FORM_AUDIT.md for source-level commit points and evidence limits. Static review is not live mutation PASS. No acceptance/rejection/block/profile update/group change was performed on demo01–demo10.

## Production files changed

Under android-app/app/src/main/:

- java/vn/edu/hcmute/androidchat/MainActivity.kt — remembered route state with synchronous departure policy.
- java/vn/edu/hcmute/androidchat/feature/auth/viewmodel/AuthViewModel.kt — pending avatar, deferred commit, draft reset, job/generation/session fences.
- java/vn/edu/hcmute/androidchat/feature/auth/data/AuthRepository.kt — refreshed-token retry fenced to captured owner session.
- java/vn/edu/hcmute/androidchat/feature/auth/ui/UserAvatar.kt — optional local in-memory preview.
- java/vn/edu/hcmute/androidchat/feature/settings/ui/ProfileSettingsScreen.kt — preview wiring; picker log says preview, not upload.
- java/vn/edu/hcmute/androidchat/feature/groups/viewmodel/CreateGroupViewModel.kt — flow reset, lock, cancellation/generation and unknown-result guard.
- java/vn/edu/hcmute/androidchat/feature/groups/model/GroupModels.kt — outcomeUncertain gating.
- java/vn/edu/hcmute/androidchat/feature/groups/ui/CreateGroupScreen.kt — localized unknown-result message.
- java/vn/edu/hcmute/androidchat/feature/chat/data/ChatApiService.kt — HTTP status retained in IOException subtype.
- java/vn/edu/hcmute/androidchat/core/session/MainSearchTopBar.kt — light-only foreground/background roles.
- java/vn/edu/hcmute/androidchat/ui/theme/Color.kt — light search-bar token only.
- res/values/ui10_strings.xml and res/values-vi/ui10_strings.xml — unknown group result warning.

Tests: AuthViewModelTest, CreateGroupViewModelTest, ThemePaletteTest, Ui06UnifiedSearchLiveTest (new pixel oracle for the explicit color change), and new Ui10FormIntegrityDeviceTest. Backend files unchanged. AI assistance was used for these fixes/tests/reports; the team should review and be able to explain them.

Beyond the two reported bugs, one related stale-profile-draft defect was fixed. Three related safeguards were added: submit locking, late job/response ownership fencing, and group unknown-outcome handling. These are classified as static race risks, not claimed as three independently reproduced device incidents.
