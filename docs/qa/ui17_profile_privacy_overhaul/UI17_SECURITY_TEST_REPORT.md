# UI17 — security evidence

Backend unit/route suite và PostgreSQL integration suite chạy riêng; kết quả XML được tổng hợp trong verification_summary.json. Live evidence: live_api_results.json, avatar_security_results.json và auth_smoke_results.json. Không thay test để che production failure.

Các trường hợp đã xác minh: authenticated session bắt buộc; logout revoke access; field visibility owner/friend/stranger; invalid/future date; targeted field không ghi đè peer fields; typed block độc lập; owner history/URL; invalid MIME/text and >5MB avatar; source proof viewer/target/source/expiry/tamper/audience; legacy source bypass; active common group; direct send/forward policy; READ off/on/DELIVERED replay; original call direction/role/state, forged/ended calls và group endpoint bypass.

Hai correction của harness được phân biệt với source bug: Bio Save selector ban đầu dùng nhãn cũ; card tamper probe cần đổi byte chữ ký thay vì chỉ ký tự cuối có thể trùng hoặc là pad bits base64. Test hiện đổi ký tự đầu signature và yêu cầu 400. Negative assertions vẫn được giữ.

Actual hardware audio/camera/permissions, SAF picker và multi-device WebRTC chưa chạy. Không đọc dữ liệu cá nhân. Agent không tạo JWT secret/password mới trong source/log/report; credentials fixture ở private runtime ngoài repo. Chỉ schema/fixture QA, không database nhóm.
