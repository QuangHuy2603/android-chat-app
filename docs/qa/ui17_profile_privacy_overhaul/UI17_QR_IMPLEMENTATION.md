# UI17 — QR thật

Payload QR là androidchat://profile/<userId dương>, ổn định theo tài khoản. Không JWT, refresh token, password, OTP, email hoặc dữ liệu private. Màn hình có avatar, tên, username và QR thật; không đưa QR vào MainSearchTopBar.

ZXing Core 3.5.3 tạo matrix QR (Apache-2.0): https://github.com/zxing/zxing ; license https://github.com/zxing/zxing/blob/master/LICENSE . Dependency chỉ ở Android; không SDK trả phí/camera scanning SDK.

Receiver tối thiểu: dán link AndroidChat trên màn hình QR → POST resolver có auth → đúng hồ sơ bằng OtherUserProfileViewModel. Không tự thêm bạn hoặc cấp quyền xem field. Back trở lại QR, không nhảy nhầm về chat room. Server kiểm target ACTIVE, message/global block protection, scheme/path/query, card signature và discovery preference.

Independent decode: zxing-cpp cài riêng trong thư mục QA tạm giải mã bitmap gốc và toàn bộ screenshot A71 thành đúng payload; qr_decode_results.json. Unit test kiểm positive ID/payload. Live tests kiểm auth, payload sai, disabled QR, proof không dùng làm login token, wrong viewer/source/target và signed card.

Camera scanner, chọn ảnh QR từ SAF và OS deep-link interception chưa triển khai trong phần receiver tối thiểu; không báo đã scan camera. Luồng dán identifier và mở hồ sơ trên A71 đã có bằng chứng UI. QR profile public ID có thể được chia sẻ, nhưng mọi đọc profile/private fields vẫn do server kiểm quyền.
