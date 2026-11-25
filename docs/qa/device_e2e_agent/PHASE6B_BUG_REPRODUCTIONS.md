# Phase 6B — Bug reproductions

Ngày 16/11/2026, A71 SM-A715F Android11/API30, app vn.edu.hcmute.androidchat, QA Ktor18080/PostgreSQL55484. Không sửa production source.

## DEV-01 — NOT REPRODUCED trong fresh-register run mới

Đăng xuất chỉ QA account, mở Register, dùng identity mới. UI chặn password ngắn với thông báo ít nhất10 ký tự. Đổi password hợp lệ,submit. Backend201 lúc20:31:08.401;WebSocket user12 connected20:31:08.646 (245ms sau response). UI được quan sát Connected trong snapshots20:31:58,20:32:02,20:32:06; xem logs/6b-register-connection.json và6b-backend-connections.txt. Screenshot6b_fresh_register_connected.png.

Lượt observation đầu đã chạy nhưng file JSON lỗi encoding nên không dùng timestamp mất đó làm evidence. Không claim UI Connected ngay245ms;245ms chỉ là backend handshake. Không tái hiện được lỗi persistent disconnected ở lượt mới,nhưng một lần không tái hiện không chứng minh race đã được loại bỏ. Source LaunchedEffect(sessionId) lấy token rồi connect;không có token giá trị nào được log. Chưa đo nội bộ ViewModel/token lock vì không sửa instrumentation/production source.

## DEV-02 — LIMITATION OBSERVED, accessibility defect chưa xác nhận

UIAutomator có một số node bounds0 hoặc clipped dưới2270 trong khi screenshot physical2400 thấy composer/navigation/Leave;tap theo screenshot có tác dụng. Semantics labels/content-desc vẫn có. Bottom sheet Add cần kéo handle lên để thấy submit. Không suy ra TalkBack bị lỗi;TalkBack chưa bật vì có thể phát tiếng. Ghi PARTIAL,cần accessibility review sau quyền riêng.

## DEV-03 — BLOCKED ở picker/provider trước upload

ADB ls xác nhận QA_ONLY_blue.png180bytes vàQA_ONLY_text.txt41bytes. Tạo thêm JPEG772bytes,PDF hợp lệ vàinvalid PNG fixture. MediaPickerScreen dùng OpenDocument với application/pdf,text/plain;system intent OPEN_DOCUMENT typ*/* vàMIME extras hợp lý. DocumentsUI toolbar thực tế chỉ Recent/search/overflow;overflow chỉ Sort/Show hidden,không có roots/Downloads. App storage providers đều enabled;ADB roots query bị permission denial đúng Android boundary,không bypass. Người dùng tự thử cũng báo không tìm thấy file.

PNG được index đúng MIME image/png vàJPEG trong Pictures QA đúngimage/jpeg,nhưng exact-name MediaStore lookup có width/heightNULL;photo picker không nhận diện được QA thumbnail để chọn an toàn. Không xem/mở thumbnail cá nhân. Avatar GetContent cũng gặp photo picker này. Chưa xác định chắc do DocumentsProvider phiên bản/device configuration/media index hay access policy. Không có HTTP upload request từ UI cho các fixture đó nên không quy lỗi MediaRepository/backend. File picker cancellation trả app bình thường.

Reproduce:chat QA→Attach→Photo/Video/File→Document→Recent;không có navigation Downloads. Evidence screenshots/6b_saf_toolbar.png,cùng fixtures hash logs/6b-fixtures.json. PDF/TXT/JPEG/video,batch,oversize,cancel-upload/retry chưa đi qua select;BLOCKED theo cùng dependency. Cancel picker đã PASS.

## DEV-04 — CONFIRMED display-data gap

GET conversations cho QA direct6 trả id6,typeDIRECT,name=null,peerUserId9 (allowlist logs/6b-direct-metadata.json). Postgres fetchConversationSummaries SELECT c.name,peer_user_id,không JOIN users display_name. Android ChatApiService.kt dùng rawName ?: Chat #id. UI hiện Chat #6 là fallback có chủ đích vì API không cung cấp title. Không phải lỗi cắt chữ hay mất JSON parse. Ảnh hưởng UX/rubric search/chat identification;đề nghị nhóm phê duyệt fix backend summary/DTO hoặc client resolve peer name rồi bổ sung regression. Không sửa trong Phase6B.

## Harness limitations

ADB text1210 ký tự chỉ giữ446 trong IME;DB row446,một lần. Không dùng đó kết luận app cắt1210 hoặc đã test đúng1210. NumberPassword cũng cần numeric keyevents và kiểm traIME;một số input loop không tạo server request,không tính attempt-limit PASS nếu thiếu request. Các lỗi console encoding đã được sửa trong QA helper,không phải production code.

## OTP final verification

Challenge hết hạn: code gốc kiểm field khớp trước submit ở tuổi323giây;server400,DB user11 chưaverified. Challenge thứ ba: năm code sai đều thực đến server và trả400;code gốc thử ở tuổi249giây vẫn bị400,không do expiry. Request thứ tư trả429. Evidence logs/6b-otp-expiry.json,6b-otp-attempt-limit.json,6b-otp-final-server-status.txt,6b-otp-request-limit.txt. Các lượt lỗi nhập trước đó không được tính đủ năm attempts.
