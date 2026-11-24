# UI-11 — Remaining / manual authorization

UI navigation/gestures and real signaling are verified separately from media. Voice/video two-way WebRTC is WEBRTC_MEDIA_E2E_NOT_TESTED. The owner must explicitly authorize and perform/observe real mic/camera/audio testing with the planned three phones. Include permissions denied/granted/permanently denied, voice/video remote tracks, accept/reject/end/busy, rotation during a real call, loss/reconnect, account logout, NAT/Wi-Fi/mobile/TURN, background/notification behavior and group calling. No claim of full runtime permission E2E PASS or actual two-way call PASS.

No physical A71 call UI was opened through real Phone/Video start because that could activate capture if permissions already exist. Wiring is production and synthetic callbacks/native-state tests cover the safe parts. Real device test asserts icon presence/actions and direct chat, never starts a media session. Native engine/resource changes require later two/three-device confirmation.

Call signaling still relays WebSocket metadata without writing call_sessions, an existing gap predating UI11. Server history rows/repository/engine are preserved. This task removes the history tab, not implements durable call lifecycle/history persistence. Do not infer that a relayed INVITE is a persisted or connected call.

Legacy history-route fallback is code-reviewed; normal Activity recreation/session restore is tested, but an old serialized activity bundle was not injected. Long-list gesture stress, TalkBack, all fonts/OEMs are not exhaustively tested. Six real screenshots are visually reviewed against explicit requirements; Stitch/reference image pixel matching NOT VERIFIED.

Existing group media, SDP/ICE interoperability and background delivery after app process termination remain outside safe automated coverage. No actual media session created, no fake call history created, no demo friendships modified. Lint remaining warnings are reported, not suppressed.


Before real testing, the owner should explicitly authorize media capture and prepare three logged-in QA phones. First test AUDIO permission denial/cancel and a short two-way voice call, then VIDEO permissions/rendering/end cleanup, then group call and background/network conditions. Verify call history persistence separately; it remains a known gap. Contacts may create/get a direct conversation as authorization context before permission request, but no media/call session is created if permission is denied. No automatic media QA is scheduled.

Final status: UI/gesture/source entry integration delivered; CALL_UI_PASS, CALL_SIGNALING_PASS, CALL_PERMISSION_POLICY_PASS; full runtime CALL_PERMISSION_FLOW on-device NOT_TESTED; WEBRTC_MEDIA_E2E_NOT_TESTED. Backend/Database UP, original session/theme restored, reverse18080 intact. Do not present this as full call E2E or full rubric readiness.
