# Rubric gap analysis — Phase 5

Ngày 16/11/2026. QA: `android-chat-qa-postgres`, DB `android_chat_qa`, volume `android_chat_qa_pgdata`, `127.0.0.1:55484`. Ktor QA cổng 18080, JDBC `jdbc:postgresql://127.0.0.1:55484/android_chat_qa`. Không dùng repository in-memory cho lượt live này. Password đọc từ local temp ACL current-user-only; không ghi giá trị vào repo/log/report. Container/volume nhóm không bị thay đổi.

Rubric source: docs/requirements/rubric_vn.pdf. Technical max 60; demo/viva 40 chưa chấm.

| Nhóm | Trạng thái |
|---|---|
| A. Implemented | Auth/chat/group/contacts/block/media/localization source; phone provider chỉ dev/test |
| B. Automated | 133 Android +72 backend tests PASS; lint zero errors |
| C. PostgreSQL/live | 15-table schema;54 live checks PASS; restart persistence PASS |
| D. A71 | PENDING MANUAL QA: UI,rotation,draft,permissions,notifications,real upload/voice/network |
| E. WebRTC | BLOCKED — SECOND WEBRTC PEER REQUIRED |
| F. Submission | SUBMISSION PENDING: snapshot thiếu .git,Word tổng/ZIP nhóm chưa có |

Ước tính bảo thủ: submission 2–3/5; core 16–18/20; advanced 10–12/15; creative 0–1/5; UI/tests 11–13/15; tổng **39–47/60**, confidence thấp–trung bình. Không chấm 60/60 từ API/unit tests.

Còn thiếu: SMS provider thật, manual A71/visual evidence, WebRTC media hai chiều, canonical history/Word/ZIP theo rubric, release packaging; migration ledger và launcher Windows cần xử lý trước production. DB QA 15 bảng không giải thích chắc chắn con số 14 của catalog lịch sử.

**READY FOR FULL MANUAL QA**, với điều kiện chủ máy cấu hình app tới backend QA cổng 18080 và tiếp tục ghi PASS/FAIL thật. Chưa READY FOR PRODUCTION/SUBMISSION. Không có call/media audio được kích hoạt bởi Agent.
