# TASK REPORT — Media and presence items 17–23

- Status: source implementation and regression test sources updated; NOT TESTED.
- Scope/owners: MEDIA picker, camera, batch uploads and notifications; CHAT message presentation, search and transport; AUTH friends read-only integration. No individual contribution or milestone completion is asserted.
- Priority: existing P0 multimedia and P1 batch/presence capabilities. No project day or release milestone is inferred.
- Sources: AGENTS.md, existing API/architecture and supplied requirements 17–23; earlier supplied call-card reference image. Stitch: NOT VERIFIED for this UI.
- Branch: `codex/stable-local-qa`; no commit, push, deployment or database migration applied. Existing unrelated changes preserved.
- Android build/APK, backend build/tests, unit/UI/device tests: NOT RUN under the user's code-only/no-APK instruction. Devices: NOT TESTED ON DEVICE.

## Implementation

17. The production attachment screen's Photos entry uses PickMultipleVisualMedia for one or several photos. It shows the existing batch preview in the same route. Send uploads remaining items with the existing two-upload concurrency limit, retains per-item retry, and queues messages only after all valid selected photos finish uploading. Uploaded items are reused on retry. A consumed send request cannot dispatch twice on recomposition. Invalid selections remain explicitly reported. The separate multi-image attachment entry is hidden when the combined picker is available.
18. Both room and unified message search show local time for today, date/time for another day in the same year, and date/year/time for another year. Invalid legacy timestamps retain their original label.
19–20. Contacts receive a StateFlow presence map, green online dot and relative last-seen text. Labels refresh every 30 seconds while the screen is started. Server presence peers include friends without a shared conversation; authenticated presence.sync refreshes that server-selected set after friends change. Blocked peers are filtered; arbitrary client user IDs are ignored. ON_STOP pauses the shared WebSocket and reconnect backoff while preserving session providers, except during a retained active call. ON_START reconnects with a current token. Configuration changes do not trigger the background pause. Disconnect marks cached online flags offline. Logout still fully disconnects and clears reconnect credentials.
21. TakePicture/CaptureVideo use CAMERA runtime permission and a restricted `media_capture/` FileProvider cache directory. Captures enter the existing preview/upload/send path. Cancellation and launch failure remove pending files; repository release/validation failure deletes only this app's capture URIs. Stale capture files from process death are removed on the next camera launch after 24 hours. Video duration is read when available. Existing MIME and 10 MiB limits remain enforced.
22. IMAGE bubbles omit technical filenames; VIDEO bubbles use a localized Video label plus available duration/size. FILE bubbles retain filename, extension and size. One formatter supplies photo/video descriptions for REST/WS conversation previews, reply quotes, search and Android notifications. Backend FCM carries sender/type/count and natural photo/video summaries; document push retains its filename. Generic text push behavior remains unchanged. Batch metadata identifies the selection and count; images remain individual existing IMAGE messages, rather than a new album message type or atomic database transaction.
23. A standard accessible IconButton with the vertical ellipsis sits before sent bubbles and after received bubbles and opens the existing action sheet. Bubble width reserves room for the button. Media tap and long press remain available; recalled/system messages have no extra action button.

## Files changed for this task

- Android media: `MediaPickerScreen`, `BatchMediaScreen`, `BatchMediaViewModel`, `BatchMediaModels`, `AndroidMediaSource`, `MediaModels`, `file_paths.xml`.
- Android chat/integration: `MainActivity`, `RealtimeConnectionStore`, `CallForegroundService`, `OkHttpChatWebSocketClient`, `ChatRealtimeParser`, `ChatTimeFormatter`, new `PresenceText`, `ChatModels`, `ChatApiService`, `ChatListViewModel`, `ChatRoomViewModel`, `ChatRoomScreen`, `UnifiedSearchScreen`, `ContactsSearchScreen`, `FriendActionRow`, `AppFirebaseMessagingService`, new VI/EN `media_experience.xml` resources.
- Backend: `Application`, `ChatModels`, `ChatRoutes`, `ChatWebSocketRoutes`, `FcmPushService`. Additive payload fields only; no new migration for items 17–23.
- Regression sources: updated `ChatTimeFormatterTest`, `OkHttpChatWebSocketClientTest`, `BatchMediaViewModelTest`; new `MediaPreviewTest`, `MediaPreviewPushTest`, `FriendPresenceTest`. Test sources are not execution evidence.

## Verification and limits

- Static resource check: all production resource XML parsed; no duplicate resource keys or missing `media_*` string/plural references; VI/EN media resource keys match.
- Static checks passed: Kotlin PSI parsed 121 modified/untracked Kotlin files in this checkout with 0 syntax errors; `git diff --check` reported no whitespace errors (existing LF/CRLF normalization warnings only). PSI checks syntax only, not types, dependencies, Compose compiler rules or runtime behavior.
- No new dependency, external copied code, credentials, broad FileProvider path or backend deployment. AI-assisted implementation disclosed in README.
- Existing migrations from previous tasks, including V011 for call cards, remain unapplied by this task.

## Next integration checks

When builds/device validation are requested: run the listed regression suites, then verify one/many album photos, partial upload failure/retry without duplicate sends, invalid/oversize selections, back/cancel/rotation, camera permission denial/cancellation and captured photo/video delivery on both devices. Test a friend without any conversation, Home/lock and reopening, configuration change, active calls in background, reconnect/logout and FCM delivery. Check VI/EN, narrow screens and large font, media tap versus ellipsis/long press, old search timestamps across midnight/year/timezones, document filenames and photo/video reply previews. Runtime success and device layout remain unverified.
