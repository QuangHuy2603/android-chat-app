# UI-11 — Verification

Environment: A71 R58N221253X / Android 11 API30; QA18080 and android_chat_qa55484. Install -r only. Backend deployment stopped only the port18080 workspace Java process after confirming its established DB55484 connection, then installDist + existing start-qa.ps1; group DB/container/volume were not changed.

Commands/results: Android assembleDebug/assembleDebugAndroidTest/testDebugUnitTest/lintDebug; Backend test/build/installDist; Backend integrationTest with exact QA_DB_URL guard and private password; A71 targeted instrumentation; PC-only synthetic WebSocket checks. Final numeric evidence is appended below from XML/logs. Backend unit uses in-process fixtures; PostgreSQL integration and live signaling are independently real QA/PostgreSQL and are not replaced by those unit fixtures.

Primary A71 suite: 17 tests PASS in 144.525 seconds, including new real MainActivity UI11, controlled gestures, auth, existing Contacts/search/Profile/Privacy/three-tab navigation, ThemeRoot/System and settings renderer checks. A final targeted rerun follows two small native failure cleanup changes and screenshot stabilization; repeat cases are not counted as new unique device cases. Standalone CallHistory renderer is also checked, without exposing its old tab.

First PC signaling script expected logout204; actual existing contract is200. The oracle was corrected, all9 checks rerun PASS, no production behavior changed for that harness issue. First screenshot capture included transitioning windows; screenshots were recaptured after a short animation settle. Before resetting only the three UI11 fixture relationships for rerun, real GET verified unfriend/block had persisted (initial-fixture-mutations-verified.json). These are fixture IDs80–82, never demo17–26. Original session and theme/language are restored in finally; private input is deleted.

Required6 screenshots are real MainActivity on synthetic QA accounts. Handler click tests are controlled callbacks, not native media. No microphone, camera, playback, volume change, emulator, uninstall, clear data or DocumentsUI action was performed. No real call buttons were pressed in MainActivity; only a safe controlled host counted Phone/Video actions.

## Final results (2026-11-17)

| Check | Actual result |
|---|---|
| Android assembleDebug/assembleDebugAndroidTest | PASS |
| Full Android unit suite | 181 tests, 0 failures/errors/skipped |
| lintDebug | 0 errors, 62 warnings, 2 hints; no lint suppression |
| Backend full test/build | 77 tests, 0 failures/errors/skipped; build/installDist PASS |
| Real PostgreSQL repository integration | 3 tests PASS on exact android_chat_qa55484 |
| Live PC-only signaling/auth | 9 checks PASS, including legacy REST blocked invite403 |
| A71 main suite | 17/17 PASS, 144.525 seconds |
| A71 final targeted suite | 5/5 PASS, 56.211 seconds (includes 2 standalone history cases) |
| A71 final consent/state guard suite | 2/2 PASS, 38.259 seconds (repeat gesture/theme cases) |
| Unique A71 automated test methods | 19; repeated runs are not additional unique cases |
| Fixture persistence | Actual unfriend/block committed; direct chat retained; call_sessions digest unchanged |
| Demo17–26 | Profile/friend/request/block/message digests unchanged |
| Real WebRTC/media/runtime permission prompts | NOT RUN by explicit safety boundary |

The final generation token uses AtomicLong because native callbacks run off the UI thread. Its final unit/build/lint checks pass; native callbacks/media are still explicitly unverified on real phones. Device scenarios above cover the UI/state changes, not a native media connection.

### UI11 direct MainActivity case matrix

1. Three tab labels and equal widths, no Calls item.
2. Contacts selected state; normal shared scaffold retained.
3. Quản lý absent.
4. Phone/Video nodes exposed separately for the expected peers (not pressed in production host).
5. Light view captured.
6. Dark view captured.
7. Long press opens exactly two actions.
8. Unfriend dialog Cancel retains friend.
9. Swipe left reveals actions without commit.
10. Swipe right closes actions.
11. Information click opens direct chat and Back returns Contacts.
12. Android Back dismisses context menu.
13. Activity recreate retains valid Contacts navigation/session.
14. Confirm unfriend succeeds through HTTP/QA PostgreSQL.
15. Block dialog Cancel retains friend.
16. Confirm block succeeds through HTTP/QA PostgreSQL.
17. Original session/theme/language restored in finally.

Controlled A71 host additionally checks Phone vs Video callback IDs, no overlapping chat callback, only one reveal, vertical drag, and both themes. Existing live search regression checks Search keyboard/back, Requests/Privacy return origins and owner-scoped data on three primary tabs. Runtime permissions/media are not inferred from these cases.

Evidence: android-regression.txt, backend-regression.txt, postgres-integration.txt, a71-tests.txt, a71-final-tests.txt, a71-final-state-guard-tests.txt, live-signaling-results.json, postgres-ui11-verification.json, demo-before/after.json, regression-counts.json, screenshot-manifest.json and final-environment.json. All six requested screenshots are real app frames of synthetic QA accounts.
