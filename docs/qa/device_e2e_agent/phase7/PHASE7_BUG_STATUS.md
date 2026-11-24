# Phase 7 — Bug status

| ID | Trạng thái | Evidence / giới hạn |
|---|---|---|
| DEV-04 | FIXED / VERIFIED | PostgreSQL repository test,Android parser regressions,live API,A71 list/room;DIRECT viewer-specific ACTIVE peer name;GROUP unchanged;inactive fallback retained |
| DEV-03 | ROOT CAUSE CONFIRMED / BLOCKED REMEDIATION | System DocumentsUI root-provider permission denial;active MANAGE_DOCUMENTS grant absent; hidden factory grant present before rollback;factory rollback approved/executed;grant still absent and factory crashes;reboot approved/executed;denial and factory crash still reproduced |
| DEV-01 | NOT REPRODUCED / MONITOR | Phase6B fresh-register handshake worked;Phase7 reopen/reconnect worked;no speculative production fix |
| DEV-02 | PARTIAL / TOOL LIMITATION | Zero/clipped UIAutomator bounds not sufficient to prove accessibility bug;TalkBack/audio not run |
| Long-input integrity gap | CLOSED for2.071-character case | Compose semantic input/read-back,device bubble,PC WS hash and PostgreSQL hash match |
| Media E2E | BLOCKED | File selection cannot complete safely;no false PASS from PC-only upload |

Không phát hiện production regression được xác nhận trong các case đã chạy. Compile/assertion failures trong quá trình viết QA test được ghi ở regression report;không phải lỗi app được che bằng sửa expected result. Đã rollback riêng DocumentsUI theo phê duyệt người dùng;đã reboot theo phê duyệt nhưng chưa sửa system permissions/roles. Không xóa Android Chat data hay file cá nhân.
