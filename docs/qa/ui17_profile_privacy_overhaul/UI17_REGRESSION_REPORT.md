# UI17 — regression

Xem verification_summary.json để biết số lượng cuối từ JUnit XML/lint XML; không dựa vào số test file. Logs: android_build.log, backend_build.log, device_test_build.log, device_test.log. Không suppress lint hoặc sửa password policy. Không gọi connectedDebugAndroidTest để tránh uninstall app.

Đã bổ sung/cập nhật:
- PersonalInformationViewModelTest: PATCH đúng field/body, failure giữ draft, retry và double tap.
- ProfileToolsViewModelTest: typed single preference, failure giữ ACK state, lock mutation và QR stable positive ID.
- PostgresUi17PrivacyTest: thật trên QA 55484; field/privacy/channel blocks/friend visibility/source proof/expiry/bio/newline/call direction/WS-first/group compatibility/history READ.
- Ui17ProfilePrivacyLiveTest và cập nhật Ui14 render/live selectors theo editor mới.
- scripts/qa/ui17_live_privacy.py: REST/WS/signaling/source tests rerunnable, private fixture credentials và fixture-only push disable.

Regression tìm và sửa: Avatar source sheet stale khi re-enter; call-only block làm ẩn friend/search; READ replay có thể tiết lộ marker cũ; signaling cần hỗ trợ WS-first thật thay vì buộc client gọi REST trước; group-call DIRECT bypass; registry cache không phản ánh WS state; footer Save cần tránh IME. Các scenario liên quan đã có assertion/bằng chứng, không gộp media hardware vào signaling PASS.

Backend/DB cuối vẫn phải UP cùng 18080/55484. Original users/blocks bảo toàn bằng fingerprint. Chưa có môi trường Git trong mobile-main để tạo diff/commit; không sửa Git history.

Kết quả automated hiện tại: Android build PASS; 191 unit tests, 0 failure/error; lint 0 errors (78 warnings, 3 hints); Backend build PASS, 79 tests; PostgreSQL QA integration 5 tests; live API/WS 21 nhóm và avatar security 3 nhóm PASS. Final targeted device rerun sau thay đổi IME/consent: PASS 3/3, 48.026 giây (device_test.log).

Android contract regression bổ sung: ContactsRepositoryTest kiểm proof parse từ search/phone, chuyển đúng proof của result được chọn, không tự gắn proof cũ vào legacy request; ContactsViewModelTest kiểm controller account khác không nhận proof của account trước.

Lưu ý handoff metadata: full fingerprint 99 users khớp tại snapshot sau tests, trước khi mở lại app bằng phiên gốc. Khi mở lại, presence sẵn có cập nhật last_seen_at nên full users hash đổi; không khẳng định byte-identical sau thao tác đó. Không user cũ nào có updated_at thay đổi sau migration; 12 block gốc vẫn khớp hash. Không rollback presence để làm đẹp báo cáo. Chi tiết preservation_results.json.
