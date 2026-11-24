# UI17 — nguồn kết bạn có chứng cứ

Server không tin source do client tự khai. Search/phone resolver cấp proof ngắn hạn bind viewer/target/source/expiry, audience tách khỏi access token. QR resolver chỉ cấp proof khi target bật QR requests. Common-group endpoint kiểm active membership chung thật. Contact card do owner tạo, ký và có audience/expiry riêng; resolver không nhận card giả. Tắt source sau khi mint proof vẫn từ chối request mới.

Android User thêm optional discoveryToken; RemoteContactsRepository parse và ContactsViewModel truyền proof gắn với result đang chọn. Không dùng global map hoặc persist proof/search profile snapshot xuyên account. Existing recent history tiếp tục lưu identifier, session controllers clear state khi đổi account.

Không có proof chỉ được giữ tương thích khi cả ba switch mới đều bật; khi source bị giới hạn, legacy endpoint không bypass được bằng source string hoặc thiếu proof. Search/verified phone là nguồn riêng có bằng chứng, không bị gán nhầm là QR. Phone chỉ cấp lookup/proof nếu target đã verified và discoverable.

PG/live tests: wrong viewer/target/source, proof hết hạn, signed/tampered card, QR off, common group không tồn tại, actual shared group và thay preference sau khi mint. Actual create/cancel request với group/card proof trên tài khoản UI17 mới; không thay friends demo. Có thể xem profile từ QR khi QR requests tắt, nhưng proof null và không tự phát sinh friend request.

Android contract regression bổ sung: ContactsRepositoryTest kiểm proof parse từ search/phone, chuyển đúng proof của result được chọn, không tự gắn proof cũ vào legacy request; ContactsViewModelTest kiểm controller account khác không nhận proof của account trước.
