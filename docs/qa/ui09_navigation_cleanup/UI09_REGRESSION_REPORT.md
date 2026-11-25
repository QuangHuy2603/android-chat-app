# UI-09 — Regression report

Ngày 2026-11-17. Samsung A71 R58N221253X/API 30, Backend QA 18080, DB android_chat_qa trên cổng 55484. App/test APK install-r, không uninstall/clear data/emulator.

| Check | Kết quả |
|---|---|
| assembleDebug/assembleDebugAndroidTest | PASS |
| Android unit | 169 tests/27suites PASS,0 failures/errors/skipped |
| lintDebug | 0 errors,60 warnings,2 hints; không suppress |
| Targeted A71 suite | PASS — 17 tests, 149.123 giây (full rerun) |
| Backend tests | NOT RUN — không đổi Backend/API/schema |

Logs: android-regression.txt, evidence-build.txt, a71-tests.txt, regression-counts.json. Hai unused-resource advisories thêm từ nhãn section cũ sau khi bỏ chips. Không thay expected business behavior để che lỗi.

Lượt đầu16/17 PASS; oracle live ban đầu so API tất cả statuses với UI pending-only nên fail ở historical resolved request IDs. ContactsViewModel trước UI09 vốn filter PENDING (không sửa source đó). Baseline được sửa để exact-match PENDING và thêm assert không chứa resolved IDs, giữ tất cả dữ liệu historical trong DB. a71-initial-baseline-tests.txt lưu fail lịch sử, không tính PASS. Sau correction chạy lại full targeted suite.

Controlled Ui09RelocatedPanelsTest2cases: Requests accept/reject/cancel gọi đúng ID qua production ViewModel, Privacy unblock đúng peer; tất cả chỉ ở in-process fake repo. Owner A/B khác request names/phone flags/blocked list/query không cross UI state; empty Friends không chips. Existing Ui04 controlled test giữ A–Z/direct/unfriend callback coverage; business block/search/session tests tiếp tục trong169unit.

Live MainActivity: Plus đúng2items, không Tìm/thêm bạn; Requests4origins trong cả Light/Dark; Header Back và repeated-entry/hardware Back; Profile Privacy placement/header+hardware Back; existing Search/Recent/privacy-phone/direct57/Auth account switching; scoped snapshots của QA17/18. Không auto accept/reject/cancel/unblock/discoverability/verify/group submit đối với demo accounts.

Requests actual QA có pending và historical resolved rows; màn mới giữ incoming/outgoing pending semantics cũ. API baselines read-only, dùng đúng JWT owner. Test fixture mutations không được gắn nhãn live mutation PASS. ThemeRoot kiểm Light/Dark/System/recreate và exact preference/session/language restore; gallery production Composables với synthetic state không thay cho real navigation evidence.

Screenshots required7 là real MainActivity với prefix cache ui09_, có Dark Requests/Privacy/Plus bổ sung. Không dùng synthetic gallery để claim functional navigation. Before/after digest profiles/friends/requests/blocks/messages/calls phải bằng nhau; auth test login/logout/session timestamps có lifecycle writes bình thường. Private credentials input chỉ nằm app-private cache và bị xóa finally; không credentials trong report.

Bàn giao cuối ghi final-environment.json: original session active, theme/language/recent keys restored, QA digests unchanged, reverse18080 giữ nguyên, Backend/DB UP, MainActivity mở lại. Không đổi Samsung settings, group PostgreSQL, DocumentsUI hoặc audio/camera/microphone/calls.

Kết quả cuối: cả 17 targeted device tests PASS; 10 ảnh đã thu và xem trực tiếp. Các cờ restore đều true; theme trước/sau là LIGHT, ngôn ngữ/session/recent keys được giữ nguyên. Snapshot QA bằng nhau. Health Backend/Database UP và ADB reverse 18080 còn hoạt động.
