# UI17 — block theo kênh

V008 thêm messages_blocked/calls_blocked NOT NULL DEFAULT TRUE vào user_blocks. Mọi row cũ giữ cả hai lớp bảo vệ. Typed block mới chỉ bật kênh được chọn, không bật ngầm kênh kia. Unblock một kênh giữ flag kia; chỉ dọn row khi cả hai false. Legacy block endpoint vẫn bật cả hai.

Message block giữ bảo vệ profile/search/phone discovery/friend-list trước đây; call-only block không ẩn bạn khỏi danh bạ, không chặn profile/search và nhắn tin. Hai typed GET lists dựa đúng flag, không dùng một danh sách giả cho cả hai. Generic legacy blocked list đại diện message blocks.

Phát hiện và sửa trong review: kiểm tra chung theo sự tồn tại row có thể vô tình ẩn bạn khi chỉ chặn cuộc gọi. PG regression kiểm friend list, peer profile, search và khả năng message vẫn có khi calls bị chặn. A71 kiểm Bỏ chặn tin nhắn không làm mất row ở Chặn cuộc gọi.

Fingerprint 12 block cũ (ba cột gốc) giữ nguyên; sau migration tất cả 12 flags đều true. Không sửa dữ liệu block của demo01–demo10. Xem migration_evidence.json và preservation_results.json.

Lưu ý handoff metadata: full fingerprint 99 users khớp tại snapshot sau tests, trước khi mở lại app bằng phiên gốc. Khi mở lại, presence sẵn có cập nhật last_seen_at nên full users hash đổi; không khẳng định byte-identical sau thao tác đó. Không user cũ nào có updated_at thay đổi sau migration; 12 block gốc vẫn khớp hash. Không rollback presence để làm đẹp báo cáo. Chi tiết preservation_results.json.
