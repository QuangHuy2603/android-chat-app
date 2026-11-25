# UI-10 — Regression

Status: DONE for confirmed UI-10 fixes, with explicit remaining environment/network limits below. Build command: android-app/gradlew.bat -p android-app assembleDebug assembleDebugAndroidTest testDebugUnitTest lintDebug -PAUTH_API_BASE_URL=http://127.0.0.1:18080. Backend untouched; no Backend rebuild or full Backend suite required.

Android unit tests add deferred avatar/cancel/error retry, synchronous double submit, upload cancellation/logout, noncooperative late-response fencing, group lifecycle/unknown-outcome guards and light-only contrast. A71 uses production MainActivity, AuthViewModel, repository, HTTP and PostgreSQL QA for isolated fixtures; URI selection injection is explicitly distinct from system picker UI. Existing auth/contacts/search/navigation/settings regressions are also targeted.

Historical harness failures are preserved in a71-initial-harness-failures.txt: first URI decode preceded the provider activity finishing the narrow grant, and the command used the wrong fully-qualified AuthEntryScreenTest name. Fixes wait for the actual URI grant and use the correct package. No production assertion was removed or lint suppressed to hide these failures.

Safety: install -r only, no uninstall/clear data/emulator/OS rotation or DocumentsUI change/audio/mic/camera/calls. Fixture credentials remain outside repo and are staged via stdin to app-private cache only. Diagnostic sessions are revoked and original encrypted credential/theme/language state restored. SQL snapshots target QA only; demo before/after comparison excludes normal auth lifecycle writes.

## Final verified results — 2026-11-17

| Check | Result | Evidence |
|---|---|---|
| assembleDebug / assembleDebugAndroidTest | PASS | android-regression.txt |
| Full Android unit suite | 179 tests, 0 failures/errors/skipped | regression-counts.json; Gradle XML |
| lintDebug | 0 errors, 60 warnings, 2 hints | lint XML + regression-counts.json; no suppressions |
| Targeted A71 suite | 18 tests PASS, 170.895 seconds | a71-tests.txt |
| Real MainActivity avatar draft/save | PASS via synthetic URI injection and production VM/repository | device-results.json; seven screenshots |
| Real group form lifecycle | PASS: Back/fresh flow, account change, actual landscape/portrait, background, recreate | Ui10FormIntegrityDeviceTest |
| QA PostgreSQL persistence | PASS: user 71 avatar URL/hash; conversation 88 exactly once, 3 active fixture members; 0 unsubmitted draft groups | postgres-persistence.json |
| Existing Search/Plus/Requests/Privacy/main4 regressions | PASS with owner API snapshots; exact light/dark topbar pixel checks | ui06-live-results.json + a71-tests.txt |
| LIGHT/DARK/SYSTEM root/settings | PASS; original observed LIGHT restored; locale/session preserved | theme-root-preference.json |
| Demo17–26 data | Profile/friend/request/block/message digests unchanged | demo-before.json / demo-after.json |
| Backend/Database health | UP / UP; reverse tcp:18080 intact | final-environment.json |
| System picker UI | BLOCKED DEV-03 / NOT retested | provider selection injection is not SAF UI PASS |
| Backend full tests | NOT RUN; no Backend source/contract/schema changes | Android-only task |

The fixture session was revoked, original encrypted session is active again, theme/language/recent keys restored, both private input files absent. MainActivity is open for manual review. Three synthetic fixture users (71–73), their fixture friendship setup, one group and one committed avatar are retained in QA. Credentials stay in the local private QA directory outside Git/source/reports. No demo profile/relationship mutations; no group PostgreSQL container/database/volume operations.

The only isolated mutation integration uses actual HTTP and android_chat_qa on 55484, not an In-Memory substitute. Controlled unit repositories are only used for deterministic failure/cancellation/late-response scenarios. This distinction also applies to existing controlled UI render tests in the targeted suite.
