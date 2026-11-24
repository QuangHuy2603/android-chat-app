# UI19 — Source audit

2026-11-22. Scope: direct conversation info, AUTH password re-check, local settings and notification integration.

- ConversationInfoScreen: read-only preview; pencil and search/mute/rows disabled. Keep shared ConversationInfoMediaSection for groups.
- WallpaperPreferences and WallpaperPickerScreen exist; current picker commits on selecting a tile. Add owner scope to avoid shared preference leakage.
- ChatRoomViewModel.searchInConversation and message jump exist; reuse. Guard late search results against conversation/query changes.
- MainActivity.openAttachmentMessage downloads with authenticated media API and opens a narrow FileProvider URI via ACTION_VIEW. Reuse, including explicit unsupported-viewer error.
- Existing ChatApiService paginated conversation/history APIs and authorized group membership/add APIs provide real common groups, gallery and selection.
- ProfileToolsViewModel/backend support independent message/call blocks. Reuse their endpoints; changes only on Apply.
- No conversation mute/alias/hidden/delete API exists. Add account+conversation device-local presentation settings; no schema migration and no peer profile edits. Delete means remove local list entry, not erase server history.
- Password verification needs JWT-owner re-authentication with backend BCrypt; new authenticated endpoint has a bounded five-attempt/five-minute window, no new session.
- ChatNotificationManager covers foreground WS and FCM notifications; gate both using active encrypted session owner. Incoming call presentation also honors local call alert setting.
- Hidden/deleted recovery: authenticated Unified Search by matching original name/alias (query >=2 characters) can reopen even a non-friend direct conversation. Hidden stays excluded from the main list and message previews until explicitly switched off; local deletion clears only when the user explicitly reopens. Contacts remains another route when available.
- Existing groups/topbar/call buttons remain in scope only for regression, no redesign.

AGENTS, API contract, group plan and rubric summary checked. docs/architecture.md absent. UI reference: NOT VERIFIED; no reference image attached to UI19. Use requested layout and existing Material3/theme components. No Git repository in this workspace. AI-assisted changes require member review.
