# UI17 — Samsung A71

Thiết bị thật R58N221253X, Android11/API30; app vn.edu.hcmute.androidchat; Backend18080 qua ADB reverse. Chỉ adb install -r, không uninstall/clear data/emulator/system settings. Test dùng tài khoản UI17 mới (private input), lưu session/theme/language gốc và khôi phục ở finally. Push registration của fixture được unregister trước logout để không gửi signal QA vào điện thoại về sau.

Ui17ProfilePrivacyLiveTest đi qua production MainActivity: Settings → bảy hàng → editor/visibility/cancel/save/remove; Bio multiline; Avatar source/preview/production Save/history re-entry; QR thật/dán identifier/mở peer profile/Back; Privacy ba sheets/server persistence; hai block lists/unblock một kênh; source switches, Light/Dark/System và recreate. Consent sync chỉ mở/Hủy, không confirm đọc contacts.

Ui14PersonalInformationTest giữ regression draft/privacy/callback và layout dark font1.3 bằng Compose density, không đổi font toàn hệ thống. Kết quả final ở device_test.log và device_results.json. 15 PNG yêu cầu nằm trong screenshots/; qr_raw.png là bitmap phục vụ decoder độc lập. Review contact sheet chỉ là ảnh ghép thu nhỏ để kiểm layout; bằng chứng gốc là từng PNG.

Avatar fixture được đưa vào production selection method của ViewModel từ test; không giả là chọn qua system picker. Camera/SAF UI E2E chưa được thực thi. Không gọi mic/camera/audio/WebRTC. Đây là targeted QA, không tuyên bố đã chạy lại toàn bộ các phase hoặc test suite instrumented cũ.

Lượt final-source: OK (3 tests), 48.026 giây. Đã nhìn ảnh xác minh footer Lưu nằm trên bàn phím, đủ 15 screenshot gốc và QR raw được giải mã độc lập. Cache input/ảnh UI17 được dọn theo đúng tên sau khi thu evidence; app đã mở lại với encrypted session gốc và ADB reverse18080 còn nguyên.
