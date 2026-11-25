# UI-11 — Production files and tests

Android production root android-app/app/src/main/:

- java/vn/edu/hcmute/androidchat/core/session/MainTabScaffold.kt — 3 enum entries/items, no Calls icon/label/gap.
- java/vn/edu/hcmute/androidchat/MainActivity.kt — legacy route fallback, Contacts call preflight/shared entry, owner/busy/camera checks, correlated signaling errors; removed main history UI branches.
- java/vn/edu/hcmute/androidchat/feature/contacts/ui/ContactsSearchScreen.kt — one revealed item, row call callbacks and shared block/unfriend confirmation.
- java/vn/edu/hcmute/androidchat/feature/contacts/ui/FriendActionRow.kt — new focused shared friend-row gestures and call icon hit targets.
- java/vn/edu/hcmute/androidchat/feature/media/call/CallModels.kt — CONNECTING phase.
- java/vn/edu/hcmute/androidchat/feature/media/call/CallViewModel.kt — duplicate/identity/generation fences, permission guard, actual native connectivity, failure cleanup.
- java/vn/edu/hcmute/androidchat/feature/media/call/CallScreen.kt — incoming runtime permission entry, denial and CONNECTING display.
- java/vn/edu/hcmute/androidchat/feature/media/call/CallPermissionScreen.kt — shared permission policy helpers.
- java/vn/edu/hcmute/androidchat/feature/chat/data/OkHttpChatWebSocketClient.kt — callId request correlation.
- java/vn/edu/hcmute/androidchat/feature/media/call/GroupCallViewModel.kt — refuse unsolicited OFFER before local join and guard peer creation permissions.
- res/values/ui11_strings.xml, res/values-vi/ui11_strings.xml — icon accessibility and confirmation/permission/unavailable labels.

Backend production under backend/src/main/kotlin/vn/edu/hcmute/androidchat/backend/: chat/ChatWebSocketRoutes.kt (call.signal guards), Application.kt and media/MediaRoutes.kt (share existing block predicate with call registry), media/CallRoutes.kt (blocked direct invite/accept rejected; cleanup allowed). No schema/migration/new endpoint.

Tests: new Ui11ContactsLiveTest and Ui11FriendGesturesTest; CallViewModelTest permission/duplicate/stale signal/negotiation/failure assertions; new Backend CallSignalAuthorizationTest; CallRoutesTest block/cleanup; new Ui11GroupConsentTest; existing Ui06UnifiedSearchLiveTest now expects exactly 3 primary tabs and no Calls (history assertions removed only from the deleted main flow); Ui07CallHistoryRenderTest remains standalone; Ui04 contacts tests open the same actions with long press instead of the removed management button. No assertion was removed from surviving search/business behavior to make it pass. No lint suppression.

AI assistance used for implementation/tests/reports; team review and explanation remain required. No commit/PR/history operations, no copied external app design/assets, no large icon dependency, no voice/media upload or unrelated chat refactor.

Contract clarification: docs/api-contract.md documents existing call signal/REST block semantics and distinguishes negotiated signaling from connected/persisted calls.
