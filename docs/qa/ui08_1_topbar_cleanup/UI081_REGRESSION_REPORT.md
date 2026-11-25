# UI-08.1 — Regression

Ngày2026-11-17, A71 R58N221253X/API30. App/test APK install-r thành công, không uninstall/clear app data.

| Check | Kết quả |
|---|---|
| assembleDebug / assembleDebugAndroidTest | PASS |
| testDebugUnitTest | 169 tests /27 suites,0 failures/errors/skipped |
| lintDebug | 0 errors,58 warnings,2 hints; không suppress |
| Relevant A71 suite | 15/15 PASS,142.258s |
| Evidence-only live/theme repeat | 2/2 PASS,80.971s |

Logs/count/hash: android-regression.txt, evidence-build.txt, a71-tests.txt và regression-counts.json. Lint thêm một unused-resource advisory do bỏ chat header placeholder; không sửa business để che warning. Backend tests NOT RUN vì không sửa Backend/API/schema. Health QA/DB đọc thật UP, không thay bằng in-memory integration.

Device classes: AuthEntry6, Ui04Contacts2, Ui05HeaderRender1 (new profile identity requirement), Ui06SearchRender1, Ui07CallHistoryRender2, Ui06UnifiedSearchLive1, ThemeRoot1, ThemeConsistency1 =15. Auth/Contacts/header/history/theme render fixtures là controlled data, không giả làm real navigation. Live class dùng MainActivity/API/PostgreSQL QA. No new username/email/profile/friend/group/message/call data được tạo bởi UI QA. Fake profile edit chỉ cập nhật in-memory test repository.

ThemeRoot kiểm Light/Dark/System đổi ngay, Activity recreate, preferences/session/language giữ nguyên và exact restore. Không đổi Samsung system theme/font/rotation. Palette/source search logic giữ UI08; không rerun cold force-stop probes trong UI081 vì không đổi theme/persistence code, không dùng kết quả UI08 như thể vừa chạy lại.

Bằng chứng thực: Idle blue pixel ở entry blank area, first-content gap để phát hiện old spacer, header/FAB absence, only1active search TextField/IME, Plus menu/open-create-back và Search/Back4tabs trong Light/Dark. Ảnh Dark Active được chờ thêm750ms trước capture để native Samsung IME ổn định; chỉ chỉnh timing ảnh, không sửa expected assertions hoặc production IME behavior.

ui06-live-results.json/final-environment.json xác nhận original session active, theme/language/recent keys khôi phục; private QA input đã xóa. Before/after MD5 digests profiles/friends/requests/blocks/messages/call_sessions không đổi. Session login/logout test có lifecycle writes bình thường; không claim session table không đổi.

Đã mở lại app sau suite, giữ reverse18080, Backend/Database UP. Các ảnh/ui081 source marker và hash ghi riêng để phân biệt snapshot thật với fixture. No mic/camera/audio/call, Emulator, DocumentsUI hoặc group PostgreSQL changes.
