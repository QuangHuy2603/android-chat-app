# UI-13 — Settings/editor access

| Entry | Destination | Back |
|---|---|---|
| Main Profile tab | read-only Profile V1 + custom username header, footer selected Profile | existing main navigation |
| Profile gear | SETTINGS detail | Profile V1, footer restored |
| Settings editor | existing avatar/displayName/bio + Save | same Settings page; save updates authenticatedUser.user |
| Settings theme/language | existing immediate preference setters | same behavior |
| Settings Privacy below Language | existing ContactsSearchScreen PRIVACY | Settings, then Profile |
| Settings Logout | existing AuthViewModel.logout and registrar cleanup | login root/new session |
| Chat/Contacts Search/+ | existing UnifiedSearch/CreateGroup/Requests | origin main tab |

No new Activity or second scaffold. Settings hides main header/footer and displays existing combined ProfileSettingsScreen with Cài đặt header and Chỉnh sửa hồ sơ section. This is the minimal reorganization: edit fields are directly accessible on Settings instead of adding an extra empty Edit Profile route/button. Theme, language, privacy and logout stay below them; Privacy remains immediately after Language.

UI10 preservation: pending avatar/name/bio stay in AuthViewModel editor state only. Profile V1 consumes saved User. Route transition wrapper discards/cancels the SETTINGS draft on every departure (including Privacy), exactly where the editor now lives; it does not clear on rotation/background while still in Settings. Save still validates, locks duplicates, defers avatar POST until Save, checks owner/session/generation and handles failure. This task does not modify those business methods. The known separate text/avatar commit and ambiguous-network limitations of UI10 remain.

SessionViewModels.bind and key(sessionId) are unchanged. Logout/switch produces a fresh main route and no old profile/edit draft. Theme/language preferences are not cleared. Late profile-response fencing remains in existing unit tests; no global profile cache is introduced.


Verified on A71: actual Settings entry/header, unsubmitted display-name discard on Back, Privacy/Android Back nesting, logout/demo01-to-demo02 identity, and dedicated non-demo Save name/bio/avatar reflected on Profile. DB and downloaded PNG hash confirm fixture persistence. Avatar selection injection bypasses only the system picker for QA input; actual SAF UI is NOT TESTED and unchanged.
