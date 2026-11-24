# UI-08 — Regression report

Ngày2026-11-17, Samsung A71 R58N221253X API30. APK cập nhật install-r, không uninstall/clear data. Backend QA18080/DB55484 có sẵn, không restart hoặc sửa Backend.

| Check | Result |
|---|---|
| assembleDebug / assembleDebugAndroidTest | PASS |
| Android unit tests | 169 /27 suites PASS,0 failures/errors/skipped |
| lintDebug | 0 errors,57 warnings,2 hints; không suppress |
| Full relevant A71 suite | 15/15 PASS,135.755s |
| Controlled theme gallery | 60 DEVICE_RENDER_PASS captures, synthetic state |
| Cold app restart probes | 5 probes PASS; exact owner theme restored |
| Live evidence re-capture | 2/2 PASS,75.453s; cache ui08_ prefix |

Android regression log, instrumentation-evidence-build.txt, regression-counts.json và blue-token-contrast.json lưu build/count/contrast thực tế. Lint giảm3 warnings do xóa unused purple resources. Backend tests NOT RUN trong UI08 vì không sửa Backend/API/schema; health và QA data digests được đọc thật, không thay bằng in-memory integration.

Relevant device classes: AuthEntryScreenTest6, Ui04ContactsDeviceTest2, Ui05HeaderRenderTest1, Ui06SearchRenderTest1, Ui07CallHistoryRenderTest2, Ui06UnifiedSearchLiveTest1, ThemeRootDeviceTest1, ThemeConsistencyDeviceTest1 =15. Render classes dùng controlled repo; live class dùng MainActivity/production repositories/API PostgreSQL QA. Gallery18screen types +dialogs/sheets/menus và font1.3 chụp60 frames Light/Dark; idle Call UI/mock voice không mở microphone/audio/WebRTC.

Ảnh yêu cầu8tabs+Search+Plus là MainActivity thật. Review phát hiện gallery cũ và live có4filename trùng (contacts/profile Light/Dark); đã chuyển live capture sang prefix ui08_, archive gallery riêng và chạy lại live/ThemeRoot để thu đúng nguồn. Không dùng ảnh QA Theme fixture để claim root tabs. Bản synthetic ảnh đã có prefix/folder riêng.

QA17/18 Recent keys/session/theme/language backup/restore trong finally, private input xóa sau test. before/after digest gồm profiles/relationships/messages/call_sessions; xác nhận bằng nhau sau device suite. Các session test login/logout diễn ra bình thường, không claim session table không có lifecycle writes.

Theme source/static audit không còn purple identifiers/hex palette cũ. Contrast full-opacity semantic pairs >=4.5, header5.025; không suy thành audit mọi pixel/disabled text hoặc nội dung user. Không đổi Samsung settings, permission, wallpaper/media content. Lần bàn giao cuối cập nhật metadata restore/health và APK hash.


Final handoff: đủ6reports và10screenshots yêu cầu +plus_menu_dark bổ sung. live-screenshot-origins.json ghi cache source/sha và kiểm ảnh live khác gallery ở4tên từng trùng. final-environment.json: app đã mở lại, ADB reverse18080 giữ nguyên, Backend/Database UP, original session/theme/language/recent restored và QA data digests unchanged. Original theme thực tế LIGHT được cold probes restore LIGHT; không áp đặt lựa chọn theme mới cho chủ máy. Owner session không bị logout vĩnh viễn.
