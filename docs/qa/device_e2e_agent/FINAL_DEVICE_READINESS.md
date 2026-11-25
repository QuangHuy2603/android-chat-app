> Phase7: DEV-04 đã fix/verify;tin dài2.071ký tự khớp hash UI→PC→DB. Media vẫn BLOCKED vìsystempicker,cần lựa chọn phê duyệt đã gửi. Readiness mới ở phase7/PHASE7_RUBRIC_READINESS.md.

# Final device readiness — READY WITH RISKS

Ngày16/11/2026. Phase6B đã thực hiện các scenario còn khả thi và ghi các blocker thực tế. 39 scenario mới: 32 PASS, 1 FAIL, 3 PARTIAL, 3 BLOCKED. Trong đó 2 checks chỉ API; fixture/MIME và source-metadata là kiểm tra hỗ trợ, không được tính là UI E2E.

Các luồng core đã có UI/PC/PostgreSQL evidence: offline pending/reconnect không trùng, reply/recall/forward/delete/pin/unpin/read/pagination, group hai chiều/roles/add/remove/leave và server denial, display name/password ngắn, phone privacy/search, reject/block/unblock, OTP negative cases và rotation Contacts/Settings.

Chưa READY FOR SUBMISSION hoặc 60/60: media/avatar trên thiết bị còn BLOCKED trước chọn file; long text trên mức446 chưa có integrity proof do IME; accessibility/TalkBack và review layout toàn app còn PARTIAL; DEV-04 tên peer cần fix được duyệt; DEV-01 không tái hiện ở một run nhưng chưa loại trừ intermittent issue. Voice cần user chủ động; WebRTC cần peer engine thật và quyền riêng. Hồ sơ Git/Word/ZIP nhóm chưa được giải quyết bởi device QA.

Môi trường cuối: KtorQA18080 và databaseUP;QA PostgreSQL55484;container nhóm5432 giữ nguyên. Reverse18080;rotation auto0/user0;font_scale0.8 đã khôi phục. App ở chat list tài khoản QA11,phone vẫn unverified sau negative tests;không đổi session cá nhân. Không production code change hoặc Git history change.

Các phần cuối không thể tự gán PASS: USER MANUAL AUDIO TEST REQUIRED; BLOCKED — SECOND WEBRTC PEER REQUIRED;system picker cần truy cập được thư mục QA trước media E2E. Không có MANUAL USER PASS do Agent tự nhận.
