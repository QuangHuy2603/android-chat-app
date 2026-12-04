# TASK REPORT - Offline restore, notification names, chat insets

- Scope: user-reported issues 4, 5, 6; AUTH / CHAT / MEDIA and shared MainActivity wiring.
- Priority/window: fixes to existing auth/chat P0 and push P1; no new planned milestone claimed.
- Status: code changes complete; build/tests/device verification NOT RUN for this revision.
- Sources: AGENTS.md, rubric and team plan inspected in this session; current auth/WS/push contract and existing UI. Stitch/UI reference NOT VERIFIED.
- Branch: codex/stable-local-qa; no commit/push/merge. Existing unrelated changes preserved.

## Changed code

- AUTH: AuthModels.kt adds local AuthResult.isOffline; AuthSessionManager.kt adds valid cached-session reads, account-bound profile updates/cleanup; AuthRepository.kt falls back to the cached user/session on transient failures and persists successful GET /users/me results; AuthViewModel.kt retries offline validation with backoff and cancels retries on logout.
- CHAT/shared Android: MainActivity.kt tolerates unavailable token refresh during offline startup and reconnects when validation succeeds; ChatListViewModel.kt can restore cached conversations without a network token. ChatRealtimeTransport.kt and ChatRealtimeParser.kt retain senderName/conversationTitle. CallSessionApi.kt retains callerName. Notification handlers use payload names, current ViewModel state, then a generic label.
- Backend: new chat/NotificationSenderNames.kt resolves server-owned names; ChatWebSocketRoutes.kt decorates events before both WS/push dispatch; Application.kt wires AUTH profile lookup; media/FcmPushService.kt forwards sender/caller names and uses them for titles.
- UI: ChatRoomScreen.kt moves IME/navigation bar padding to bottomBar, removes root IME padding, explicitly consumes content padding, and waits for ModalBottomSheet.hide() before running action callbacks that remove the sheet.
- Tests: new OfflineSessionRestoreTest.kt and NotificationSenderNamesTest.kt; additions to AuthViewModelTest.kt and StableCallParserTest.kt.
- Documentation: docs/api-contract.md and README AI disclosure.

## Verification limits

- No Gradle build, APK packaging, installation, unit/integration or device test was run for these changes, following the user's code-only instruction. Earlier task's passing tests/APK do not validate this revision.
- Static diff/encoding checks only. Test sources cover cached offline restore with both valid and expired access tokens, server outage/recovery, refresh 401, local refresh expiry/revocation, session ownership, ViewModel background validation, notification name parsing and backend enrichment/FCM propagation.
- SM_A715F (R58N221253X) keyboard/sheet behavior remains NOT TESTED with this code. Need a subsequently authorized build/install to verify actual system insets, sheet animation and font/rotation behavior.
- Real FCM delivery and two-device behavior remain NOT TESTED for this revision.
- No schema, migration, dependency, production configuration or credentials changed. Optional event fields remain backward compatible.

## Subsequent device checks

Cold-start offline with valid refresh session, including an expired access token: cached account and conversations should open. Restore network: profile validation and chat reconnection should resume; revoked/expired refresh sessions should return to login. Check WS/FCM message/call notification names for a new conversation before its list entry loads. On the A71, repeatedly open/close keyboard and the message action sheet, including Reply/Edit/Forward, then rotate and check that no extra white area remains below the composer.
