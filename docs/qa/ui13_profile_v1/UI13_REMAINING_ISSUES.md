# UI-13 — Remaining / next design review

Seven personal/work fields are UI placeholders only. They have no editor/persistence/API/schema or sharing/publication. Birthday locale formatting is not applicable until trusted date data exists. Chevron/account switcher is visual only with no click/menu; no multi-account feature claimed.

The gear opens the existing combined Settings + Edit Profile UI. It preserves all existing functions but remains a long scroll page; splitting into a separate editor route can be considered after owner review, not invented now. Existing deferred-save/network ambiguity limitations from UI10 remain; neither client cancellation nor this UI change rolls back acknowledged server writes.

Stitch and the referenced screenshots are unavailable, so visual matching to them is NOT VERIFIED. Review actual A71 images for centered username, avatar size/spacing, bio readability, row density and neutral placeholders before approving a V2 or new field editing. Only QA data is used; no personal photo or inferred demographic information.

This UI task does not establish three-device chat/call/media readiness, repair DocumentsUI DEV-03, or close historical call persistence gaps. No native media tests are authorized or run. Exhaustive TalkBack/OEM/process death/network testing remains outside this focused UI pass. Final build/lint/device outcomes and any concrete remaining issue are recorded in the regression report, without suppressing warnings or claiming full rubric readiness.


Final build/unit/lint/device checks are green:181unit,14unique A71 tests plus3repeat Profile verifications; lint0errors with62warnings/2hints. Existing avatar Save is verified using synthetic test image injection on a separate fixture; actual photo picker selection remains a manual check once DEV-03 is resolved. Review avatar/name spacing, bio readability, section density, placeholder appearance and whether the combined Settings/editor page should be split in a later approved iteration.
