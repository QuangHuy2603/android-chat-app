# UI-12 — Remaining / owner review

This is UI PREVIEW. Edit, search messages from Info, view peer profile, mute/notifications, gallery/file/link opening, common groups, add-to-group, category, translation, hide/protect/report are intentionally NOT FUNCTIONAL. Only menu navigation and Back work. There is no fake success response. Existing direct topbar Search/wallpaper entry is intentionally removed as requested; group controls remain unchanged.

Referenced screenshots/Stitch were not available for visual comparison. Actual device screenshots can be reviewed against the written layout requirements, not claimed pixel-matched to the external app. Review title size, avatar spacing, quick action labels/disabled presentation and row density before approving further business implementation.

Metadata preview uses already-loaded attachments; it is not a complete gallery and may show empty if older media has not loaded. Peer avatar falls back when the current session has no matching loaded profile; no new user lookup/API is added. Recalled attachments are excluded. Failed image fallback uses the existing avatar loader, not a new media implementation.

Live tests do not send/receive new messages or start native call media. Existing chat unit/regression assertions continue, but full three-device live messaging/call/media/network tests remain the owner's next phase. No mic/camera/audio permission action is performed. System picker DEV-03 and historical call persistence gaps remain outside UI12.

Account/session roundtrip, Info recreation, draft/content and controlled long-list scroll restoration are covered; exhaustive process death/OEM/font/TalkBack and all long media histories remain manual. No Backend test rerun needed because no Backend changes. Remaining lint warnings are reported, not suppressed. No full-rubric readiness claim.


Final: 181 unit tests / 15 A71 tests PASS; lint0 errors with62 warnings/2 hints. Review screenshots for TopBar name/action spacing, avatar/profile spacing, quick action label readability, and disabled preview notice. Share the three reference images if a closer visual comparison is desired; no missing-image assumption blocked the authorized written layout implementation. Session/settings restored and app reopened for owner review.
