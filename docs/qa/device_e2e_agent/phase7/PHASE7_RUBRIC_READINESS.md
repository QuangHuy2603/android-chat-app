# Phase 7 — Rubric readiness

DEV04 đã FIXED/VERIFIED trên PostgreSQL thật vàA71. Long-message input integrity đã được đóng ở case2.071ký tự với hash PC/DB khớp. Backend build,Android build/unit/lint vàtargeted device test PASS. Điều này tăng chất lượng evidence cho core chat vàunit-test quality.

Media requirement vẫn chưa có device E2E vì system DocumentsUI không tải được storage roots. Đã xác định permission denial vàchuẩn bị fixtures/hash,nhưng không cộng điểm hoàn thành media. Voice/WebRTC cần manual permission/peer thật. UI accessibility toàn diện vàhồ sơ Git/Word/ZIP chưa đủ.

**READY WITH RISKS cho tiếp tục QA;NOT READY FOR SUBMISSION/60/60.** Không tăng điểm số chỉ vì thêm reports/tests. Khoảngước tính Phase6B vẫn chỉ là tham khảo;giảng viên cần evidence chạy thật củamedia/audio/calls vàbộhồsơđúngrubric đểchấmđủ.

Ưu tiên còn lại:xử lý quyền hệ thống của picker sau khi rollback/reboot đã được duyệt nhưng không khắc phục→mediaE2Ethật→manualvoice/WebRTC→submissionpackage. Không có emulator,personaldata,audio/call hoặcGit history manipulation trong Phase7.

Bản DocumentsUI hiện là factory aml_doc_302000000 theo phê duyệt;picker vẫn crash khi mở file. Đây là trạng thái hệ thống cần lưu ý cho các app khác dùng SAF. File cá nhân và Android Chat data không bị xóa;không khẳng định media đã hoàn thành.
