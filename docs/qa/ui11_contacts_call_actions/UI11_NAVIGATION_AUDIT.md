# UI-11 — Navigation audit

Scope: main navigation, Contacts friend actions and existing direct call entry/lifecycle. Owners: AUTH/CONTACTS + MEDIA/CALLS + shared root, with a minimal Backend signaling authorization fix. No feature/rubric gate is inferred from code alone. Existing Blue design is retained; Stitch NOT VERIFIED. The two reference images mentioned in the request were not supplied as inspectable image attachments; only the explicit interaction requirements were used.

Before: MainTab enum CHATS/CONTACTS/CALLS/PROFILE fed one MainTabScaffold; CALL_HISTORY had a selected main tab, detail route and a history VM/repository. FriendContactRow exposed a Quản lý TextButton. Room header already invoked launchCallWithPermissions -> CallViewModel.startWebRtcCall -> WebRtcCallClient + WebSocket call.signal. Contacts did not have call callbacks. Incoming collector was session-wide, independent of main tab.

After: MainTab contains CHATS/CONTACTS/PROFILE only. NavigationBarItem shares width equally. The existing single Scaffold remains; Search/Plus are unchanged. Legacy SkeletonRoute CALL_HISTORY and CALL_HISTORY_DETAILS enum values remain deserializable, but route getter normalizes either to CHAT_LIST before rendering/selection; their historical UI cases are unreachable placeholders. No history tab or new history destination is exposed. Restoring a route therefore preserves session and falls back to Chats. This legacy normalization is source-reviewed; A71 tests verify normal Activity recreation, not an injected old serialized bundle.

The CallHistoryScreen, details renderer, repository, Backend history API and PostgreSQL history data remain available in source. Engine/CallScreen/GroupCallScreen/incoming signaling are not deleted. A standalone history renderer test is compiled and run separately; it is no longer a main-tab navigation test.

| Entry | Destination | Back/end |
|---|---|---|
| Primary Chat/Contacts/Profile | one three-tab scaffold | normal main tab policy |
| Any primary + Requests | existing requests renderer | originating primary tab |
| Any primary + Create Group | existing form | originating primary tab |
| Search | existing UnifiedSearchScreen + IME | origin; keyboard first as before |
| Profile Privacy | existing privacy renderer | Profile |
| Contacts information | existing direct/create-or-get API + ChatRoom | Contacts |
| Contacts Phone/Video | auth/block-aware direct preflight -> shared permission flow -> existing CallScreen | previous Contacts context |
| Incoming direct signal | session-level collector -> CallScreen or notification | previous app context |
| Legacy Call History restore | Chats | normal Chats behavior |

No Git history operations; workspace snapshot has no .git. No database/schema/history removal.
