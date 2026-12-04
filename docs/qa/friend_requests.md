# TASK REPORT - Friend requests

- Task: requested friend-request notifications, incoming badges and relative timestamps.
- Owner/module impact: AUTH (contacts/routes), CHAT (WS parsing/registry wiring), MEDIA (FCM/notifications), shared navigation.
- Priority/window: P0 friends baseline D09-D13; P1 push integration D18-D23; this is an explicit supplementary user request.
- Status: implementation and automated checks PASS; device acceptance NOT TESTED.
- Sources checked: AGENTS.md; docs/requirements/rubric_vn.pdf; team plan at C:/mobile_ute/mobile-main/ke_hoach_40_ngay_android_chat_kotlin.md; docs/api-contract.md. docs/architecture.md is absent.
- Stitch: UI reference NOT VERIFIED / VISUAL_UNVERIFIED for MainTabScaffold, MainSearchTopBar, FriendRequestRow; requested badges/time text added to current UI.
- Branch: codex/stable-local-qa. No commit/push/merge. Existing worktree changes retained.

## Files in this change

Backend: auth/AuthRoutes.kt, auth/AuthService.kt, Application.kt, media/FcmPushService.kt;
tests AuthRoutesTest.kt and media/FriendRequestPushTest.kt.

Android: MainActivity.kt; core/session/MainTabScaffold.kt, MainSearchTopBar.kt;
feature/chat/data/ChatRealtimeTransport.kt, ChatRealtimeParser.kt;
feature/contacts/viewmodel/ContactsViewModel.kt, ui/ContactsSearchScreen.kt,
new ui/FriendRequestTime.kt and model/FriendRequestAge.kt;
feature/media/push/ChatNotificationManager.kt, AppFirebaseMessagingService.kt;
new res/values/friend_requests.xml and res/values-vi/friend_requests.xml;
tests ContactsViewModelTest.kt and new FriendRequestEventsTest.kt.
Documentation: README.md AI disclosure, docs/api-contract.md, this report.

## Behavior

Successful create/accept/reject/cancel emits friend_request.created/updated to both
participants. Existing authorization and HTTP responses remain intact. For these events
only, offline registry callbacks dispatch FCM to the non-acting participant. Payload
contains request/status/account/event identifiers; no phone/email or profile content.
Android refreshes at session readiness, on WS events and reconnect, superseding any old
in-flight snapshot. Notifications use active-account checks and common WS/FCM dedup IDs;
both cold and warm notification intents open FRIEND_REQUESTS for the matching account.
Contacts tab, plus button and requests menu show the pending incoming count, hiding zero.
Both incoming/outgoing rows show VI/EN relative time, update every 30 seconds while composed,
ignore malformed timestamps and clamp future clock skew to Just now.

## Verification - 2026-12-04

- Backend: `backend/gradlew.bat test --no-daemon --no-configuration-cache` PASS, 88 tests, zero failures/errors/skips.
- Android: `android-app/gradlew.bat testDebugUnitTest assembleDebug --no-daemon --no-configuration-cache` PASS, 225 tests, zero failures/errors/skips; final resource rebuild PASS.
- Added backend regression exercises actual Ktor REST -> authenticated WS frames for create/reject/cancel/accept, wrong-owner 404 and DELETE 204.
- Added offline push test covers all four statuses, no offline recipients, actor exclusion and stable per-account event IDs.
- Added Android parser, relative time boundary/offset/invalid/future timestamp tests; ViewModel test verifies realtime refresh cannot be overwritten by an older in-flight response.
- git diff --check PASS (pre-existing CRLF warnings only).
- APK: android-app/app/build/outputs/apk/debug/app-debug.apk.
- PostgreSQL integration tests NOT RUN: no schema/repository persistence change; route tests use the existing in-memory test repository.
- UI/device/real FCM delivery NOT RUN: no two-account device acceptance in this task. Build/tests do not establish real FCM delivery or visual verification.
- No new dependencies, migration, credentials, production changes or copied external code. AI assistance disclosed in README.

## Next integration check

Install the APK and run the matching backend. On two authenticated devices, create a request:
verify recipient WS refresh/three badges, then accept/reject/cancel and confirm both lists.
Disconnect the recipient WS, send a fresh request, verify one FCM notification and tap it
from a cold start and while the app is open. Check that another logged-in account cannot
open the notification target. Check timestamps and zero-count badges in VI/EN, rotation,
large font and offline/reconnect states. Real FCM requires the existing Firebase credentials,
registered device token and Android notification permission.
