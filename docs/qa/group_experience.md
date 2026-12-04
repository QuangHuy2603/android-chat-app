# TASK REPORT — Group experience fixes 1–6

- Status: source implementation and regression test sources updated; NOT TESTED at runtime.
- Scope/owners: CHAT REST, group membership, receipts and room presentation; AUTH current-token integration; MEDIA group-call presentation/history. No individual contribution or rubric milestone completion is asserted.
- Sources: AGENTS.md, existing API/architecture and supplied group defects 1–6. Existing stack and layouts retained. Stitch: NOT VERIFIED.
- No APK/build, Gradle task, automated test suite, device action, deployment, migration, commit or push was performed. Existing unrelated worktree changes were preserved.

## Implementation and affected files

1. `ChatApiService`, `ChatListViewModel`, `ChatRoomViewModel`, `MainActivity`, `CallSessionApi`: production requests resolve current AUTH tokens; one retry after a received 401. Removed static bearer fields from list/room/Main. The shared client overrides supplied old headers. Refresh/network failures are returned through the existing API Result path; automatic reload token lookup preserves cancellation. A notification targeting a missing conversation requests a list reload and opens when the item arrives.
2. Backend `ChatModels`, `ChatRepository`, `ChatRoutes`, new `GroupSystemEvent`: group mutations persist bilingual SYSTEM history and broadcast it, in addition to member-change events. Server-only persistence permits a just-departed actor; client message restrictions remain. Android `ChatModels`/`ChatRoomScreen` format these as centered system entries.
3. `GroupCallModels`, `GroupCallViewModel`, `GroupCallScreen`, `CallSessionApi` and VI/EN `group_experience.xml`: localized phase labels, member names, self label, camera switch, speaker toggle and elapsed time. Names are scoped to the current call generation; late lookups cannot replace another call's state. Controls wrap on narrow screens. Actual audio routing, camera operation and typography are NOT VERIFIED ON DEVICE.
4. Backend `CallSessionRegistry`, `Application`, `CallChatEvent`: actual join/leave transitions create bilingual room entries, and the terminal group card includes existing duration/outcome data. Deterministic IDs deduplicate participation inserts; unchanged join/leave requests do not emit another transition. Group call media remains experimental/P2 pending real multi-device validation.
5. `ChatRepository` returns each reader's ID, name/avatar and timestamp; PostgreSQL respects reader privacy and excludes the sender. `ChatApiService`, `ChatModels`, `ChatLocalCache`, `ChatRoomViewModel`, `ChatRoomScreen` parse, cache and merge receipts, show names and open a details dialog. Local SQLite version increases from 3 to 4 with an additive read_by column; existing cached content is retained. No backend receipt schema migration is needed.
6. OWNER/ADMIN rename via PATCH, role-gated pencil/dialog in `GroupInfoScreen`, `GroupMembersViewModel` and Main integration. Successful rename updates room and list, emits the title and system entry to peers. OWNER transfer is enabled with a confirmation in `GroupMembersScreen`; the former owner becomes ADMIN. PostgreSQL locks the conversation row for concurrent role/member/name operations.

## Regression sources and static verification

- Added `ChatAuthorizationRetryTest`: current versus stale header, exactly one 401 refresh/retry, second 401 termination and no refresh on network failure.
- Added `GroupExperienceTest`: rename permissions/validation, transfer preserving one owner, rename route persistence, individual readers and system history after leaving.
- Extended `StableCallSessionTest` for participation transition deduplication/end ordering; adjusted `ApplicationTest` for SYSTEM frames preceding membership events and `Ui18InfoRenderTest` for the enabled rename pencil.
- These are test sources only; none of the test suites were executed.
- XML parsing, duplicate resource keys, group string references and VI/EN parity passed. Kotlin PSI parsed 127 modified/untracked Kotlin files with 0 syntax errors; `git diff --check` passed (existing line-ending warnings only). PSI checks syntax only; it does not compile/typecheck Kotlin or Compose.

## Limits and next integration checks

Group mutations and SYSTEM inserts use separate transactions; a server/database failure between them can leave the mutation without its history entry. Join/leave history callbacks similarly follow call-session persistence and have no durable outbox; a callback failure is not recovered after process death. Terminal call cards retain the existing durable retry flag. A notification item absent beyond the first loaded conversation page or unavailable while offline still awaits a subsequent list refresh. These limits have not been masked by a completion claim.

Existing V009/V010/V011 migrations remain unapplied. API additions affect CHAT, AUTH and MEDIA together; deploy compatible backend and Android code when integration is authorized. Run unit/backend/UI suites and PostgreSQL integration checks, then test token expiry after 15 minutes, offline/online transitions, second-401 revocation, notification taps to new groups, multi-session renames, concurrent ownership changes, leave/remove history, receipts with privacy disabled, SQLite upgrade, and VI/EN controls. Validate group audio/video, speaker/camera switching, connected timer, reconnection and history on at least three real participants, including SM_A715F and SM_N920C. No device success or native crash resolution is asserted by this source-only handover.
