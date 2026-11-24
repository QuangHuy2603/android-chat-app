# UI-13.1 navigation report

## Routes and return behavior

| From | Action | Destination | Back result |
|---|---|---|---|
| Profile V1 | Settings | Settings home | Returns to Profile V1 |
| Settings home | Change profile photo | Existing profile editor | Returns to Settings; unsubmitted draft is discarded |
| Settings home | Update introduction | Existing profile editor | Returns to Settings; unsubmitted draft is discarded |
| Settings home | Privacy | Existing privacy screen | Returns to Settings |
| Settings home | Appearance and language | Existing DataStore-backed settings | Returns to Settings |
| Settings home | Information, My QR, Account management | Preview-only rows | No route is opened |
| Settings home | Logout | Confirmation dialog | Cancel keeps the current session; confirm runs the existing auth logout flow |

The authenticated display name is shown in the Settings top bar, with username fallback. The main three-tab navigation remains unchanged and is hidden while the Settings and detail routes are open, matching the existing Profile route behavior.

## A71 evidence

`Ui131SettingsLiveTest` passed on the Galaxy A71. It opened Settings from Profile V1, verified preview rows had no click actions, entered Privacy and Appearance/Language, changed theme and language, recreated the Activity and confirmed the selections reloaded, returned through the profile editor without saving a staged draft, and verified both Logout Cancel and Confirm.

The test used only QA demo01. The test began with no saved auth session because the earlier Gradle-connected test run had removed the app package. It restored the original logged-out state after the final confirmed logout; the user will need to sign in manually before app use.
