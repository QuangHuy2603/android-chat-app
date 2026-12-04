# TASK REPORT — Group recovery follow-up

- Task/owner: MEDIA group reconnect, P1/P2 findings supplied by the user. Both confirmed in source; source fixes completed, device behavior NOT TESTED.
- Sources: AGENTS.md, previously checked rubric/40-day plan, current Android/backend and API contract. UI reference: NOT VERIFIED (Stitch); no UI layout changes.
- Branch: `codex/fix-group-recovery-signaling`. No commit, push, deployment or migration.

## Findings and changes

1. Rebuilding only the recovering device cannot restore a connection when its peer has the lower ID and retains the old connection. `GroupPeerRecovery` preserves the lower-ID offerer rule: a higher-ID recovering device sends a targeted `RENEGOTIATE` with a fresh UUID; the lower-ID peer rebuilds its connection and sends an OFFER using that UUID. The receiver ignores a mismatched recovery OFFER. Duplicate requests are ignored, and backend authorization restricts requests to active joined group peers, with the higher ID requesting the lower ID. Existing conversation, session and policy checks still apply.
2. UI generation guards cannot undo an already-sent join. `GroupCallMembership` serializes remote joins/leaves and retains the join response boundary across UI cancellation. A stale join is followed by compensating leave before releasing the mutex. Manual leave closes the screen immediately while its remote mutation waits behind the join. Cleanup retries three times (500/1000ms between failures); newer joins wait until old compensation completes. Initial join and its failure cleanup use the same boundary. Nonterminal roster updates are deferred while recovery is pending; terminal snapshots still close the call.

Changed source: Android `CallModels.kt`, `GroupCallViewModel.kt`, new `GroupPeerRecovery.kt` / `GroupCallMembership.kt`; backend `CallSessionRegistry.kt`. Regression sources: Android `GroupPeerRecoveryTest`, `GroupCallMembershipTest`, `StableCallSessionTest`; backend `StableCallSessionTest`. README/API contract updated; no dependency or schema changes.

## Verification

- Direct JVM compilation and JUnit execution of actual `GroupPeerRecovery` / `GroupCallMembership` sources, with fake lifecycle API and cached Kotlin/JUnit/coroutines dependencies: **PASS, 4 tests**. Covers both offer directions, requested epoch matching, invalid/duplicate requests, pending join plus cancelled leave, stale join compensation, transient cleanup failure and ordering before a newer join. These are local logic tests, not WebRTC/device or HTTP integration evidence. No Gradle task or APK packaging was used.
- Additional ViewModel and backend authorization regression test sources added; NOT RUN. Full Android/backend compilation and test suites: NOT RUN.
- Final Kotlin PSI syntax check: **PASS, 9 changed/new Kotlin files, 0 syntax errors**. `git diff --check`: **PASS**. Syntax parsing alone does not establish whole-project type correctness.
- Device tests: NOT RUN. Remote video, repeated calls, Note 5 SIGABRT and A71 insets remain unverified on hardware.

## Integration and limits

Deploy the compatible backend and Android changes together: an older backend rejects the new signal, and an older peer does not respond to it. No new REST endpoint or database migration. Test reconnect in both ID directions with three devices, repeated taps, delayed join responses and manual leave during rejoin; confirm server membership and later call availability as well as real media.

Compensation is bounded and in-memory. Process death, prolonged offline cleanup failures and an HTTP timeout with ambiguous server completion order are not a durable distributed transaction; no guarantee is claimed for those cases. Existing request timeouts and backend lifecycle policy still apply.

AI-assisted implementation and verification; no external source copied, credentials accessed or contribution history fabricated.
