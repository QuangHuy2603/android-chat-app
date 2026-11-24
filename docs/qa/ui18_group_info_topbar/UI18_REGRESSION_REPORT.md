# UI18 — regression và bằng chứng

Machine evidence: verification_summary.json, device_results.json, android_build.log, device_test_build.log và device_test.log. Backend không sửa: không build API mới hoặc chạy migration. Không dùng in-memory thay cho PostgreSQL integration; nhiệm vụ này là UI, chỉ gọi Backend QA thật đang có.

Automated Android: assembleDebug/assembleDebugAndroidTest/testDebugUnitTest/lintDebug. JUnit XML được đếm trong verification_summary.json; lint yêu cầu0errors, warnings/hints ghi riêng. Không suppress lint hoặc xóa assertion. Unit mới: stale/failed membership không giữ nhóm cũ; parser giữ group avatar. Existing member add/remove/role/leave, chat, calls, auth và session tests vẫn chạy.

A71 targeted classes: Ui18NavigationLiveTest, Ui18InfoRenderTest, Ui15ProfileRenderTest, Ui16GroupTopBarRenderTest. Mocks chỉ ở render callbacks/font/denied state; navigation/screenshots lấy MainActivity và API thật. Chọn tài khoản/group/direct QA có sẵn, không tạo group/conversation hoặc thay membership/role. Restore encrypted session/theme/language gốc ở finally; fixture push unregister trước logout. adb install -r, không uninstall/clear data.

Read-only navigation assertions: cùng IDs, unsent drafts giữ nguyên, member JSON/roles/message counts/conversation count không đổi khi chỉ xem Info/child/search. Phone/Video handler counters độc lập ở render tests; không chạy calls thật.

Live message regression riêng (scripts/qa/ui18_message_regression.py): TEXT tổng hợp trên hội thoại QA có sẵn, direct A→B và group A↔B; ghi trong message_regression.json. Reverse direct giữ policy FRIENDS của recipient: expected BLOCKED, không đổi Privacy để ép PASS. Test này tạo TEXT có chủ đích riêng, không phải mutation do mở Info. Không thực hiện live add/remove/role vì người dùng cấm tự thay membership.

Harness correction được ghi minh bạch: members endpoint trả array, không object; LazyColumn chưa compose item ngoài viewport nên dùng performScrollToNode từ parent. WS message.created broadcast có requestId=null; receiver đối chiếu content/identity và sender phải có message.ack. Không nới assertions hoặc sửa production Backend để làm test pass.

UI12/UI15/UI16 instrumentation selectors được cập nhật theo hành vi UI18 thay thế: title→Info, Profile ở trong Direct Info, GroupInfo trước MemberList. Không chạy toàn bộ instrumented suite cũ trên dữ liệu demo.

Kết quả final-source: build PASS; 193 unit tests PASS (0failure/error); lint0errors ({'Warning': 79, 'Hint': 3}); A71 **8/8 PASS**, 31.696 giây; đủ8PNG và manifest SHA256. Backend không thay đổi nên không chạy Backend build/migration/PG suite mới.
