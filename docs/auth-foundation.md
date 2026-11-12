# AUTH Foundation & Architecture Review

## Implemented Flow

- `POST /auth/register`: email, display name, and password (8–128 chars); stores salted PBKDF2-HMAC-SHA256 hash (210,000 iterations) and creates a session.
- `POST /auth/login`: verifies password and creates a session.
- `POST /auth/refresh`: rotates 30-day opaque refresh token; only its SHA-256 hash is stored server-side.
- `POST /auth/logout`: revokes the presented refresh token and clears client session.
- `GET /users/me`: returns authenticated user profile.
- Access JWTs are signed with server HMAC-SHA256 secret and expire after 15 minutes.
- With PostgreSQL configured, each protected request checks the JWT session ID against `user_sessions`; logout revokes the session so its access JWT stops working immediately. Without a database, local development uses signature-only JWT validation.
- **Android Keystore & Encryption (`AuthSessionStore`):**
  - Session tokens and profile are encrypted with an AES-256-GCM non-exportable key generated inside Android Keystore (`KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT`); hardware backing is used when the device supports it.
  - Stores `IV (12 bytes) + Ciphertext` encoded in Base64 into private `SharedPreferences`.
  - In-memory cached session (`@Volatile cachedSession`) avoids reading disk and calling crypto hardware on every request.
  - Logging out (`clear()`) removes data from SharedPreferences and RAM while preserving the master key in Keystore to avoid expensive re-generation.
  - Session saves, token rotation, and clearing use synchronous `commit()` so refresh-token rotation is durable before a request retry and logout removes local credentials before returning.
  - Cold-start session loading is moved off the Main Thread onto `Dispatchers.IO` in `AuthViewModel`.
- **Silent Refresh & Network Security (`AuthHttpClient`):**
  - `AuthInterceptor` attaches `Authorization: Bearer <accessToken>` automatically for authenticated requests.
  - `TokenAuthenticator` (implements `okhttp3.Authenticator`) catches `401 Unauthorized` responses on protected requests:
    - Thread-safely calls `POST /auth/refresh` using the 30-day refresh token.
    - Updates local session with new access/refresh tokens.
    - Transparently retries the failed request with the new access token.
    - Only notifies `SessionEvents.expired` and clears the store when refresh fails, the active token is rejected, or there is no saved session.
  - Login, registration, refresh, and logout requests do not inherit the current Bearer token.
  - `network_security_config.xml` permits cleartext HTTP only to local development hosts (`10.0.2.2`, `localhost`, `127.0.0.1`) in `debug` builds.
  - `data_extraction_rules.xml` and `backup_rules.xml` explicitly exclude `android-chat-session.xml` from cloud and device backups.
- **Dependency Injection & Testability:**
  - `SessionStore` interface abstracts session storage.
  - `AuthRepository` is open and accepts `SessionStore`, allowing unit testing with fakes without Android Keystore.
  - `AuthViewModel` supports constructor injection for test dispatchers, repository, and session store.
- **Localization & Client-Side Validation:**
  - Client-side validation for email format (regex), password length ($\ge$ 8 chars), and display name.
  - Localized UI text and error messages in Vietnamese (`values-vi/auth_strings.xml`) and English (`values/auth_strings.xml`).

## Local Smoke Setup

1. Apply `backend/migrations/V002__auth_users_and_sessions.sql` to your PostgreSQL database.
2. Start backend with `APP_ENV=dev`, `PORT=8080`, `DB_URL`, `DB_USER`, `DB_PASSWORD`, and `JWT_SECRET` set.
3. Run the Android `debug` variant on the emulator (target `http://10.0.2.2:8080`).
4. Register or log in; session is encrypted in Keystore and persists across app restarts.
5. Release variants require `-PAUTH_API_BASE_URL=https://<your-backend-host>`; local and non-HTTPS URLs are rejected.
6. Automated unit tests:
   - Android: `cd android-app && ./gradlew testDebugUnitTest`
   - Backend: `cd backend && ./gradlew test`

## Scope and Next Milestones (D06–D10)

- D06–D07: Phone lookup (`/users/by-phone`), contact request foundation.
- D08–D09: Profile management (view/edit name, bio, avatar upload with Media module).
- D09–D10: OTP registration/login spike with provider or test number.
