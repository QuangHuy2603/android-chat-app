# UI-11 — Real call entry integration

Contacts callbacks pass the selected User + AUDIO/VIDEO into callFriend. It rejects missing auth, invalid/self peer, already-active call, pending permission or direct preflight in progress. A synchronous preparingFriendCall flag spans token fetch and the existing direct API request; the session ID and origin route are rechecked before invoking the shared permission launcher. The existing authenticated create-or-get direct endpoint enforces block policy before this Contacts flow requests media permission. No new call endpoint, fake Toast-only handler or second call screen was added.

After successful preflight, the shared room/Contacts permission flow requests RECORD_AUDIO, and CAMERA for VIDEO. Granted actions call the original CallViewModel.startWebRtcCall and WebRtcCallClient. CallScreen renders existing local/remote tracks and uses its original controls. Main scaffold sees no main tab on CALL/GROUP_CALL, so top/footer are hidden; ended/declined/back return to previous context. Activity recreation does not dispose the retained engine VM. Incoming collector is still at session level, not in Contacts.

Defects repaired: permission result previously checked audio only; accepting a signal previously set CONNECTED before native media connectivity; call.signal accepted nonexistent conversations and did not check direct block policy. Backend now fails closed for sender membership, target membership/self, and direct-peer block. Existing group conversation block policy is retained (directPeerUserId is null for groups). No schemas/contracts/endpoints were added. WebSocket requestId is callId so a matching authorization/signaling error can fail and clean up the active call instead of silently ignoring it.

ACCEPT changes to CONNECTING, not CONNECTED. ANSWER applies SDP but does not mark media connected and never initializes native capture merely because an ANSWER arrived. Only WebRTC connection-state callback marks CONNECTED in production. Init failure is ERROR and terminates its invitation; native FAILED cleans up media. Native callbacks use a generation fence; old call IDs cannot send late SDP into a new call. Incoming signals are checked against active call/peer/conversation, and duplicate start cannot overwrite an active call.

## Evidence status

- CALL_UI_PASS: real Contacts icon presence/navigation/gestures plus passive synthetic handler/CallScreen rendering.
- CALL_ENTRY_WIRING_PASS: production route calls the existing direct/permission/WebRTC path; controlled callbacks prove selected peer/media separation. Actual media start from A71 icons is intentionally NOT RUN.
- CALL_SIGNALING_PASS: 9 PC-only synthetic checks against live QA/PostgreSQL: AUDIO and VIDEO INVITE/ACCEPT/END, self denied, nonexistent conversation denied, outsider denied, blocked denied, unblocked allowed, revoked session denied; legacy REST blocked invite denied without creating a call history row.
- CALL_PERMISSION_POLICY_PASS: unit truth table + production outgoing and incoming guards. Actual OS prompt/grant/deny flow on A71 is NOT RUN to avoid any accidental device media start; do not label the entire runtime permission flow PASS.
- WEBRTC_MEDIA_E2E_NOT_TESTED: no mic/camera/audio/real calls on A71 or demo01–demo10.

PC signaling metadata does not establish SDP/ICE/media interoperability, NAT traversal, TURN availability, remote rendering or microphone quality. Those require the owner's later multi-device run.

The legacy REST CallSessionRegistry now receives the same direct block predicate from Application/configureMediaFoundation; both invite and accepted answer check block policy, while end/decline cleanup stays available. Group unsolicited OFFER cannot create a local media participant before explicit join; existing group negotiation after join is retained and still needs real hardware verification.
