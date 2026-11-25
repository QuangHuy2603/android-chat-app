# UI-06 — Recent Contacts

History chỉ được record trong visitSearchedUser sau khi user chủ động chọn result/Recent và public lookup được kiểm lại; việc query trả kết quả, typing hoặc mở search không tự ghi. Một lựa chọn hợp lệ có thể record ngay cả khi user chỉ mở public profile sheet, không cần gửi lời mời.

Storage: private SharedPreferences recent_search_contacts, keys user_<authenticated user ID>. JSON mỗi reference chỉ có id/username. Không lưu displayName/avatar snapshot, password/token/email/phone/query; không đọc danh bạ thật. Entries mới đứng đầu, distinct theo user ID, tối đa12; cùng ID chọn lại chuyển lên đầu, không tăng số lượng. Không dùng global history chung hoặc tạo endpoint/schema mới.

Khi vào Search, clear query, foreground lại và mỗi120giây lúc Search đang active/query rỗng: đọc tối đa12 references rồi tra cứu public metadata qua existing search API, match đúng ID. Username hiện tại làm lookup key; API active/block filtering vẫn có hiệu lực. Tên/avatar mới được lấy lại thay vì giữ dữ liệu lưu cũ vô thời hạn. Nếu peer không còn được API cho thấy, bị block/deleted hoặc username đổi hoàn toàn không resolve được thì bỏ reference; không thay bằng một user khác cùng prefix. Do chưa có public lookup-by-ID endpoint, trường hợp hiếm exact user không có trong page100 matching usernames cũng được omit an toàn, không mở rộng API hoặc tải mọi trang/users.

Tap Recent cũng revalidate trước navigation. Friendship được đọc mới để chọn đúng direct/public flow. Network failure không fallback sang private/stale saved profile; show error/retry và giữ references cho lần thử sau. Local history-write failure được thông báo và không chặn navigation hợp lệ hoặc che kết quả Block đã thành công. Unblock không tự biến block thành unfriend; các rule Backend/UI-04 giữ nguyên.

App logout không xóa history của tất cả tài khoản: new owner VM chỉ đọc key của mình; A login lại có thể có recent của A, B không có A. Unit và real device cases tách riêng trong test report. Không hardcode demo profiles trong production.

Live test chỉ thao tác local history của QA IDs17/18: backup raw keys, kiểm empty/selected/dedup/order/relogin rồi restore nguyên keys ở finally. Không clear app data hoặc seed history cho người dùng. Ảnh Recent chứa các user QA thật được chủ động chọn qua API trong test, không phải fake UI state. Sau test máy trả về recent data trước đó; người dùng sẽ tự tạo lịch sử khi chọn liên hệ.
