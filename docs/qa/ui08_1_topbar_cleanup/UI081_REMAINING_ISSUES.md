# UI-08.1 — Remaining issues

Không còn blocker UI081 được xác nhận sau các ca header/Idle/Active/navigation. Các giới hạn:

- Attachment lượt này chỉ có text, không có2ảnh gốc để pixel comparison. Flat blue/icon/text/plus đúng mô tả; không claim pixel-perfect reference.
- Legacy UI05 chat-header requirement đã được user thay thế. Automated identity checks nay kiểm Profile và absence của chat header; không khôi phục header cũ chỉ để test cũ pass.
- 169 unit/15device tests không có nghĩa mọi trạng thái feature đều được thao tác live. Controlled render cases được ghi rõ. Light/Dark4tabs và Search/Back/Plus là real MainActivity; Theme SYSTEM dùng OS hiện tại, không đổi cài đặt Samsung.
- Chats/Contacts ít rows, Calls QA17 empty. Long-list calls/details dùng fixture, không claim live populated call history. Task này không sửa gap WS→call_sessions/MISSED/duration đã ghi UI07; WebRTC/voice/media E2E chưa kiểm lại.
- TalkBack/mọi màn hình/mọi font/3thiết bị thật chưa kiểm trong lượt này; font1.3 có controlled render coverage. Không phát audio để test accessibility.
- Còn58 lint warnings/2hints,0errors; một advisory unused placeholder sau khi bỏ header. Không suppress hoặc đổi expected business assertions.

Profile avatar/name/bio/settings giữ nguyên. Source không đổi Auth/business/Backend/DB/WebSocket/media/WebRTC. Owner session/theme/language/recent khôi phục; không cần người dùng cấp permission hay đổi hệ thống để dùng UI081. Khi mất USB reverse, chạy START_QA.cmd như workflow QA hiện có.
