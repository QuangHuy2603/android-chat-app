# Pre-manual QA checklist

Ngày 16/11/2026. QA: `android-chat-qa-postgres`, DB `android_chat_qa`, volume `android_chat_qa_pgdata`, `127.0.0.1:55484`. Ktor QA cổng 18080, JDBC `jdbc:postgresql://127.0.0.1:55484/android_chat_qa`. Không dùng repository in-memory cho lượt live này. Password đọc từ local temp ACL current-user-only; không ghi giá trị vào repo/log/report. Container/volume nhóm không bị thay đổi.

**READY FOR FULL MANUAL QA**. PostgreSQL migrations/schema,live API/security và backend-restart persistence đã có evidence. Production source không thay đổi; Android/backend automated regression cùng source PASS.

- [x] Port 55484 ngoài Windows excluded ranges,QA container/volume riêng.
- [x] V001–V006 trong transaction/stop-on-error;15 tables/33 indexes/15 FKs.
- [x] Health UP/database UP;43 API/WS checks +11 restart/oversize checks PASS.
- [x] Container nhóm vẫn chạy trên 5432 với volume cũ; không ghi DB nhóm.
- [ ] Chủ máy tự cài APK,đổi debug API base URL thành http://127.0.0.1:18080 và ADB reverse tcp:18080 tcp:18080 nếu dùng USB. Không dùng mapping 8080 từ hướng dẫn cũ cho backend QA này.
- [ ] Auth/account switch;contacts/phone dev-only;direct/group/block/reconnect/receipts.
- [ ] Rotation/draft,background/foreground,EN/VI,notifications,permissions.
- [ ] Ảnh/video/PDF/file;voice chỉ khi user chủ động record/play.
- [ ] WebRTC cần peer thật;không coi signaling PASS là media hai chiều.
- [ ] Nhóm tích hợp source vào canonical repo bằng history thật;Word tổng/screenshots/APK/ZIP/AI disclosure.

Backend QA đang chạy trên 18080 và PostgreSQL QA trên 55484. Credential local temp không cung cấp trong report. Không chỉnh .git,không điều khiển A71/emulator/audio/call. Nếu cần dừng,hãy chỉ dừng QA resources theo tên,không dùng docker prune/down toàn cục.
