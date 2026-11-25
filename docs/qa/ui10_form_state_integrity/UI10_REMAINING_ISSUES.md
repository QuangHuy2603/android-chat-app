# UI-10 — Remaining limits/manual QA

- DEV-03 system picker UI is still blocked from earlier phases; this task does not repair/change DocumentsUI. Exact synthetic provider URI integration does not prove selecting personal/system gallery files works. Only QA fixtures were accessed.
- Existing API text/biography and avatar endpoints are separate commits. A successful text change is not rolled back if image upload fails. A server commit after a lost response/cancellation cannot be undone client-side; reconcile profile/groups before repeating an ambiguous submission.
- Group uncertain signature guard is session memory, not server idempotency across process death/logout. No automatic create retry; inspect chats before manually repeating a request after network loss.
- A71 requestedOrientation rotates the actual Activity landscape/portrait and restores its original requested orientation; group draft survives both plus ActivityScenario.recreate. Background test uses lifecycle transitions. OS rotation settings were not changed. Extended OEM/IME and process-death behavior remain manual checks.
- Fault/race cases use controlled gated repositories in unit tests. Successful commit and unsubmitted cancel/account boundary are checked through real A71/QA server; live packet-loss/slow upload/disconnect races are not claimed.
- Full 3-device system/chat/media/voice/call QA is not rerun. Existing UI07 call session/missed/duration gap remains out of scope. Group rename/avatar editable UI is absent, not a tested feature.
- Stitch NOT VERIFIED; visual QA compares actual app screenshots to explicit UI-10 changes. No global redesign or promise of 100% rubric readiness.
- Lint warnings are reported, not suppressed. Private fixture accounts/group/avatar are retained in isolated QA for reproducibility; no demo relationships or group DB/container/volume were altered.

## Manual follow-up for the owner

1. Review the light white Search/Plus and unchanged dark bar using the installed APK; both menu destinations and Search remain available.
2. Once system picker access is repaired separately, select a QA image yourself, leave without Save, reopen and verify old avatar; then explicitly Save a QA image. Current A71 evidence covers the downstream decoder/ViewModel/UI/HTTP/DB path via synthetic URI, not the system picker.
3. With separate fixture accounts, try real network loss during a submitted Save/Create. Check server state before retry; never assume cancelling the client undoes a server write.
4. Continue the planned three-real-device manual system run. These focused tests do not replace that run.

Final checks: 179 unit tests / 18 A71 tests PASS; lint 0 errors (60 warnings, 2 hints). Remaining limits above are not hidden by a global 100% readiness claim.
