# UI-07 — Backend và PostgreSQL

Audit: call_sessions V006 có call_id, conversation_id, caller_id/callee_id, media, mode, state, participant_ids/active_participant_ids JSONB, updated_at. Registry persist ở invite/answer/end/group join/leave và load lại sau restart. Có GET /calls/{callId} cho signaling session; chưa có list history, start/answer/end timestamps hoặc duration. States thực: RINGING, ACCEPTED, DECLINED, ENDED, ACTIVE. Không có MISSED/CANCELLED/FAILED domain state. Không sửa state machine WebRTC để phục vụ UI.

Bổ sung:

- GET /calls/history?limit=30&cursor=...&missed=false; limit1..100, keyset (updated_at,call_id) descending; items + nextCursor + hasMore + missedSupported=false.
- GET /calls/history/{callId}; record thuộc participant thì200, không tồn tại/ngoài quyền404. Cả hai routes yêu cầu JWT/session validation hiện hành; không đọc userId query để quyết định owner.
- SQL WHERE caller/callee hoặc participant/active IDs chứa authenticated user. Không tự đưa mọi member trong conversation vào history. Direction dựa chính xác caller_id == viewer: OUTGOING, còn participant khác INCOMING.
- Peer profile JOIN chỉ user ACTIVE, projection tối thiểu displayName/username/avatar. Group name/avatar chỉ khi viewer còn ACTIVE conversation member; group history record của người từng tham gia vẫn có thể tồn tại nhưng metadata không còn được phép sẽ null. Không trả phone/email/participant list.
- updatedAt đúng cột updated_at, không giả call start. Detail và page cùng WHERE/projection, không cache xuyên tài khoản. Android dùng existing AuthTokenProvider và transport, refresh tối đa một lần khi401, job cancellation kiểm sau HTTP.
- missed=true trả empty với missedSupported=false vì schema/state machine không ghi nhận missed, không sửa dữ liệu cũ. Không migration, không seed production history.

Muốn missed/duration đầy đủ sau này cần chốt terminal reason/timestamps, quy tắc timeout/caller cancel/decline/group per-user events và migration forward-only có regression; lịch sử cũ tiếp tục unknown. Đây là khoảng trống domain, không thể suy ra chính xác từ hiện trạng ENDED/updated_at.

Bằng chứng: backend-regression.txt full unit và PostgreSQL QA integration. Integration dùng TEMP tables cùng connection, shadow chỉ trong pg_temp, transaction rollback, không gọi invite hoặc ghi bảng public. Live API QA18080/55484 có7 checks PASS trong live-api-results.json; QA17 count=0 trước kiểm. Không dùng in-memory để thay PostgreSQL integration; route unit fixtures được ghi riêng. Restart chỉ Backend process được xác minh classpath mobile-main + TCP55484, không restart PostgreSQL/group containers.


### Kiểm tra write path Android hiện hành

Điểm OPEN xác nhận từ source: MainActivity truyền CallSignalSender vào CallViewModel/GroupCallViewModel; Android gọi WS call.signal, trong khi ChatWebSocketRoutes.handleCallSignal chỉ broadcast, không persist registry/SQL. Do đó HTTP Call Registry đã có persistence không đồng nghĩa luồng WebRTC Android đang ghi history. UI07 chỉ nối read API vào records có sẵn, chưa thay write/signaling flow. Không claim WebRTC→history recording PASS; xem UI07_REMAINING_ISSUES.md. Missed và duration vẫn thiếu domain events/timestamps như trên.
