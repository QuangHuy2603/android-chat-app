# UI-13 — Verification

Status: DONE for Profile V1 UI and relocated existing Settings access; new personal/work editing remains intentionally absent. Environment A71 API30, QA Backend18080/PostgreSQL55484. Android command: gradlew.bat -p android-app --no-daemon --max-workers=2 assembleDebug assembleDebugAndroidTest testDebugUnitTest lintDebug -PAUTH_API_BASE_URL=http://127.0.0.1:18080. Backend source/API/schema unchanged; full Backend tests not required/rerun.

Tests distinguish real MainActivity/read-only demo profiles, synthetic controlled rendering/save state, and dedicated non-demo fixture commits. No demo01–demo10 profile/relationship change is allowed. Credentials remain outside repo and app-private input is deleted in finally. Original session/theme/language/recent keys are restored. No emulator/uninstall/clear data/DocumentsUI/mic/camera/audio/call. Activity requested orientation may be changed transiently for landscape QA and restored; no OS rotation setting changes.

Required evidence: profile_v1_top, profile_v1_personal_info, profile_v1_work, profile_v1_light, profile_v1_dark, settings_from_gear. Only actual A71 app frames may be labeled these; controlled synthetic long-name/bio layouts are separate evidence. No fake personal data in production. Existing deferred avatar Save, error/race/session fences remain in unit regression and targeted Settings navigation tests.


Initial complete suite: 14/14 A71 tests PASS in143.994s. Android build/unit/lint PASS (181 unit tests,0failures/errors/skipped; lint0errors/62warnings/2hints). A final targeted rerun of the three new Profile tests follows only test/evidence improvements: scroll Work fully to show last value above footer and verify original Save behavior for name/bio/avatar on dedicated fixture71. No production UI changes after the successful initial build. Repeats are not additional unique test cases.

The initial image of Work showed the occupation label near the footer; the final image is captured after scrolling to the final item and explicitly asserting its Not provided value is displayed. This improves evidence without hiding/removing an assertion. The underlying scroll layout already allowed reaching the bottom.


## Final verified results — 2026-11-18

| Check | Result | Evidence |
|---|---|---|
| assembleDebug / assembleDebugAndroidTest | PASS | android-regression-final.txt |
| Full Android unit suite | 181 tests, 0 failures/errors/skipped | regression-counts.json; Gradle XML |
| lintDebug | 0 errors, 62 warnings, 2 hints | lint XML; no suppressions |
| Complete targeted A71 suite | 14 unique tests PASS,143.994s | a71-tests.txt |
| Final Profile rerun | 3 repeated tests PASS,27.777s | a71-final-tests.txt |
| Saved identity/demo account isolation | real demo01/demo02 username/name/bio; no pending avatar leak | ui13-results.json |
| Responsive rendering | actual Activity landscape/portrait with requested orientation restored; font1.0/1.3 Light/Dark and English labels in controlled host | Ui13ProfileRenderTest + live test |
| Settings/Privacy/Back | real MainActivity; footer hidden in detail, restored on Profile; Privacy below Language | ui13-results.json; ui06-live-results.json |
| Existing Save behavior | fixture71 name/bio/multiline/avatar saved via existing production editor/HTTP, Profile refresh/recreate | fixture-persistence.json |
| Deferred avatar commit | fixture old avatar URI unchanged before Save; after Save PNG URL and download SHA256 match | ui13-results.json / fixture-persistence.json |
| Save failure/retry/draft discard | controlled production AuthViewModel + editor, plus existing unit gates/fences | Ui13ProfileRenderTest +181unit |
| Demo17–26 data | profile/friend/request/block/message/call digests unchanged | qa-demo-before/after.json |
| Backend/DB/schema | no source/API/schema changes; Backend full tests NOT RUN | Android UI-only scope |
| System picker UI | NOT RUN / earlier DEV-03 remains | test PNG selected by synthetic byte callback, not SAF UI |

Auth/Contacts/Search plus updated main navigation and theme/root regressions are included in14tests. The explicit product change removes Search/+ only from Profile, so those surviving behaviors are asserted on Chat/Contacts; Privacy now returns Settings, then Profile. All existing editor Save semantics remain in business tests. No assertion was weakened to mask a defect and no lint rule was suppressed.

The real fixture71 test uses a known PNG from the existing test APK phase8 assets and invokes the production pending-avatar callback. It does not launch a picker or touch personal storage, and is not labeled System Picker UI PASS. It saves existing supported fields only; none of the seven new placeholders are written. Fixture data is retained in QA; no demo profile, friend or block relationship was changed. Credentials remain outside repository; app-private inputs deleted. Original session, theme (LIGHT), language and recent search keys restored. Backend/Database UP; reverse18080 intact; MainActivity reopened.

Six required screenshot files are real MainActivity views of saved demo01 data and visually reviewed. The saved avatar screenshot inside the avatar is the account's existing stored image; it was neither replaced with a fake image nor used as app colors. External reference/Stitch matching is NOT VERIFIED because those images were unavailable. Controlled synthetic long-name/bio tests are not mislabeled as real user data.
