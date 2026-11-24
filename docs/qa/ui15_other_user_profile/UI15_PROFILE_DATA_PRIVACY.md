# UI-15 — Data và privacy

GET /users/{userId}/profile yêu cầu JWT/session hợp lệ, trả {user:PublicUser,personalInformation:PersonalInformation}. Cache-Control: no-store. Không trả email hoặc normalizedPhone. Avatar/displayName/bio giữ chính sách PublicUser hiện hành; không đổi phone discovery hay policy username/displayName.

AuthService.otherUserProfile tái sử dụng personalInformation: owner active tồn tại, kiểm block giữa owner/viewer, areFriends thực tế (không phải pending), rồi lọc mỗi field trước serialize. Hidden value null và visibility ONLY_ME. Android chỉ render giá trị nhận được, hideEmptyFields=true để ẩn row/section rỗng, không ghi Chưa cập nhật cho hidden fields.

22 Live API checks PASS trên PostgreSQL QA: default private, owner, public stranger, pending/friend, friend không thấy ONLY_ME, unfriend thu hồi FRIENDS, block từ chối, anonymous, không PATCH user khác, Search không chứa dữ liệu nhạy cảm, validation/atomic update/account isolation/PG row. New endpoint còn được kiểm không chứa email/phone và header no-store ở mọi GET thành công. live-results.json lưu bằng chứng không credentials.

PostgresPersonalInformationTest kiểm service/repository thật và DTO mới không email/phone/private occupation. A71 live fixture có birthDate/gender/relationship ONLY_ME: response đã lọc trước UI; ảnh chỉ có public/friend. Không sửa quan hệ demo01–demo10.
