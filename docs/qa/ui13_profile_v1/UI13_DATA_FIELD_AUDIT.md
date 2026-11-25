# UI-13 — Profile data audit

Sources: Android feature/auth/model/AuthModels.kt User; AuthHttpApi User mapping; Backend auth/AuthModels.kt AuthUser/PublicUser/toPublicUser; existing migrations; real QA information_schema.columns for users (qa-user-schema.txt). Read only, no values/credentials captured.

| Field | Backend/API/model support | Profile V1 source/display |
|---|---|---|
| username | users.username -> PublicUser.username -> User.username | saved authenticated User; centered header |
| displayName | users.display_name -> PublicUser.displayName -> User.displayName | saved authenticated User, fallback username if blank |
| bio | users.bio -> PublicUser.bio -> User.bio | saved text; omit when blank, preserve line breaks |
| avatar | users.avatar_url -> PublicUser.avatarUrl -> User.avatarUrl | existing UserAvatar URL loader + initial fallback |
| Lives in | Not in current schema/profile DTO/User | localized Not provided |
| Hometown | Not supported | localized Not provided |
| Birthday | Not supported | localized Not provided; no guessed date or locale formatting of absent data |
| Relationship status | Not supported | localized Not provided |
| Gender | Not supported | localized Not provided |
| Workplace | Not supported | localized Not provided |
| Occupation | Not supported | localized Not provided |

The generic privacy_settings JSON is not treated as a personal-field contract; no undocumented keys are inferred. Existing phone/privacy fields are not repurposed as demographic data. Email is not substituted for a name. Placeholders are UI-only and never persisted. No field editor/new model/API/migration or exposure to other users is added. This view is for the authenticated owner only. Future real birthday localization requires an approved data contract before formatting.
