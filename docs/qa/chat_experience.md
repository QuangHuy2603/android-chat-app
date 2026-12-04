# TASK REPORT - Chat experience items 7-10

- Status: implementation updated; build/unit/integration/device verification NOT RUN for this revision, per user's code-only/no-APK instruction.
- Owner/scope: CHAT (pin, shared appearance, aliases), MEDIA (wallpaper palette), AUTH (read-only profile empty state), shared navigation integration.
- Priority/window: improvements to existing P0 chat/profile and P1 pin/wallpaper; no milestone completion claimed.
- Sources: session AGENTS.md/rubric/team plan; current API contract, repositories and existing UI. Stitch/UI reference NOT VERIFIED for ChatRoomScreen, wallpaper picker and ProfileScreen.
- Branch: codex/stable-local-qa; no commit/push/merge. Existing unrelated changes retained.

## Changes

- Ghim/bỏ ghim: localized Snackbar after successful REST confirmation, unique notice sequence and explicit consumption. REST failures show the existing error path; no false success notice or duplicate WS notice.
- Shared wallpaper: authenticated GET/PATCH /conversations/{id}/appearance; active-member authorization, existing direct block policy, validated palette, atomic revision increment in existing conversations.metadata. No migration or new dependency. WebSocket event reaches all active participants; the room fetches on entry/reconnect and ignores older revisions or updates for another room.
- Both wallpaper selectors call the shared API. Local UI changes after server acknowledgment/event; failed writes retain the old wallpaper and show a localized error. Added the requested pink preset. Old local choices are not silently uploaded or used as shared truth.
- ProfileScreen: when the peer has no bio or shared detail fields, display a neutral localized information card while retaining avatar/name. Hidden data remains hidden.
- DirectConversationPreferences: every write publishes a shared in-process StateFlow revision after SharedPreferences.apply updates memory. MainActivity collects it and recomputes list aliases. No WeakHashMap listener dependency; account-keyed storage, local nickname behavior and no alias notifications remain intact.

## Files

Backend: chat/ChatModels.kt, ChatRepository.kt, ChatRoutes.kt; new tests
ConversationAppearanceTest.kt and integrationTest/PostgresConversationAppearanceTest.kt.

Android: MainActivity.kt; feature/chat/data/DirectConversationPreferences.kt,
ChatApiService.kt, ChatRealtimeParser.kt, ChatRealtimeTransport.kt;
feature/chat/model/ChatModels.kt, viewmodel/ChatRoomViewModel.kt, ui/ChatRoomScreen.kt;
feature/media/wallpaper/WallpaperPreferences.kt and WallpaperPickerScreen.kt; feature/settings/ui/ProfileScreen.kt;
res/values/chat_experience.xml and res/values-vi/chat_experience.xml.
Tests: ChatViewModelsTest.kt, new androidTest/ChatExperienceStateTest.kt.
Documentation: README.md, docs/api-contract.md, this report.

## Verification and integration

- Static diff/UTF-8/XML/palette checks only; no Gradle invocation, APK generation/install or device test for this revision. Prior builds/test counts do not validate these changes.
- Added test sources for REST authorization/validation and peer WS delivery; PostgreSQL persistence across repository recreation and preservation of unrelated metadata; stale appearance revisions, other-room events, failed wallpaper update; pin notice consumption; profile empty state and multi-instance alias revisions.
- Device validation remains NOT TESTED on SM_A715F (R58N221253X). After an authorized build, run the matching backend and two clients: pin/unpin and verify Snackbar, set pink/default from each side, reconnect the other client and reopen the room, confirm shared theme. Rename a peer, leave/reopen the list, confirm alias immediately and no notification on either side. Check an empty peer profile in VI/EN and small/large-font layouts.
- Existing metadata schema suffices; the backend with these endpoints/events must run alongside updated Android. Real database/WS/UI behavior has not been executed for this revision.
- No credentials, production data or external copied code introduced. AI assistance disclosed in README.
