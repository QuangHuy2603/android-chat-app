# Stable local QA — 2026-12-04

Status: CANDIDATE. This document supersedes older completion claims for this checkout. It is not a three-device media or FCM delivery certificate.

## Source and integration

- Branch: `codex/stable-local-qa`, based on `d8b32c6`. No commit, push or merge performed by this task.
- Android Kotlin/Compose and Ktor/PostgreSQL/WebRTC retained. UI reference: NOT VERIFIED; existing layouts retained with technical states and VI/EN resources.
- CHAT fixes: room-generation guards, authoritative reconnect reconciliation, visible-room read receipts, group discovery, idempotent reaction updates, old-message navigation/search pagination and last-seen subtitle.
- AUTH fixes: 50-per-minute contact lookup pacing, bounded 429 retries using Retry-After, retained progress, and separate personal-information load retry.
- MEDIA fixes: received-voice pause/resume and cancelled-download guards; server-validated forwarded-media grants; REST-owned direct/group calls; shared local group capture; bounded deadlines; foreground call audio and suspended background camera; real-token FCM registration and notification deduplication/cold-start lookup.
- Group calls use server UUIDs and a revisioned roster. One joined call/account. Peer recovery rejoins the local participant without ending the other participants. Old deterministic group sessions are not used by the new APK.

## Local environment

- Backend: `http://127.0.0.1:18080`; each USB phone uses `adb reverse tcp:18080 tcp:18080`.
- PostgreSQL: isolated `android-chat-qa-postgres`, volume `android_chat_qa_pgdata`, loopback port **25484** on this machine. Windows reserves the former 55484 port; the scripts also allow an existing verified 55484 environment.
- Private configuration is under `%LOCALAPPDATA%\AndroidChatQA\runtime`; no passwords, tokens or service-account keys belong in this repository.
- Firebase project/package matches the Android configuration. Service-account OAuth authentication was checked without printing the token. This establishes authentication, not handset notification delivery.
- Migrations V001–V010 applied to the isolated QA database with a checksum ledger. Existing merged migrations were not edited. Existing databases without a ledger require schema verification before adoption; the preparation script refuses blind replay.

Preparation, checks and startup from repository root:

```powershell
# Only on a new isolated QA environment:
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/Prepare-StableQa.ps1 -Initialize
# Existing prepared QA database:
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/Prepare-StableQa.ps1
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/Test-StableQa.ps1
.\START_QA.cmd
```

Do not initialize over an existing database or replace its private configuration. Setup never drops an existing database/volume. Runtime media/avatar directories are persistent private directories; the launcher retains the legacy media path when appropriate.

## Verification record

Final verification on 2026-12-04 (Asia/Saigon), after the final source changes:

| Gate | Result | Evidence |
|---|---|---|
| Android debug APK and instrumentation APK compilation | PASS | `android-app/app/build/stable-android-final.log` |
| Android JVM unit tests | **222 passed**, zero failures/errors/skips | `android-app/app/build/test-results/testDebugUnitTest/` |
| Android lint | **0 errors, 90 warnings, 4 hints** | `android-app/app/build/reports/lint-results-debug.txt` |
| Backend unit tests | **86 passed**, zero failures/errors/skips | `backend/build/test-results/test/` |
| PostgreSQL integration tests | **8 passed**, zero failures/errors/skips | `backend/build/test-results/integrationTest/` |
| Backend test/integration/installDist | PASS | `backend/build/stable-backend-final.log` |
| Live Netty/PostgreSQL protocol | PASS: eight checks including three-account realtime, group roster/signaling, session ownership, idempotent leave/rejoin and direct lifecycle | `backend/build/stable-live-protocol-final.json` |
| Disconnect grace | PASS at protocol level: one offline peer removed after grace; two other participants remain | `backend/build/stable-live-protocol-result.json` |
| Firebase Admin OAuth / SDK configuration | PASS / CONFIGURED | Private credentials authenticated; `/health` reports push configuration |
| APK signature | PASS, v2 | Android SDK `apksigner verify --verbose` |
| Whitespace / private-key marker review | PASS | `git diff --check`; changed/untracked source scan found no private-key or OAuth-token markers |
| Physical audio/video, notification delivery and UI | **NOT RUN** | Phones have not been connected |

Final Android command (from `android-app`):

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug --offline --no-daemon --no-configuration-cache "-PAUTH_API_BASE_URL=http://127.0.0.1:18080" "-Djava.net.preferIPv4Stack=true"
```

APK: `android-app/app/build/outputs/apk/debug/app-debug.apk`, 67,771,958 bytes. Package `vn.edu.hcmute.androidchat`, version 1.0 (1), minSdk 24. This debug candidate targets the local USB backend above.

SHA-256: `13C2AAEED5683BA2A6DBB8FAFF13993E9E23E1C3BE393B639FF6E9731E09BE1D`.

Machine-readable evidence: [verification.json](verification.json). Final reviews additionally fixed failed group setup leaking its service/socket ownership and an evicted group participant incorrectly remaining joined. A regression test covers authoritative participant removal. The backend signaling regression now keeps the sender socket open until delivery is observed, avoiding cancellation of its final frame by the test harness.

Earlier failed development attempts are not final results. The earlier lint analyzer crashed while a test source was being updated; the final run analyzed unchanged sources and passed. No lint baseline, disabled detector or blanket suppression was added.

## Device acceptance still required

- Three physical phones, three accounts, same Wi-Fi with Internet; USB only routes backend traffic, not peer audio/video.
- Direct audio/video, group audio/video for at least five minutes each, every pair actually hearing/seeing one another.
- All join orders, late join, simultaneous starts, decline, permission denial, mute/camera, rotation, leave/rejoin, one peer losing connectivity, ten start/end cycles.
- Home/lock retains audio and stops camera capture; returning resumes video only if previously enabled. Native resource release and audio routing must be observed.
- Real FCM in background and after ordinary OS process death, valid notification entry, expired invitation rejection, logout isolation and no duplicate alerts. User Force stop is not a push-delivery acceptance case.
- Full normal/error/offline UI passes for the existing features, VI/EN, Light/Dark and small/font-large displays.

Until those checks have evidence, the artifact is not labelled `STABLE_LOCAL_QA`.

## Feature boundary

OTP registration/login through a real provider, E2EE, retained multi-account switching and cross-network/TURN deployment remain outside this task. Media policy remains 10 MiB with the existing allowed MIME types. Stickers remain the built-in Unicode catalog; wallpapers remain local presets. No completion percentage or rubric score is inferred from source or unit tests.

## TASK REPORT

- Task / Issue: Implement the approved stable local QA plan and produce the matching APK/backend candidate.
- Owner: AUTH — Đinh Công Huy; CHAT — Xuân Hoàng; MEDIA — Nguyễn Quang Huy. Changes cross modules under this approved integration task and still require team review.
- Priority / Planned window: P0/P1 stability; P2 group calling is implemented but awaits the mandatory three-device gate. No Dxx milestone is claimed.
- Status: PARTIAL — automatic gates pass; physical-device acceptance remains pending.
- Sources checked: repository AGENTS, approved integration scope, API contract and existing implementations/tests; Stitch NOT VERIFIED. The original 40-day plan file is not present in this checkout; no new interpretation changes its priorities.
- Scope / Files: Android AUTH/CHAT/MEDIA integration and regressions, backend auth/chat/media/call lifecycle, new V009/V010 migrations, QA scripts, API contract, README and these QA records. [Full changed-file inventory](CHANGED_FILES.txt).
- Behavior actually working: database-backed registration/login, three-account realtime and call lifecycle/signaling were exercised against the live QA backend. Native media and notification reception are not inferred from these protocol checks.
- Android build: PASS — command and artifact recorded above. Instrumentation APK builds; instrumentation tests NOT RUN on device.
- Backend build/test: PASS — `scripts/Test-StableQa.ps1 -BackendOnly`, 86 unit plus 8 PostgreSQL tests.
- Unit/UI/device tests: Android 222 PASS; UI/device NOT RUN. UI reference remains NOT VERIFIED.
- Git branch / commit / PR: `codex/stable-local-qa`; no commit, push or PR created.
- Security / license / AI disclosure: service account and generated QA passwords stay outside the repository; no new licensed SDK/paid provider or stack replacement; README records AI assistance.
- Remaining issues / cross-module dependencies: all phones must install the matching candidate; FCM receipt, mic/camera, Home/lock, permissions, network loss and visual states require hardware. OTP-provider login, E2EE, multi-account and cross-network TURN remain outside this task.
- Next integration step: connect the two available USB phones, enable/authorize USB debugging, install the APK and run direct-call/chat/media/FCM acceptance. Group media acceptance stays pending until a third physical phone/account is available.
