# TASK REPORT — Call experience items 11–16

- Status: code and regression sources updated; NOT TESTED. Owner scope: MEDIA call lifecycle/rendering/notifications, CHAT call cards and navigation, AUTH read-only display-name lookup. No individual team ownership or milestone completion is asserted.
- Sources checked: repository AGENTS.md, current contract, supplied device diagnostics and reference image `media_1796395117416_4e5f0003.png`. The reference image was inspected; exact rendering on Stitch/devices remains NOT VERIFIED.
- Branch: `codex/stable-local-qa`; no commit/push/deploy. Existing unrelated modifications preserved.
- Android build/APK: NOT RUN per user's code-only instruction. Backend build/tests, unit/UI/integration tests and migrations: NOT RUN. Devices SM_A715F and SM_N920C: NOT TESTED ON DEVICE.

## Implementation

1. Caller names: carry profile `callerName` on invitation/recovery; pass it into CallViewModel. MainActivity, VM and push notifications prioritize the local conversation nickname. Remove numeric name fallback from CallScreen.
2. Timeout: keep ringing at 30 seconds. Use MISSED for unanswered ringing and ERROR for failed negotiation/reconnection. Close either terminal UI; caller gets a brief explanation, recipient gets a deduplicated missed-call notification via runtime/WS/FCM. Manual end/decline behavior stays on ENDED/DECLINED. Late snapshots cannot reopen a dismissed call.
3. Call cards: backend records terminal outcome and connection/end times. `/calls/connected` is triggered by native connection callbacks (direct/group), rather than merely accepting a call. Store a SYSTEM message with an idempotent call-derived UUID; persist a pending flag and retry failed publication. Card shows voice/video title, duration for completed calls, red unsuccessful status/time, and Gọi lại through the room's existing call action. Do not emit ordinary message notifications for SYSTEM cards.
4. Signaling: reset negotiationId/offerSent at start/incoming/teardown, clear group negotiation maps, apply offers buffered before acceptance. Runtime installs its collector after retaining the VM and only claims signal ownership when an owner exists. Added diagnostics for offer/answer epochs, native signaling/ICE states and first renderer frames, excluding SDP/candidate contents.
5. Native lifecycle: serialize WebRTC operations/SDP continuation/close on a dedicated executor; deliver VM callbacks on Main and suppress closed-client callbacks. Dispose peer connection before capture tracks/sources/factory; queue group shared-media disposal after peer disposal. Retire all observed video-track sinks before native destruction. Retain the shared EGL owner until UI renderers release their contexts.
6. Rendering: stable cached EGL context, TextureView/EglRenderer for both remote video and rounded PiP; explicit surface detach and renderer release. No new dependency or copied external source.

## Files and verification

- Android: MainActivity; call CallModels, CallSessionApi, CallViewModel, GroupCallViewModel, CallForegroundService, WebRtcCallClient, LocalCallMedia, NativeWebRtcRuntime, CallScreen; new CallVideoTextureView/CallVideoSinks/CallEglContexts; chat parser/room; notification manager and FCM handler; call_experience resources.
- Backend: CallRoutes/CallSessionRegistry, new CallChatEvent, Application, FcmPushService, chat repository/WS validation; migration V011.
- Regression sources: CallViewModelTest timeout assertions; StableCallSessionTest second-call OFFER epoch/name/late-snapshot guard; CallChatEventTest connected duration, retry idempotence, expiry, failure, decline and participant authorization. These are test sources, not passing test evidence.
- Static checks only: whitespace diff and UTF-8/XML/resource references passed. Kotlin PSI syntax parsing passed for 33 targeted call/integration files (0 syntax errors); this does not check types, dependencies or runtime behavior. Call-session INSERT column/placeholder counts also match. The existing WebRTC AAR's EglRenderer public methods were inspected with javap; no dependency was changed and no app compilation was performed.

## Pending integration checks

When runtime validation is authorized, apply V011 to the isolated QA database before starting this backend and run the matching test suites. On both supplied devices verify: two consecutive video calls in each direction; OFFER/ANSWER/ICE/first remote frame; foreground/background missed calls and FCM deduplication; caller nickname; successful duration card and all unsuccessful outcomes; direct callback from each card; repeated video hangup without SIGABRT; PiP surface stability. Include reconnect and process restart between terminal persistence and chat-event publication. Source inspection alone cannot prove media delivery or eliminate a native crash.
