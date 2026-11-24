# UI-04 — Regression và kết luận nghiệm thu có giới hạn

Status: **DONE trong phạm vi năm vấn đề UI-04 và các case đã chạy**. Owner AUTH (Đinh Công Huy), tích hợp CHAT (Xuân Hoàng). Không cấp điểm rubric hoặc thay full manual QA ba máy.

| Hạng mục | Actual | Evidence |
|---|---|---|
| Android build / test APK | PASS | android-regression.txt: BUILD SUCCESSFUL |
| Android unit | 152 tests / 25 suites; 0 failures/errors/skipped | regression-counts.json, app/build/test-results/testDebugUnitTest |
| Android lint | 0 errors, 59 warnings, 2 hints; không suppress | lint-results-debug.xml và build log |
| Backend build/full tests | PASS; 73 tests / 12 suites; 0 failures/errors/skipped | backend-regression.txt, backend/build/test-results/test |
| Real PostgreSQL integration | 2 tests / 2 suites; 0 failures/errors/skipped | backend/build/test-results/integrationTest |
| Final A71 targeted suite | 9 tests PASS, 33.81s | a71-final-tests.txt |
| Auth reset assertion bổ sung | 5 Auth tests PASS, 13.025s; form mới trở về nút Hiện | a71-auth-reset-tests.txt |
| PC / Live API assertions | 9 PASS (gồm kiểm từng phía của direct) | live-api-results.json |
| Demo relations | Friendships/requests/blocks digests trước và sau bằng nhau | demo-relations-before.json / after.json |
| Khôi phục chủ máy | Original session active, credentials/theme/language restored | a71-live-results.json, theme-root-preference.json |

## Lệnh thực tế

Trong android-app: `gradlew.bat testDebugUnitTest lintDebug assembleDebug assembleDebugAndroidTest -PAUTH_API_BASE_URL=http://127.0.0.1:18080`.

Trong backend: `gradlew.bat build integrationTest installDist`, QA_DB_URL bị guard đúng `jdbc:postgresql://127.0.0.1:55484/android_chat_qa`; password chỉ đọc từ file private vào environment. Không dùng PostgreSQL nhóm hoặc In-Memory thay cho kết quả real-DB suite.

APK debug cuối SHA256 ghi trong regression-counts.json; cài bằng adb install -r. Final instrumentation classes: AuthEntryScreenTest (5), Ui04ContactsDeviceTest (2), ThemeRootDeviceTest (1), Ui04LiveDeviceTest (1). Không chạy registration device test tạo demo account. Backend tests đã bao gồm auth/privacy/chat/groups/block regressions; không tạo nhóm demo mới hoặc test mic/call trên A71.

## Phân biệt evidence

Auth/Contacts render tests dùng dependencies tổng hợp trên A71 thật, có click/assertion thật; tám ảnh yêu cầu từ các tests này, không được coi là live backend E2E. Login visible screenshot để trống input sau khi đã assert transformed text, không chứa password plaintext.

Ui04LiveDeviceTest dùng MainActivity và production AuthViewModel/repositories kết nối Backend QA → PostgreSQL QA. Chuỗi demo01 search demo10 → UI logout → demo02 submit login → search rỗng → demo01 lại rỗng; background/foreground PASS. Global search fixture theo displayName, username và phone đều trả đúng peer và không có email/phone trong public result. Fixture friend row mở đúng direct/title, repeat cùng ID, Back về Contacts; cancel giữ relation, confirm bỏ relation. Bên PC/API kiểm cả hai friend lists, không block ngoài ý muốn, direct vẫn còn, outsider bị từ chối; phone discoverability và block được kiểm riêng chỉ với fixture UI04.

Initial demo login dùng RemoteAuthRepository thật tạo session test riêng. Subsequent login gọi production AuthViewModel.submit trên main thread với input private, không nhập secret qua shell hay log; authentication vẫn qua API thật. Original encrypted session giữ trong bộ nhớ và khôi phục cuối test, kèm kiểm còn active. Không tuyên bố đã gõ mật khẩu thật bằng bàn phím cho mọi lần switch.

Late response sau logout/query change, unfriend lỗi/retry, direct lỗi/retry, connection-refresh race được kiểm bằng unit tests có điều khiển, không giả làm packet-loss test thật. Real PostgreSQL repository suite thêm message fixture và xác minh cùng message còn cho hai phía sau unfriend; source DELETE chỉ đụng friend_relationships.

## Môi trường và bảo toàn

A71 SM-A715F/API30, không emulator. Backend QA 127.0.0.1:18080, PostgreSQL QA 127.0.0.1:55484/android_chat_qa, container android-chat-qa-postgres. Giữ ADB reverse 18080. Không uninstall/clear app data, đổi Samsung theme, mic/camera/audio/call, can thiệp DEV-03, reset roles/permissions hay sửa Git history.

Backend QA được cập nhật bằng installDist. Một child Java process khởi động từ helper không còn sau lượt terminal; đã chuyển sang Start-Process -WindowStyle Hidden. Config QA đúng DB/port/storage; JWT compatibility được kiểm cryptographically với QA token hiện hữu mà không xuất token/key. Không kết luận Docker Desktop lỗi. Health và runtime metadata cuối ghi trong final-environment.json. Không sửa schema hoặc container/volume PostgreSQL nhóm.

Fixture mutations dùng user UI04 riêng ngoài 17–26, synthetic phone và offline development verification provider (không SMS thật). Credentials/token giữ ngoài repository trong thư mục owner-private; private device input xóa trong finally. Demo sessions tạo/revoke hợp lệ để kiểm login/logout; không tự thay relations demo.

## Lỗi trong quá trình làm test

- Test Kotlin expression body trả Boolean gây JUnit invalid class: đổi rõ Unit, không bỏ assertion.
- Integration compilation chưa friend với internal AUTH: associate compilation với main, không public hóa repository.
- Assertion Password semantics không thể chứng minh visibility vì keyboardType vẫn Password: kiểm actual GetTextLayoutResult masked/unmasked, value/cursor/focus và form reset.
- Live repeat-direct test ban đầu chờ ID cũ nên bấm Back sớm. Đã chờ actual room UI trước Back; final test PASS. Log lỗi harness giữ riêng a71-live-initial-harness-failure.txt.
- First compile thiếu import helper test được sửa; không suppress lint hoặc bỏ test.

## Trả lời A–K

A: 5/5 vấn đề được sửa và có evidence phù hợp. B/C: root-cause/changelog kèm đầy đủ files. D: thêm một API DELETE /friends/{targetUserId}; search/direct tái sử dụng API hiện hữu. E: các case session bắt buộc đã kiểm ở device và unit; không tuyên bố mọi timing mạng. F: direct/unfriend thực trên A71 + PostgreSQL/PC PASS. G: name/username/phone matching/privacy được kiểm cả repo/API/device như trên. H: friends mặc định A–Z, fallback/tie-break tests PASS. I: bảng regression actual ở đầu. J/K: phần chưa xác minh và manual ba máy trong UI04_REMAINING_ISSUES.md.
