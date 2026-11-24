# UI-15 — Phạm vi còn lại

Luồng chính và privacy Backend đã có bằng chứng API/PostgreSQL/A71. Không còn blocker triển khai. Test thay đổi friendship/block dùng QA fixtures riêng, không thực hiện trên demo01–demo10. Kịch bản cụ thể demo01 → demo03 chưa thao tác trên máy trong lượt này; thay bằng viewer/peer riêng để giữ nguyên dữ liệu demo.

Chưa chạy account switch/session expiry hoàn chỉnh trên A71 trong lượt UI15; unit tests đã kiểm session store clear, stale/late responses và peer switching. Chưa chạy TalkBack, đầy đủ font scale/English/System trong UI15 hoặc profile account bị xóa trên màn thật. Error path/invalid peer có state handling và unit tests; không tuyên bố tất cả case thiết bị PASS.

Chat QA trong live test không có tin nhắn nên không đo scroll retention với lịch sử dài. Code giữ SaveableStateProvider/ChatRoomViewModel hiện có; draft retention và conversation/message counts đã xác minh. Không tự phát audio/call; Phone/Video callback isolation được kiểm bằng render fake callbacks.

Không có schema/migration mới. Backend mới chỉ chạy QA; production deployment riêng chưa thực hiện. Lint warnings/hints còn tồn tại; không suppress. UI theo Blue Design System và mô tả UI15; không tuyên bố đối chiếu Stitch.
