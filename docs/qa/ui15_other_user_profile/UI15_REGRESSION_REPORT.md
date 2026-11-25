# UI-15 — Regression

| Check | Kết quả |
|---|---|
| assembleDebug | PASS |
| assembleDebugAndroidTest | PASS |
| Android unit | 185 PASS, 0 failures/errors/skips |
| lintDebug | 0 errors, 72 warnings, 2 hints |
| Backend full tests | 79 PASS |
| PostgreSQL integrationTest | 4 PASS, QA 55484/android_chat_qa |
| Live API profile/privacy | 22 PASS |
| Ui15ProfileRenderTest trên A71 | 3 PASS |
| Ui15OtherProfileLiveTest trên A71 | PASS |
| Ui13ProfileRenderTest trên A71 | 2 PASS |

Unit tests mới kiểm invalid/self target, lỗi không fallback dữ liệu người khác, đổi peer trong lúc response cũ bị giữ, và ViewModelStore clear ở session boundary. Render tests chỉ gọi fake callback để kiểm Phone/Video độc lập, không thực hiện cuộc gọi thật; group không expose profile entry; hidden fields và owner settings/save không xuất hiện.

A71 live dùng hai QA fixtures riêng tạo direct conversation trước test. UI mở chat từ Chat List, nhập draft không gửi, click phía trống title, fetch đúng peer ID, kiểm name/bio/public/friend fields và hidden date response, không bottom navigation/edit/settings. Back giữ draft; menu ba gạch vẫn mở conversation info; conversation/message counts không đổi. Light/Dark có ảnh thật.

APK được cài bằng install -r. Direct am instrument; không chạy Gradle connected task, emulator, uninstall/clear data. Test finally logout session fixture, phục hồi original session/theme/language. Cache private QA tạm dọn sau thu evidence. Backend/DB QA vẫn UP, giữ 18080/55484 và ADB reverse.

Screenshot thật: screenshots/chat_topbar_click_area.png; other_user_profile_top.png; other_user_profile_personal_info.png; other_user_profile_work.png; other_user_profile_dark.png; back_to_chat.png. Không chỉnh sửa bitmap. Một lượt ảnh personal-info trống do capture sau scroll; đã chạy lại với đồng bộ UI và không scroll khi row đang visible.

Lượt cuối live profile + 2 owner-profile render: OK (3 tests), 22.458 giây. Sau thu ảnh đã phục hồi session/theme gốc qua finally, mở lại MainActivity và xác minh Backend UP/Database UP, reverse tcp:18080 còn nguyên.
