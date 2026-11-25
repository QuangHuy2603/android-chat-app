# UI-13.1 regression report

## Final build and automated checks

Command run from `android-app`:

```text
gradlew.bat -p . --no-daemon --max-workers=2 assembleDebug assembleDebugAndroidTest testDebugUnitTest lintDebug -PAUTH_API_BASE_URL=http://127.0.0.1:18080
```

| Check | Result |
|---|---|
| Android debug build | PASS |
| Android instrumentation APK build | PASS |
| Unit tests | PASS — 181 tests, 0 failures/errors/skips |
| Android lint | PASS — 0 errors, 66 warnings, 2 hints |
| A71 `Ui131SettingsLiveTest` | PASS — 1 test |
| A71 `Ui131SettingsRenderTest` | PASS — 2 tests |
| A71 `Ui13ProfileRenderTest` | PASS — 2 tests |

Device tests were invoked directly with `adb shell am instrument` on serial `R58N221253X`, not with Gradle's connected-device task. No emulator was used.

## Live test coverage

- Settings title and Profile back navigation.
- Preview-only rows do not expose click actions.
- Theme and language controls update; Activity recreation reloads the selected values.
- Privacy route opens and returns correctly.
- Avatar/name/bio editor draft is discarded on Back; QA server profile values remain unchanged.
- Logout Cancel keeps the QA session; Confirm clears it and leaves the authenticated UI.
- Original session and theme/language state restoration flags are PASS. Original session was null at test start, so the restored auth state is logged out.

The local QA health endpoint reported Backend UP and Database UP. ADB reverse `tcp:18080` remained configured. The app package remains installed. Temporary test input/results/screenshots were removed from app-private cache after evidence collection.

## Regression notes

The earlier live test initially timed out while its external DataStore observer was created before the Activity. The final live test asserts the selected controls in the running app and after Activity recreation; this verifies the persisted state through the production UI path. The final version passed on A71 without diagnostic logging.

The full `connectedDebugAndroidTest` task was not rerun because an earlier run unexpectedly removed the app package. Final device checks used direct instrumentation and `adb install -r`, preserving package data during this phase.
