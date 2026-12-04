# TASK REPORT — Three remaining review findings

- Status: source fixes and regression test sources updated; runtime NOT TESTED.
- Scope/owners: AUTH UI-token boundary, CHAT cache entry/reconnect and MEDIA group-call recovery. P1 for offline UI/reconnect; P2 for group-call recovery. No project-day or individual contribution claim.
- Sources: user review/reproduction steps, AGENTS.md, previously checked rubric/40-day plan/API and current AUTH/CHAT/MEDIA implementation. Stitch: NOT VERIFIED; no visual redesign.
- Branch: `codex/fix-offline-recovery`, based on the existing merged `main` checkout (`a688c7c`). No commit, push, backend deployment or migration performed.

## Changes

1. `MainActivity.kt`, new `auth/session/UiTokenAccess.kt`, VI/EN `session_recovery.xml`: Main UI token reads now handle refresh IOException/AuthNetworkException and return control to the action with a localized hint. Room entry calls the existing cache-first loader immediately; it does not await token refresh or require a nonempty token before reading local messages. Production ChatApiService obtains authorization inside its existing Result boundary. Offline list initialization also configures the base URL and cache loader so a later WS connection can refresh the list. The raw providers used by the WebSocket and repositories retain their throwing contract, allowing transient network errors to be distinguished from an invalid session. Cancellation is not swallowed; the session is not cleared by this UI helper.
2. `OkHttpChatWebSocketClient.kt`: removes the eight-attempt cutoff. Transient token acquisition/refresh failures retain RECONNECTING and retry using capped exponential backoff; forced refresh remains forced until a token is obtained. Null credentials, a second handshake 401 and policy close 1008 stop retries. `connectWhenReady` registers an offline startup without using an expired fallback token. Background pause/logout cancel work; a connection generation guards late token results, including noncooperative cancellation. Retry cadence caps at 30 seconds; recovery does not depend on background/foreground or an Android network callback. Only active foreground/retained-call transport continues polling.
3. `GroupCallViewModel.kt`: manual reconnect sets RECONNECTING, invalidates old peer negotiations and queries the same call. Existing membership, media and audio focus are retained; no preliminary leave or LEFT state. If membership needs restoration, it joins that same session. Actual terminal state still closes normally. Duplicate taps and concurrent transport-restored fetches are guarded. A generation/cancel guard prevents a pending recovery from resurrecting a call after manual leave. Failures remain ERROR and permit retry. `GroupCallScreen` keeps its existing LEFT navigation rule, now reached only for a real leave/terminal transition in this path.

## Verification and regression sources

- `UiTokenAccessTest`: offline refresh failure returns without escaping the UI action, later online read succeeds, coroutine cancellation still propagates.
- `OkHttpChatWebSocketClientTest`: more than eight failures, repeated offline token errors before first socket, forced-refresh network retries, definitive second 401 stop, background pause/resume, late token after logout. Existing null-refresh and fresh-token tests retained.
- `StableCallSessionTest`: delayed recovery never emits LEFT, repeated taps do not duplicate recovery, same-call recovery does not call leave, network failure can be retried, and manual leave defeats a late response.
- Test files are regression sources, not runtime evidence. Android/backend build, unit/UI tests and device tests: NOT RUN under the source-only/no-APK workflow. No APK generated.
- Static checks passed: Kotlin PSI parsed all 7 changed/new Kotlin files with 0 syntax errors; production XML parsed, no duplicate resource keys, recovery strings exist in VI/EN with matching keys; `git diff --check` passed. Syntax parsing does not establish type correctness or runtime behavior.

## Remaining integration checks

Run targeted tests/builds when requested, then reproduce the expired-access/valid-refresh offline startup on cached rooms and exercise search, pin, recall, edit and downloads. Restore connectivity without leaving the foreground and verify messages, presence and call signaling recover; allow for up to 30 seconds backoff plus request latency. Check logout, token revocation, second 401, background pause, account switches and rapid reconnects. In a group call, delay/fail GET/join responses, tap reconnect repeatedly, leave during recovery, and test a sole remaining participant and actual terminal session.

Backend contracts and authorization remain unchanged. No new dependency/migration, credentials or copied external source. AI assistance disclosed in README. The remote video/20-second drop, Note 5 SIGABRT and A71 inset fixes remain unconfirmed on real hardware. Repeated video calls on both SM_A715F and SM_N920C are still required; this follow-up does not claim those device faults resolved.
