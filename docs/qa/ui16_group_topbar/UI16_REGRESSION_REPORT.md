# UI-16 — Regression report

## Build và automated checks

- Android assembleDebug: PASS.
- assembleDebugAndroidTest: PASS.
- testDebugUnitTest: 185 tests, 0 failures/errors/skips (unit-results.json).
- lintDebug: 0 errors, 72 warnings, 2 hints. Không suppress lint.
- Backend tests không chạy lại: UI16 không sửa Backend/schema/repository/permission code.

Command full Android: `gradlew.bat -p android-app --no-daemon --max-workers=2 assembleDebug assembleDebugAndroidTest testDebugUnitTest lintDebug -PAUTH_API_BASE_URL=http://127.0.0.1:18080`.

Logs thực tế: android-app/app/build/ui16-build.log, ui16-test-final.log và ui16-device-final.log.

## Samsung A71

Galaxy A71 R58N221253X / Android11 API30; cài APK bằng adb install -r, không uninstall/clear data. Chạy trực tiếp am instrument, không Gradle connected task.

- Ui16GroupTopBarRenderTest: PASS 1/1 (3.045s). Light/Dark + fontScale1.3 qua LocalDensity trong test, không đổi system font. Title text và vùng trống/menu cùng callback nhóm; Back/Phone/Video độc lập; không callback peer/direct info; tên dài và icon vẫn hiện.
- Ui16GroupNavigationLiveTest: PASS 1/1. Lượt thu ảnh native cuối 14.561s. Nhóm QA đã tồn tại ID 135, tài khoản QA demo01; không tạo nhóm/đổi thành viên.
- Ui12InfoRenderTest: PASS 2/2.
- Ui15ProfileRenderTest: PASS 3/3.

Tổng 7 test methods thiết bị liên quan PASS. Một lượt render đầu lỗi selector child Text vì parent clickable merge semantics; sửa finder useUnmergedTree, giữ các assertion và chạy lại PASS. Kỳ vọng nhóm cũ trong UI12 được cập nhật đúng spec mới, đếm cả title và menu cùng callback.

Live mở nhóm thật từ Chat List, nhập draft chưa gửi, chạm vùng trống tên → màn GroupMembers hiện có; VM conversationId đúng 135, member list tải thành công. Back giữ đúng conversationId/draft; menu mở cùng màn/cùng ID. Không có OtherUserProfile/Direct ConversationInfo trong luồng nhóm. Light/Dark chụp thật; SYSTEM kế thừa theme và topbar/draft vẫn hiện. Sau đó direct chat: tên mở OtherUserProfile; menu mở ConversationInfo.

GET members trước/sau bằng nhau, gồm roles; message count và conversation count trước/sau không đổi. device-results.json lưu PASS flags. Login/logout test dùng Auth hiện có; mở GroupInfo chỉ dùng GET members, không gửi group mutation.

## Screenshot evidence

Đã thu và xem năm ảnh A71 thực tế trong screenshots: group_topbar_light.png, group_topbar_dark.png, group_info_from_title.png, group_info_from_menu.png, direct_topbar_regression.png. Lượt đầu UiAutomation bitmap của menu trống thoáng qua; đổi helper test sang redraw + native screencap và thu lại ảnh thật. Không sửa bitmap hoặc production UI để tạo ảnh.

Test finally logout session test, phục hồi original session/theme/language. Đã dọn chỉ cache test UI16. Giữ reverse tcp:18080 và Backend/DB QA 18080/55484. Không microphone/camera/audio/call, không database/container/volume nhóm hoặc Git history.
