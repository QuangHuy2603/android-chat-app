# UI-12 — Verification

Status: DONE for the requested UI preview and navigation; business items remain intentionally unimplemented. Environment A71 R58N221253X/API30, Backend QA18080, PostgreSQL android_chat_qa55484. No Backend source/schema/config changes, so Backend full tests are NOT RUN for this Android-only change.

Build command: android-app/gradlew.bat -p android-app assembleDebug assembleDebugAndroidTest testDebugUnitTest lintDebug -PAUTH_API_BASE_URL=http://127.0.0.1:18080.

Targeted tests: Ui12InfoRenderTest (controlled production Composables and synthetic state), Ui12ConversationInfoLiveTest (real MainActivity/auth/HTTP/read-only existing QA direct), existing UnifiedSearch account/keyboard/navigation, Contacts gestures, settings and theme tests. Call callbacks are exercised only in a controlled host counting events. No real call icon is pressed in MainActivity. Group controls are checked in existing group UI with callback counters; no live group mutation.

Preview buttons/rows are asserted disabled and without OnClick; the live test touches row areas and checks nothing changes. Static screen has no repository/VM/network dependency (avatar existing read-only image loader only). Before/after profiles/friends/requests/blocks/messages/call digests and conversation counts are checked separately; login/logout and normal chat reads can update auth/presence/receipts and are not described as zero writes in all database tables. No message is sent by the new tests.

Safety: install-r, never uninstall/clear data/emulator/DocumentsUI. No private image, microphone/camera/playback/volume/call/session/media changes for preview. Credentials stay outside repo and app-private input is deleted in finally. Screenshots contain QA users only. Original session/settings restored; final Backend/DB/reverse health recorded. No lint suppression or weakened surviving behavior assertions.


## Harness correction and build recovery

Initial A71 run: 14 tests, 2 failures in the new Info cases because performScrollTo() was applied to LazyColumn rows not yet composed. Corrected to performScrollToNode() on info_content, then asserted the exact same row presence/disabled/no-click expectations. No production behavior or assertion was removed to hide these oracle failures. a71-tests-initial.txt preserves that run. The newly added non-empty metadata case is included in the final build.

The first lint run spent several minutes at Kotlin PSI comment/tree traversal. Only its verified Gradle daemon was stopped; Backend/device were not stopped. A fresh no-daemon run with max-workers=2 completed all checks, followed by the final test-only incremental run, also PASS. No lint detector was disabled/suppressed. Logs: android-initial-lint-stall.txt, android-regression.txt (successful recovery), android-regression-final.txt (final build).

Unit181 PASS, lint0 errors/62 warnings/2 hints. No Backend code/API/DB schema modifications. Static no-mutation screen design and actual QA before/after snapshots are distinct evidence; neither implies every database table had zero normal auth/receipt lifecycle writes.


## Final verified results — 2026-11-18

| Check | Result | Evidence |
|---|---|---|
| assembleDebug / assembleDebugAndroidTest | PASS | android-regression-final.txt |
| Full Android unit suite | 181 tests, 0 failures/errors/skipped | regression-counts.json; Gradle XML |
| lintDebug | 0 errors, 62 warnings, 2 hints | lint report + regression-counts.json; no suppression |
| Targeted A71 instrumentation | 15/15 PASS, 146.564 seconds | a71-tests.txt |
| UI12 controlled render/gesture | 2/2 PASS: long title/font1.3/Light+Dark/real callbacks in safe host/Group actions/scroll retention; supplied attachment metadata/recalled exclusion | Ui12InfoRenderTest |
| UI12 real MainActivity | PASS existing direct57/peer19, disabled items, header/hardware Back, draft/message retention, Info recreate, account boundary | ui12-results.json |
| Existing Auth/Contacts/Search/theme regressions | PASS | a71-tests.txt; ui06-live-results.json; theme-root-preference.json |
| Actual QA snapshots | Demo profile/friend/request/block/message and call digest unchanged | qa-demo-before/after.json |
| QA counts | 29 conversations, 68 memberships, 96 messages, 0 call sessions before/after | qa-counts-before/after.json |
| Preview business mutation | Not implemented; all preview targets disabled/no click; only Back actionable | source audit + controlled/live UI assertions |
| Backend tests | NOT RUN — Backend/API/schema unchanged | Android UI-only scope |
| New live send/receive/media/call E2E | NOT RUN — no new message/call/media created | explicit safe UI scope; existing unit regression only |

Original session is active again. Theme before/after is LIGHT, language and recent-search keys restored. Both app-private credential inputs are absent. MainActivity reopened, Backend/Database UP, reverse18080 intact. All six requested screenshots were collected from real MainActivity and visually inspected; source screenshots/reference Stitch unavailable, so no pixel-match claim.

The UI-only preview is not FUNCTIONAL PASS for its internal menu items. Only entering/leaving Info is functional. Empty real media screenshot reflects the currently loaded direct conversation; the non-empty metadata path has controlled synthetic test coverage, not invented media in production.
