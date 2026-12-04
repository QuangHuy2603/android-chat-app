# API & Realtime Contract (`docs/api-contract.md`)

## Call experience corrections — 2026-12-05

- Apply new migration `V011__call_chat_events.sql` before running the matching backend. It adds server timestamps (`created_at`, `connected_at`, `ended_at`), terminal `outcome`, and a durable pending chat-event flag. Historical terminal calls are left without invented durations or new cards. Migration has NOT been applied in this code-only revision.
- Authenticated `POST /calls/connected` accepts `{ "callId": "<uuid>" }`. Only an active participant bound to the call may report native media connection after acceptance; the first report sets `connectedAt` and state `ACTIVE`. WebSocket `call.connected` uses the normal revisioned session snapshot. This is client-reported media evidence, not a server measurement of RTP traffic.
- `POST /calls/end` additionally accepts optional `reason`: `HANGUP` (default, preserves manual hangup), `TIMEOUT`, or `FAILED`. An unanswered ringing timeout becomes `EXPIRED`/`MISSED`; accepted calls with no media connection never become successful duration records. Snapshots add `createdAt`, `connectedAt?`, `endedAt?`, `outcome?`, `callerName?`. Active/single-call recovery resolves the caller name from the user profile when available. Existing 30-second ringing, 20-second negotiation and 15-second disconnect deadlines remain.
- Terminal outcomes: `COMPLETED`, `MISSED`, `DECLINED`, `CANCELED`, `FAILED`. A terminal session with `conversationId` produces one server-generated `SYSTEM` chat message, with deterministic UUID derived from `callId`. Metadata: `{event:"call.ended",callId,media,mode,outcome,durationSeconds,callerId,calleeId?,startedAt,endedAt}`. Duration counts from the first connection report to terminal time, and is zero for unsuccessful calls. The message is stored via the chat repository and broadcast as `message.created` to current members; a persisted pending flag retries failures after process restart without inserting duplicate messages. REST message history remains the recovery source if delivery fails after insertion.
- Clients cannot send `SYSTEM` messages or arbitrary `event` metadata via `message.send`; system cards cannot be forwarded into a different conversation. Client send/forward operations reject UUID v3 identifiers, reserving the server's derived event identifiers so a client cannot occupy a call-card deduplication key; normal clients continue generating the documented UUID v4. Call cards use the current room's existing voice/video call action for “Gọi lại”.
- Call FCM payloads additionally carry `callerId`, `calleeId`, `outcome` when available. Android handles `EXPIRED`/`MISSED` for the recipient using a deduplicated missed-call notification that opens the conversation. Incoming caller display names prioritize the account's local conversation nickname. System call cards do not generate an additional ordinary message push.
- Android distinguishes `MISSED` from connection `ERROR` and dismisses both terminal screens; the caller sees a short Vietnamese explanation. Signaling logs contain call/negotiation IDs and state only, never SDP, ICE payloads, addresses or credentials. Video rendering uses TextureView/EglRenderer with track sink and EGL ownership cleanup.
- This revision is source-only: no build, APK, migration, unit/integration test execution, or device validation was performed. Native crash/video recovery is NOT TESTED ON DEVICE.

## Stable local QA integration — 2026-12-04

Approved task scope: current features plus three-device group audio/video, real FCM and ongoing audio while backgrounded. All devices must install the matching QA APK; the legacy deterministic `group-<conversationId>` call flow is replaced.

- Existing `/calls/invite`, `/calls/answer`, `/calls/decline`, `/calls/end` and group invite/join/leave REST routes own lifecycle mutations. `GET /calls/active` returns an array of authorized session snapshots, optionally filtered by `conversationId`; `POST /calls/group/{callId}/decline` declines one invitation.
- Snapshots retain existing fields and add `revision: Long`, `expiresAt: ISO-8601?`, `declinedParticipantIds: Long[]`. Lifecycle WebSocket events carry the same snapshot. Each call uses a server-issued UUID, and an invitation never constitutes consent to capture audio/video.
- `call.signal` carries OFFER/ANSWER/ICE between authorized joined peers, with optional `negotiationId: UUID`. Group recovery additionally supports targeted `RENEGOTIATE` as described below. One local call per account; 30-second invitation expiry, 20-second negotiation timeout and 15-second disconnect grace. Group peers use one shared local media capture per device.
- Push payloads include `eventId`, `recipientUserId` and message/call identifiers; call payloads include revision and expiry. They never contain SDP, credentials or private keys. Android deduplicates WebSocket/FCM notifications and resolves cold-start invitations against the authenticated REST snapshot.
- Migration V009 adds server-created `forwarded_media_grants(message_id, media_id, conversation_id)`. Only an authorized forward operation creates a grant transactionally; media downloads additionally check active destination membership and a nonrecalled forwarded message. Arbitrary message payloads do not grant media access.
- Migration V010 adds durable call lifecycle metadata. Existing migrations remain unchanged. Caller identity and session binding come from JWT, never request-body identity.
- Media format/size policy remains unchanged. OTP authentication, E2EE, retained multi-account switching and cross-network TURN deployment are outside this QA task. Runtime readiness requires actual three-device and FCM evidence, not only source/build tests.

> **Trạng thái:** `DRAFT v0.1` — Chủ trì soạn thảo: **Xuân Hoàng (CHAT)** (mốc D02)  
> **Cần review & chốt chung:** **Đinh Công Huy (AUTH)** · **Nguyễn Quang Huy (MEDIA)**  
> **Tham chiếu:** [ke_hoach_40_ngay_android_chat_kotlin.md](../ke_hoach_40_ngay_android_chat_kotlin.md) · [AGENTS.md](../AGENTS.md)

---

## 1. Quy ước chung bắt buộc

1. **Xác thực & phân quyền:**
   - Mọi API có dữ liệu riêng đều yêu cầu `Authorization: Bearer <accessToken>` (JWT).
   - Server luôn xác thực danh tính từ JWT (không tin `userId`/`senderId` do client tự gửi) và kiểm tra quyền thành viên/sở hữu/trạng thái chặn trước khi đọc hoặc ghi dữ liệu (chống IDOR).
   - Không ghi token, OTP, mật khẩu hay nội dung nhạy cảm vào log.
2. **Định danh & thời gian:**
   - Khóa chính thực thể (`User`, `Conversation`, `Message`, `MediaObject`, `CallSession`): số nguyên 64-bit (`Long` / PostgreSQL `BIGINT`).
   - `clientMessageId`: chuỗi `UUID v4` do client sinh trước khi gửi, dùng làm khóa chống gửi lặp (idempotency).
   - Thời gian: do server quyết định theo UTC, chuẩn **ISO-8601** (ví dụ `2026-11-12T13:00:00Z`).
3. **Phân trang (Cursor Pagination):**
   - Tham số query: `?cursor=<string>&limit=<int>` (`limit` mặc định `30`, tối đa `100`).
   - Phản hồi chuẩn:
     ```json
     {
       "items": [],
       "nextCursor": "opaque-cursor-or-null",
       "hasMore": false
     }
     ```
4. **Định dạng lỗi thống nhất:**
   ```json
   {
     "error": {
       "code": "FORBIDDEN",
       "message": "User is not a member of this conversation",
       "requestId": "req-123e4567"
     }
   }
   ```
   - Mã lỗi chuẩn: `UNAUTHORIZED` (401), `FORBIDDEN` (403), `NOT_FOUND` (404), `VALIDATION_ERROR` (400), `CONFLICT` (409), `BLOCKED` (403), `RATE_LIMITED` (429), `INTERNAL_ERROR` (500).

---

## 2. Cấu trúc dữ liệu cốt lõi (Database Schema / Domain Models)

### 2.1. Bảng thuộc module CHAT (Owner: Xuân Hoàng)

#### `conversations` (`Conversation`)
| Cột | Kiểu (PostgreSQL) | Ràng buộc / Ghi chú |
|---|---|---|
| `id` | `BIGSERIAL` | `PRIMARY KEY` |
| `type` | `VARCHAR(16)` | `NOT NULL` (`DIRECT` \| `GROUP`) |
| `name` | `VARCHAR(120)` | `NULL` với `DIRECT`, bắt buộc với `GROUP` |
| `avatar_url` | `TEXT` | `NULL` |
| `direct_pair_key` | `VARCHAR(64)` | `UNIQUE NULL` (ví dụ `minUserId:maxUserId` để chống tạo trùng 2 hội thoại 1–1) |
| `created_by` | `BIGINT` | `NOT NULL REFERENCES users(id)` |
| `last_message_id` | `BIGINT` | `NULL` (cập nhật khi có tin nhắn mới hợp lệ) |
| `metadata` | `JSONB` | `NOT NULL DEFAULT '{}'::jsonb` |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` |

#### `conversation_members` (`ConversationMember`)
| Cột | Kiểu (PostgreSQL) | Ràng buộc / Ghi chú |
|---|---|---|
| `conversation_id` | `BIGINT` | `NOT NULL REFERENCES conversations(id)` |
| `user_id` | `BIGINT` | `NOT NULL REFERENCES users(id)` |
| `role` | `VARCHAR(16)` | `NOT NULL DEFAULT 'MEMBER'` (`OWNER` \| `ADMIN` \| `MEMBER`) |
| `status` | `VARCHAR(16)` | `NOT NULL DEFAULT 'ACTIVE'` (`ACTIVE` \| `LEFT` \| `REMOVED`) |
| `is_pinned` | `BOOLEAN` | `NOT NULL DEFAULT FALSE` |
| `pinned_at` | `TIMESTAMPTZ` | `NULL` |
| `last_read_message_id` | `BIGINT` | `NULL` |
| `joined_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` |
| `left_at` | `TIMESTAMPTZ` | `NULL` |
| — | — | `PRIMARY KEY (conversation_id, user_id)` |

#### `messages` (`Message`)
| Cột | Kiểu (PostgreSQL) | Ràng buộc / Ghi chú |
|---|---|---|
| `id` | `BIGSERIAL` | `PRIMARY KEY` |
| `client_message_id` | `UUID` | `NOT NULL` |
| `conversation_id` | `BIGINT` | `NOT NULL REFERENCES conversations(id)` |
| `sender_id` | `BIGINT` | `NOT NULL REFERENCES users(id)` |
| `type` | `VARCHAR(24)` | `NOT NULL` (`TEXT` \| `IMAGE` \| `VIDEO` \| `AUDIO` \| `FILE` \| `VOICE` \| `STICKER` \| `LOCATION` \| `SYSTEM`) |
| `content` | `TEXT` | `NULL` (nội dung text hoặc caption) |
| `media_ref` | `BIGINT` | `NULL` (tham chiếu `media_objects(id)` do MEDIA quản lý) |
| `metadata` | `JSONB` | `NOT NULL DEFAULT '{}'::jsonb` (tọa độ vị trí, mã sticker, kích thước ảnh, thời lượng voice…) |
| `reply_to_id` | `BIGINT` | `NULL REFERENCES messages(id)` |
| `forwarded_from_id` | `BIGINT` | `NULL REFERENCES messages(id)` |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` (server timestamp) |
| `edited_at` | `TIMESTAMPTZ` | `NULL` |
| `deleted_at` | `TIMESTAMPTZ` | `NULL` (tombstone khi thu hồi/xóa) |
| — | — | `UNIQUE (sender_id, client_message_id)` (bắt buộc để chống trùng khi reconnect) |

#### `message_receipts` (`MessageReceipt`)
| Cột | Kiểu (PostgreSQL) | Ràng buộc / Ghi chú |
|---|---|---|
| `message_id` | `BIGINT` | `NOT NULL REFERENCES messages(id)` |
| `recipient_id` | `BIGINT` | `NOT NULL REFERENCES users(id)` |
| `delivered_at` | `TIMESTAMPTZ` | `NULL` |
| `read_at` | `TIMESTAMPTZ` | `NULL` |
| — | — | `PRIMARY KEY (message_id, recipient_id)` |

> **Quy tắc chuyển trạng thái một chiều:** `ACCEPTED` (đã lưu ở server và trả `message.ack`) → `DELIVERED` (`delivered_at != null`) → `READ` (`read_at != null`). Không bao giờ lùi trạng thái từ `READ` về `DELIVERED`.

#### `message_reactions` (`Reaction`) & `pinned_messages` (mở rộng P1)
- `message_reactions`: `(message_id, user_id, emoji, created_at)`, `PRIMARY KEY (message_id, user_id, emoji)`.
- `pinned_messages`: `(conversation_id, message_id, pinned_by, pinned_at)`, `PRIMARY KEY (conversation_id, message_id)`.

### 2.2. Thực thể liên module (AUTH proposal v0.2 — chờ AUTH/CHAT/MEDIA review)
- **AUTH (Đinh Công Huy) — `User`:** `id`, normalized unique `email`, unique lowercase `username`, `displayName`, server-only `passwordHash`, nullable E.164 `normalizedPhone`, nullable provider-owned `phoneVerifiedAt`, `phoneDiscoverable`, `avatarUrl`, `bio`, `privacySettings`, `status`, `createdAt`, `updatedAt`. Never return `passwordHash`; only return a phone number on `/users/me`, and never expose it from general search. A client cannot set verification metadata.
- **AUTH — `Session`:** UUID `id`, `userId`, server-only SHA-256 `refreshTokenHash`, `createdAt`, `accessTokenExpiresAt`, `refreshTokenExpiresAt`, nullable `rotatedAt`, `lastUsedAt`, `revokedAt` and `revokedReason`, `deviceName`, `clientPlatform`. Clear the refresh hash on revoke. Keep one active refresh token per session and rotate it atomically on refresh.
- **AUTH — `FriendRequest` / `ContactRelation`:** `FriendRequest` has string API `id`, sender/recipient public profiles, status (`PENDING`, `ACCEPTED`, `REJECTED`, `CANCELED`), creation time and nullable response time. Accepted requests also create a canonical ordered user-pair row in `friend_relationships`. `UserBlock` remains planned and is not part of V003.
- **MEDIA (Nguyễn Quang Huy):** `MediaObject` (`id`, `ownerId`, `conversationId`, `mimeType`, `byteSize`, `storageKey`, `uploadState`), `CallSession`, `DeviceToken` / `NotificationPreference`.

---

## 3. REST API Contract

### 3.1. Hệ thống
- `GET /health` → `200 OK`:
  ```json
  {
    "status": "UP",
    "service": "android-chat-backend",
    "timestamp": "2026-11-12T13:00:00Z"
  }
  ```

### 3.2. Conversation & Chat (Owner: Xuân Hoàng — CHAT)

| Method & Path | Mục đích | Quyền / Ghi chú |
|---|---|---|
| `GET /conversations?cursor=...&limit=30` | Lấy danh sách hội thoại của user hiện tại | Chỉ trả hội thoại có `status = ACTIVE`, sắp xếp theo `is_pinned DESC, updated_at DESC` |
| `POST /conversations/direct` | Tạo hoặc lấy lại hội thoại 1–1 với `targetUserId` | Kiểm tra user tồn tại và không bị block giữa 2 phía |
| `POST /conversations/group` | Tạo nhóm mới (`name`, `memberIds[]`) | Người tạo là `OWNER`; nhóm khởi tạo tối thiểu 3 thành viên (tính cả creator) |
| `GET /conversations/{id}/members` | Danh sách thành viên nhóm | Chỉ thành viên `ACTIVE` mới xem được |
| `POST /conversations/{id}/members` | Thêm thành viên vào nhóm (`userIds[]`) | Chỉ `OWNER` hoặc `ADMIN` |
| `PATCH /conversations/{id}/members/{userId}` | Đổi vai trò (`ADMIN` / `MEMBER`) | Chỉ `OWNER` |
| `DELETE /conversations/{id}/members/{userId}` | Xóa thành viên hoặc tự rời nhóm | Thành viên tự xóa chính mình; `OWNER`/`ADMIN` xóa người khác theo phân cấp |
| `PATCH /conversations/{id}/pin` | Ghim / bỏ ghim hội thoại cho user hiện tại | Body `{ "pinned": true }` |
| `GET /conversations/{id}/messages?cursor=...&limit=30` | Lấy lịch sử tin nhắn theo cursor | Chỉ thành viên đang được phép truy cập |
| `GET /messages/search?conversationId=...&q=...&cursor=...&limit=20` | Tìm lịch sử tin nhắn | Chỉ tìm trong các hội thoại user có quyền truy cập |
| `PATCH /messages/{id}` | Sửa nội dung tin nhắn `TEXT` | Chỉ `sender_id` và tin chưa bị thu hồi; cập nhật `edited_at` |
| `POST /messages/{id}/recall` | Thu hồi tin nhắn trên mọi thiết bị | Chỉ `sender_id` (hoặc `OWNER`/`ADMIN` theo rule nhóm); đặt `deleted_at` |
| `POST /conversations/{id}/pinned-messages/{messageId}` | Ghim tin nhắn trong hội thoại | Thành viên có quyền trong hội thoại |
| `DELETE /conversations/{id}/pinned-messages/{messageId}` | Bỏ ghim tin nhắn | Thành viên có quyền trong hội thoại |

#### Ví dụ `GET /conversations` response item
```json
{
  "id": 101,
  "type": "DIRECT",
  "name": "Nguyễn Quang Huy",
  "avatarUrl": null,
  "isPinned": false,
  "unreadCount": 2,
  "lastMessage": {
    "id": 5001,
    "clientMessageId": "550e8400-e29b-41d4-a716-446655440000",
    "conversationId": 101,
    "senderId": 2,
    "type": "TEXT",
    "content": "Chiều nay họp API contract nhé",
    "createdAt": "2026-11-12T12:55:00Z",
    "editedAt": null,
    "deletedAt": null
  },
  "updatedAt": "2026-11-12T12:55:00Z"
}
```

### 3.3. AUTH REST API (proposal v0.2 — chờ review của CHAT & MEDIA)

All times are UTC ISO-8601. Private routes require a valid access JWT and an active server-side session. The JWT contract is `iss = JWT_ISSUER`, `aud = JWT_AUDIENCE`, numeric `sub = userId`, UUID `sid = sessionId`, `iat`, and `exp`. Access tokens expire after 15 minutes; opaque refresh tokens expire after 30 days, are returned only at login/register/refresh, are stored as SHA-256 hashes on the server, and rotate on every refresh. Reject an old, expired, revoked, or already-rotated refresh token with the common `UNAUTHORIZED` error. The server checks `sid` against the active `sessions` row for REST and WebSocket authorization, so logout revokes outstanding access tokens immediately.

| Method & Path | Request / response | Access and behavior |
|---|---|---|
| `POST /auth/register` | `{ "email", "password", "displayName", "username?", "deviceName?", "clientPlatform?" }` → `AuthTokenResponse` | Public. Normalize email/username to lowercase; require valid email, username `[a-z0-9_]{3,24}`, display name 1–80 chars, password 10–72 UTF-8 bytes. Hash password with BCrypt cost 12. Duplicate email/username → `409 CONFLICT`. |
| `POST /auth/login` | `{ "email", "password", "deviceName?", "clientPlatform?" }` → `AuthTokenResponse` | Public. Return the same `401 UNAUTHORIZED` for an unknown email and wrong password. Never log credentials. |
| `POST /auth/refresh` | `{ "refreshToken" }` → `AuthTokenResponse` | Public. Atomically rotate a single-use refresh token and issue a new 15-minute access token for the same session. |
| `POST /auth/logout` | Bearer access JWT + `{ "refreshToken" }` → `{ "revoked": true/false }` | Authenticated; refresh token must belong to the caller's JWT `sid` and `sub`. Revoke the session and clear its stored refresh-token hash. |
| `GET /users/me` | → `PublicUser` | Authenticated; returns the caller's email and phone along with public profile fields. |
| `PATCH /users/me` | `{ "displayName?", "bio?" }` → `PublicUser` | Authenticated. At least one field is required; display name 1–80 chars, bio up to 160 chars. Send `bio: ""` to clear it. |
| `GET /users/search?q=...&cursor=...&limit=30` | → `CursorPage<PublicUser>` | Authenticated. Search display name/username only; query 2–80 chars; limit 1–100; excludes caller. Cursor is opaque URL-safe Base64 of the last returned numeric id. No email or phone in results. |
| `GET /users/by-phone?phone=+...` | → `PublicUser` | Authenticated. Normalize visual spaces/parentheses/dashes and require E.164. Return the same `404 NOT_FOUND` for an absent or non-discoverable account. |

#### Phone discovery, friends and blocks (AUTH routes)

These routes are authenticated and always derive the acting user from the validated JWT `sub`/`sid`; caller-supplied owner IDs are not accepted. Production SMS delivery is not configured. A test/development-only OTP adapter is available only when `APP_ENV=dev|test` and `PHONE_VERIFICATION_DEV_ENABLED=true`; it returns a development code in that mode only, expires after five minutes, allows five attempts, and limits requests to three per user per 15 minutes. Production remains unavailable until an SMS provider is configured, and the dev code must never be enabled in production. Phone lookup is limited to 60 requests per authenticated user per minute and returns the same `404 NOT_FOUND` for absent and non-discoverable accounts. Phone numbers never appear in search, friend-request, friends or block-list responses. If either party has blocked the other, phone lookup, user search and friends-list responses hide that pair. Creating a block cancels pending friend requests in either direction; an already accepted friendship remains stored but hidden while the block is active. Only the user who created a block can remove that row.

| Method & Path | Request / response | Access and behavior |
|---|---|---|
| `GET /users/me/phone-discovery` | → `{ "phoneVerified": boolean, "discoverable": boolean }` | Authenticated; returns only the caller's verification state and discovery preference. |
| `POST /users/me/phone-verification` | `{ "phone": "+..." }` → `{ "verificationSent": true, "developmentCode"?: "000000" }` | Authenticated; development code appears only in explicit dev/test mode. Production returns `503 PHONE_VERIFICATION_UNAVAILABLE` until an SMS provider is configured. |
| `POST /users/me/phone-verification/verify` | `{ "phone": "+...", "code": "000000" }` → phone-discovery settings | Authenticated; successful verification stores the normalized unique phone, marks it verified, and leaves discovery OFF. |
| `PATCH /users/me/phone-discovery` | `{ "discoverable": boolean }` → same settings object | Authenticated; only the caller's preference changes. Enabling requires `normalizedPhone` and non-null `phoneVerifiedAt`; otherwise return `409 CONFLICT`. Disabling is always allowed. |
| `POST /friend-requests` | `{ "targetUserId": number }` → `FriendRequest` (`201`) | Authenticated. Reject self-target, missing users, existing friendship, or any pending request for the same unordered pair. A pending reverse-direction request must be accepted by its recipient instead. |
| `GET /friend-requests?direction=incoming\|outgoing` | → `{ "items": [FriendRequest] }` | Authenticated; lists requests addressed to or created by the caller. The nested profiles use `PublicUser` without email or phone. |
| `POST /friend-requests/{id}/accept` | → updated `FriendRequest` | Authenticated recipient only. In one transaction, mark the request accepted and persist the canonical friendship. Wrong owner, unknown ID, or non-pending request returns `404 NOT_FOUND`. |
| `POST /friend-requests/{id}/reject` | → updated `FriendRequest` | Authenticated recipient only; sets `REJECTED` and `respondedAt`. |
| `DELETE /friend-requests/{id}` | → `204 No Content` | Authenticated sender only; cancels a pending request (`CANCELED`). |
| `GET /friends` | → `{ "items": [PublicUser] }` | Authenticated; returns accepted friends only, without email or phone. |
| `GET /users/blocked` | → `{ "items": [PublicUser] }` | Authenticated; lists only users blocked by the caller, without email or phone. |
| `POST /users/{targetUserId}/block` | → `204 No Content` | Authenticated; creates an idempotent caller-owned block. Reject self-block and missing users. Cancels pending friend requests for the pair. |
| `DELETE /users/{targetUserId}/block` | → `204 No Content` | Authenticated; removes only the caller's block. A missing block is idempotent; a missing user returns `404`. |

`FriendRequest` is `{ "id": string, "sender": PublicUser, "recipient": PublicUser, "status": "PENDING" | "ACCEPTED" | "REJECTED" | "CANCELED", "createdAt": ISO-8601, "respondedAt": ISO-8601 | null }`. Public request IDs are decimal strings so clients do not lose 64-bit precision. Invalid bodies/directions return `400 VALIDATION_ERROR`; duplicate or already-friends requests return `409 CONFLICT`; a request between blocked users returns `403 BLOCKED`. Request ownership is enforced in SQL predicates; friend acceptance stores both state changes atomically. `V003__auth_phone_discovery_and_friends.sql` and `V004__auth_user_blocks.sql` follow V001/V002 without editing earlier migrations. CHAT checks active blocks before direct conversation creation, forwarding, and WebSocket message persistence; group messages remain allowed.

`AuthTokenResponse` contains `user`, `sessionId`, `accessToken`, `accessTokenExpiresAt`, `refreshToken`, `refreshTokenExpiresAt`, and `tokenType: "Bearer"`. Passwords, access tokens and refresh tokens are never persisted in Android preferences as plaintext. Validation errors use `400 VALIDATION_ERROR`; duplicate accounts use `409 CONFLICT`; unavailable PostgreSQL uses `503 SERVICE_UNAVAILABLE`.

#### Android session provider shared with CHAT and MEDIA

AUTH owns `AuthTokenProvider` in `android-app/.../feature/auth/session/`. The shared interface exposes `suspend fun accessToken(): String?` and `suspend fun refreshAfterUnauthorized(): String?`; AUTH's implementation serializes refresh requests, rotates/persists tokens, and clears the local session if refresh is rejected. Store the access token, refresh token and expiry metadata in AUTH-owned `AuthSessionStore`, encrypted with an Android Keystore AES-GCM key; never use `local.properties` or ordinary preferences for token plaintext.

HTTP clients for CHAT/MEDIA obtain `accessToken()` for `Authorization: Bearer <accessToken>`. On `401`, call `refreshAfterUnauthorized()` once and retry only when the request is safe/idempotent or carries the endpoint's idempotency key; do not blindly replay a non-idempotent mutation. WebSocket `/ws/chat` obtains the same token before handshake; on `401`, refresh and reconnect once. Other modules depend on the interface, not AUTH's storage implementation. MainActivity/network-root wiring remains a shared integration point for review.

#### OTP dev/test decision

This auth-foundation slice does not implement OTP (the plan schedules provider request/verification for D09). The provider remains unselected. Unit/integration tests inject an in-memory fake delivery adapter and inspect its test-only code; no fixed OTP, production bypass, or OTP in logs/API responses. Android development uses the selected provider's official sandbox/test numbers once the group chooses a provider. Production must fail closed when no real provider is configured; no developer OTP fallback is permitted.

- **MEDIA (Nguyễn Quang Huy):** `POST /media/upload`, `GET /media/{id}`, `GET /media/{id}/download`, `POST /devices/push-token`.

---

## 4. WebSocket Realtime Contract (`/ws/chat`)

### 4.1. Kết nối & Xác thực
- **Endpoint:** `GET /ws/chat` (nâng cấp HTTP → WebSocket).
- **Xác thực:** Header `Authorization: Bearer <accessToken>` khi bắt tay WebSocket. Nếu thiếu token, token hết hạn hoặc bị thu hồi → từ chối nâng cấp (`401 Unauthorized`) hoặc đóng socket với mã `1008` (Policy Violation).
- **Keep-alive:** WebSocket Ping/Pong mỗi ~20–30 giây để phát hiện rớt mạng và cập nhật `presence`.

### 4.2. Khung gói tin chuẩn (Envelope)
Mọi frame JSON gửi hai chiều đều dùng chung vỏ bọc:
```json
{
  "type": "event.name",
  "requestId": "req-uuid-optional",
  "timestamp": "2026-11-12T13:00:00Z",
  "payload": {}
}
```

### 4.3. Đặc tả 6 sự kiện WebSocket cốt lõi

#### 1) `message.send` (Client → Server)
Gửi một tin nhắn mới tới hội thoại. Server xác thực membership, kiểm tra block (với `DIRECT`), kiểm tra `mediaRef` (nếu có) thuộc đúng hội thoại/chủ sở hữu, rồi lưu DB theo `(senderId, clientMessageId)`.
```json
{
  "type": "message.send",
  "requestId": "req-001",
  "timestamp": "2026-11-12T13:00:00Z",
  "payload": {
    "clientMessageId": "550e8400-e29b-41d4-a716-446655440000",
    "conversationId": 101,
    "type": "TEXT",
    "content": "Xin chào mọi người",
    "mediaRef": null,
    "replyToId": null,
    "metadata": {}
  }
}
```

#### 2) `message.ack` (Server → Sender)
Phản hồi xác nhận server đã tiếp nhận và lưu thành công (hoặc phát hiện trùng `clientMessageId` khi client retry sau reconnect).
```json
{
  "type": "message.ack",
  "requestId": "req-001",
  "timestamp": "2026-11-12T13:00:00Z",
  "payload": {
    "clientMessageId": "550e8400-e29b-41d4-a716-446655440000",
    "conversationId": 101,
    "messageId": 5002,
    "status": "ACCEPTED",
    "serverCreatedAt": "2026-11-12T13:00:00Z"
  }
}
```
- `status`: `"ACCEPTED"` (tạo mới thành công) hoặc `"DUPLICATE"` (đã tồn tại theo `(senderId, clientMessageId)` — trả về cùng `messageId` và `serverCreatedAt` cũ, **không tạo bản ghi thứ 2**).

#### 3) `message.created` (Server → Active Conversation Members)
Phát realtime tới các thành viên đang kết nối của hội thoại (bao gồm các thiết bị khác của người gửi).
```json
{
  "type": "message.created",
  "requestId": null,
  "timestamp": "2026-11-12T13:00:00Z",
  "payload": {
    "id": 5002,
    "clientMessageId": "550e8400-e29b-41d4-a716-446655440000",
    "conversationId": 101,
    "senderId": 3,
    "type": "TEXT",
    "content": "Xin chào mọi người",
    "mediaRef": null,
    "replyToId": null,
    "metadata": {},
    "createdAt": "2026-11-12T13:00:00Z",
    "editedAt": null,
    "deletedAt": null
  }
}
```

#### 4) `typing` (Client → Server → Conversation Members)
- Client gửi tối đa 1 event mỗi 2–3 giây khi người dùng đang gõ; gửi `isTyping: false` khi xóa trắng/gửi xong/rời màn hình.
- Server kiểm tra membership và broadcast kèm `userId` lấy từ JWT; trạng thái typing tự hết hạn sau **5 giây** nếu không nhận thêm `isTyping: true`.
```json
{
  "type": "typing",
  "requestId": null,
  "timestamp": "2026-11-12T13:00:05Z",
  "payload": {
    "conversationId": 101,
    "userId": 3,
    "isTyping": true,
    "expiresInMs": 5000
  }
}
```

#### 5) `presence` (Server → Subscribers / Client Heartbeat)
- Client định kỳ gửi ping hoặc server dùng WebSocket heartbeat để phát hiện mất kết nối (timeout ~45–60s chuyển `OFFLINE`, tránh treo `ONLINE` vĩnh viễn khi rớt mạng).
```json
{
  "type": "presence",
  "requestId": null,
  "timestamp": "2026-11-12T13:00:10Z",
  "payload": {
    "userId": 2,
    "status": "ONLINE",
    "lastSeenAt": "2026-11-12T13:00:10Z"
  }
}
```
- `status`: `"ONLINE"` \| `"OFFLINE"` (tôn trọng cài đặt quyền riêng tư từ module AUTH nếu user tắt hiển thị `lastSeenAt`).

#### 6) `receipt` (Client → Server → Conversation Members)
Cập nhật trạng thái đã nhận (`DELIVERED`) hoặc đã đọc (`READ`). Server đảm bảo chuyển trạng thái **một chiều** và không cho phép báo receipt cho hội thoại user không phải thành viên.
```json
{
  "type": "receipt",
  "requestId": "req-002",
  "timestamp": "2026-11-12T13:00:12Z",
  "payload": {
    "conversationId": 101,
    "messageId": 5002,
    "userId": 2,
    "status": "READ",
    "at": "2026-11-12T13:00:12Z"
  }
}
```

### 4.4. Sự kiện lỗi & vòng đời mở rộng
- `error` (Server → Client): trả về khi frame không hợp lệ hoặc không đủ quyền:
  ```json
  {
    "type": "error",
    "requestId": "req-001",
    "timestamp": "2026-11-12T13:00:00Z",
    "payload": {
      "code": "FORBIDDEN",
      "message": "You are not allowed to send messages to this conversation"
    }
  }
  ```
- Các sự kiện mở rộng đã đặt tên thống nhất theo kế hoạch để triển khai ở Sprint D–E:
  - CHAT: `message.updated`, `message.recalled`, `message.reaction`
  - MEDIA (signaling cuộc gọi): `call.invite`, `call.answer`, `call.ice-candidate`, `call.end`

---

## 5. Chiến lược đồng bộ khi mất mạng & Reconnect
1. Khi gửi tin lúc offline/mạng yếu: client lưu tin tạm vào Room với `clientMessageId` và trạng thái `SENDING` / `PENDING`.
2. Khi kết nối WebSocket lại: client gửi lại các tin chưa nhận `message.ack` giữ nguyên `clientMessageId`; server trả `message.ack` (`ACCEPTED` hoặc `DUPLICATE`).
3. Đồng thời client gọi `GET /conversations/{id}/messages?cursor=...` để kéo bù các tin nhắn bị lỡ trong khoảng thời gian mất kết nối và hợp nhất theo `id` / `clientMessageId`.


### Conversation summary title — DEV-04

Trong API conversation summary, `name` của DIRECT được resolve từ `display_name` của peer ACTIVE theo viewer đang đăng nhập và active membership. GROUP tiếp tục trả tên nhóm. Không đổi schema lưu trữ: `conversations.name` của DIRECT vẫn có thể NULL. Khi peer không còn ACTIVE/không tồn tại, API `name` NULL và client dùng fallback cũ `Chat #id`. Không thêm trường bắt buộc hoặc đổi kiểu DTO; việc resolve chỉ áp dụng trên các conversation viewer có quyền liệt kê.


### Android Login/Register UX (16/11/2026)

Backend POST /auth/register giữ nguyên response để tương thích. Android đăng ký không cài session vào AUTH store và không phát authenticated state: revoke riêng session response theo best effort, hiện thành công, chuyển về Login, prefill email và xóa password. Chỉ thao tác Sign in tường minh mới gọi login và lưu session. Nếu cleanup logout mất mạng sau khi account đã tạo, client vẫn không lưu credentials đăng ký; không báo thất bại đăng ký để tránh duplicate retry. Server session chưa revoke khi đó vẫn chịu expiry/server policy; không thêm bypass hoặc endpoint mới.


## UI-04 — Additive friendship removal and search integration

`DELETE /friends/{targetUserId}` requires an active authenticated session. Actor is taken only from JWT; a positive peer ID distinct from actor is required. Removes only the canonical actor-peer row in friend_relationships atomically. Returns 204 on removal, 400 for invalid/self target, 401 without valid auth, 404 when this actor-peer relationship does not exist. It cannot delete a pair belonging to two other users. No block is added and no conversation, messages or media are deleted. The other side sees removal on next GET /friends (Android refreshes on entry/resume).

Existing `/users/search` remains public name/username search with active/block filters and literal wildcard escaping. Unified Android search routes valid normalized phone queries through existing `/users/by-phone`, preserving verified/discoverable/block/rate-limit rules and public DTO redaction. No schema change or new search endpoint.


## UI-07 — Call history read API

Authenticated GET `/calls/history?limit=30&cursor=...&missed=false` returns participant-scoped `items`, `nextCursor`, `hasMore`, `missedSupported=false`. Limit1..100; cursor is opaque keyset over last-update timestamp/call ID. GET `/calls/history/{callId}` uses the same participant scope and returns404 outside that scope. Records expose callId/media/mode/state/direction/updatedAt and nullable displayName/username/avatarUrl only. Group metadata requires current active membership; inactive peer metadata is omitted. No phone/email/participant-list fields. The current state machine does not record MISSED or reliable duration/start timestamps: missed=true returns empty/unsupported; ENDED/DECLINED are never reclassified. Existing call signaling endpoints/schema are unchanged.

UI-07 scope note: these read endpoints do not persist existing WebSocket `call.signal` events. The current WS handler relays signals without recording call_sessions; integrating that write path remains OPEN and must not be claimed as call-history E2E.


### UI-11 call authorization clarification (2026-11-17)

Existing `call.signal` payload/event shape is unchanged. Sender must be an active member of an existing conversation. An explicit target must be another active member, never the sender; invalid/missing conversation membership returns `FORBIDDEN`. Direct conversation signals between blocked peers return `BLOCKED`; existing group conversation policy is preserved. Android uses `callId` as the call frame `requestId` to correlate signaling rejection with the active call. ACCEPT/ANSWER acknowledge negotiation, not WebRTC media connectivity.

Existing REST direct call invite and accepted answer also consult the shared direct block policy and reject blocked interaction with HTTP403. End/decline cleanup remains available. No call-session schema/history deletion or new endpoint is introduced. Android Contacts continues to use existing direct authorization context plus WebSocket/WebRTC flow; legacy REST call registry and WebSocket call signaling remain separate lifecycle paths, so relayed WebSocket signals must not be described as persisted REST call-session history.


## UI-14 additive personal information contract

Authenticated `GET /users/me/personal-information`, `PATCH /users/me/personal-information`, and `GET /users/{userId}/personal-information` return seven named objects: `livingPlace`, `hometown`, `birthDate`, `relationshipStatus`, `gender`, `workplace`, `occupation`. Each object contains nullable `value` and `visibility` (`PUBLIC`, `FRIENDS`, `ONLY_ME`, default `ONLY_ME`). PATCH replaces the entire seven-field form atomically. Missing fields reset to empty/private. An empty value clears a field. Dates use ISO YYYY-MM-DD, 1900 through today; relationship values are SINGLE/IN_RELATIONSHIP/MARRIED/OTHER, gender MALE/FEMALE/OTHER, or null. Text is trimmed and limited to 160 printable characters.

Owner identity comes exclusively from validated JWT/session. Hidden field values are null, and hidden visibility is reset to ONLY_ME. Pending invitations do not grant FRIENDS access. Current block rules deny the non-owner request. Search/token/other existing PublicUser responses never include these fields. Responses use Cache-Control: no-store. Existing profile PATCH remains unchanged. V007 adds users.personal_information JSONB; apply V007 before deploying the new backend. Production deployment requires a separately approved backup/migration rollout.


## UI-15 read-only peer profile

`GET /users/{userId}/profile` requires an active authenticated session. Response is `{user: PublicUser, personalInformation: PersonalInformation}`; identity does not include email/normalizedPhone. Uses the UI-14 field-level authorization and current block/friendship policies. Inactive/missing or blocked targets are unavailable. `Cache-Control: no-store`. No mutation endpoint or schema change is introduced; existing contracts remain unchanged.


## UI17 — profile fields, avatar history and communication privacy (2026-11-22)

All new endpoints below require the existing JWT **and active session**. Profile/privacy/history responses are account scoped. Old full personal-information PATCH remains for compatibility; the Android editor uses `PATCH /users/me/personal-information/{field}` with `{value,visibility}` and atomically updates only that JSON field. Fields: livingPlace, hometown, birthDate (ISO local date), relationshipStatus, gender, workplace, occupation. Visibility: PUBLIC / FRIENDS / ONLY_ME; unset defaults ONLY_ME. Null value removes that field after Save.

- `GET /users/me/privacy`: readReceipts (boolean), messages (FRIENDS/EVERYONE), calls (FRIENDS/CONTACTS/EVERYONE), qrRequests/commonGroupRequests/contactCardRequests (booleans).
- `PATCH /users/me/privacy`: merge only provided non-null supported preferences; invalid enum/body => 400. Defaults retain existing behavior: receipts ON, messages/calls EVERYONE, sources ON.
- `GET /users/me/blocks/{messages|calls}`: `{items:[public user...]}` owned channel list.
- `POST|DELETE /users/{targetUserId}/block/{messages|calls}`: 204; changes only selected channel. Legacy global block sets both flags. Existing global rows migrate to both true. A call-only block preserves friends/search/profile/messaging; message blocks retain the previous profile/discovery protections. Generic `/users/blocked` represents message blocks; call blocks use the typed list.
- `GET /users/me/avatar-history`: `{items:[avatar URL...]}`, newest first, maximum 50; no other-user history route. POST avatar records successful official uploads atomically with profile update. PATCH me avatarUrl may select only an owner-uploaded existing file or owner history URL. A failed upload/profile write cleans up its new file.
- `POST /users/resolve-profile`: `{payload:"androidchat://profile/<positive user ID>"}` resolves active, unblocked profile; returns `{user,source,discoveryToken}`. QR contains only stable ID, never session credentials. Null proof means profile may be viewed but this source cannot issue a friend request. Receiver must explicitly request friendship.
- `POST /users/me/contact-card`: creates an owner-signed, expiring contact-card payload. Resolver verifies card signature/audience/expiry. This is separate from the public QR payload.
- `GET /users/{targetUserId}/common-group-proof`: verifies current active common-group membership and source preference; returns verified discovery result.
- Search/by-phone public-user DTOs add optional `discoveryToken`; friend-request POST accepts optional `source` and `discoveryToken`. Server-issued proof binds viewer, target, source and expiry; current source rules are rechecked when creating a request. A self-declared source is insufficient. Legacy no-proof requests work only while all new source switches remain enabled. Existing pending requests are not silently deleted when a source preference changes.

Messages: current recipient policy and message blocks apply to direct creation, new WS sends in existing direct conversations and forwards. Existing history is retained. Group message authorization is unchanged.

Read receipts: save internal READ/unread markers normally, but suppress peer disclosure when the reader turns receipts off. Evaluate the **saved** status, including DELIVERED replays after a stored READ. Sender history derives public READ only from recipients currently sharing receipts; internal markers remain intact.

Calls: current callee policy is checked for REST invite/accept and direct WS negotiation. CONTACTS means friendship or a prior valid, nondeleted direct message **sent by the callee** to the caller. Caller spam does not create this permission. A group-call API cannot use a DIRECT conversation to bypass policy.

The shipped Android client is WS-first: valid DIRECT INVITE with a UUID call ID and AUDIO/VIDEO initializes a durable call session, then caller/callee roles, conversation binding and current policy authorize OFFER/ACCEPT/ANSWER/ICE_CANDIDATE. ACCEPT/DECLINE/END update durable state. Cleanup signals carry no arbitrary SDP payload. Ended/forged/unbound sessions cannot negotiate. REST-created calls use the same durable state; registry reads PostgreSQL instead of stale cached state. The existing `group-<conversation ID>` mesh signaling contract remains limited to real GROUP conversations and active members. Actual audio/video quality is a separate real-device QA gate.


## UI19 — Current-password verification (implemented)

`POST /auth/verify-password` requires the existing Bearer JWT and an active server-managed session. JSON body: `{"password":"<current account password>"}`. Identity comes only from JWT; no target user/email parameter. Uses the existing BCrypt hash/encoder and does not create a login session, modify password policy, profile or conversation data.

- 200: `{"verified":true}` or `{"verified":false}`. Wrong password is false (not a session-expiry 401). `Cache-Control: no-store`.
- 401: no valid active JWT/session. 400: malformed request. 429: more than five checks per owner within five minutes (in-process limiter; resets on server restart).
- Clients must keep password ephemeral and never log/store it. Production uses the existing HTTPS transport policy.
- Android consumes this for enabling device-local hidden conversation. OFF requires no password. This is a local display preference, not server-side access control or encryption.

## Friend request realtime and offline push

After a successful create, accept, reject or cancel transaction, `/ws/chat` broadcasts
`friend_request.created` (PENDING) or `friend_request.updated` (ACCEPTED, REJECTED,
CANCELED) to both participants, including the actor for multi-device synchronization.
Payload: `{requestId: string, senderId: Long, recipientId: Long, actorUserId: Long,
status: string, createdAt: ISO-8601, eventId: string}`. Event ID is
`friend-request:<requestId>:<status>` and carries no email/phone data. Existing REST
response bodies/status codes and ownership checks remain unchanged, including DELETE 204.

`ChatSessionRegistry.onOfflineBroadcast` dispatches these events through
`dispatchOfflinePushEvent` only for offline participants other than the actor.
FCM data contains `type`, `requestId`, `status`, `eventId`, `recipientUserId`.
Android deduplicates notifications across WS/FCM, verifies the active account, and opens
FRIEND_REQUESTS on tap. It reloads connections at session readiness, on each event and
on reconnect. Pending incoming count feeds the contacts tab, plus button and requests
menu badge. Both request lists render server `createdAt` as relative VI/EN time;
invalid timestamps are omitted and future clock skew displays Just now.

UI reference: NOT VERIFIED for MainTabScaffold, MainSearchTopBar and FriendRequestRow;
only the requested Material 3 badges and timestamp text were added to existing layouts.

## Offline restore and notification display names

Android restores a cached authenticated user/session when validation or token refresh
cannot reach the server, provided the stored refresh session is neither expired nor
marked revoked. This grants local access to cached data only; protected server requests
still require valid JWT/session authorization. The local AuthResult marks `isOffline`;
background validation retries with delay capped at 30 seconds, refreshes GET /users/me
and the encrypted cached profile, then reconnects chat. A definitive 401 after authorized
refresh/retry, revoked refresh token or expired refresh session clears the session.
Late profile responses/cleanup cannot replace or delete a different local session.

The backend registry enriches `message.created` with optional `senderName` and call
lifecycle events with optional `callerName`, resolved from server AUTH profiles before
WebSocket and push callbacks. Lookup failure does not prevent event delivery. FCM forwards
these names and uses them as notification titles; message content remains omitted from
the push data. Android accepts these optional fields, including optional `conversationTitle`
for compatible message producers. Legacy events without names use current ViewModel/contact
state or a generic message/call label, rather than inventing a name from a numeric ID.

## Shared conversation wallpaper

Authenticated active members can read `GET /conversations/{id}/appearance` or update
`PATCH /conversations/{id}/appearance` with `{ "wallpaper": "pink" }`. Both return
`{ "conversationId": Long, "wallpaper": string, "revision": Long }`.
Allowed keys are `default`, `soft_blue`, `soft_green`, `warm`, `pink`; invalid IDs/body/keys
return 400, absent/non-member conversations return 404, missing JWT returns 401. Direct
updates apply the existing messages block policy. This operation changes the shared
conversation, not the viewer's local presentation settings.

PostgreSQL stores `wallpaper` and `appearanceRevision` in the existing
`conversations.metadata` JSONB column, preserving unrelated metadata. An atomic update
increments revision under the conversation row lock; no schema migration is needed.
Missing appearance metadata reads as `default`, revision 0. Each successful write emits
`conversation.appearance_changed` with the response payload to all active members,
including the actor's other sessions. No FCM notification is emitted for this event.
Clients ignore older revisions, fetch the authoritative value on entry/reconnect, and
only apply acknowledged updates or server events. Failed writes retain the old theme
and show a retry message. Legacy device-local wallpaper choices are not automatically
published to the server; choosing a wallpaper again sets the shared value explicitly.

Nickname/alias, mute and visibility remain device-local and account-scoped in
`DirectConversationPreferences`. Its writes publish an in-process StateFlow revision so
chat list and room title recompute immediately. Alias changes do not call the backend
and emit no WebSocket, FCM or success notification.

## Media presentation and friend presence (items 17–23)

- Clients may send `presence.sync` with the normal envelope (`type`, `requestId`, ISO `timestamp`, empty `payload`). The server emits `presence` snapshots with the same requestId for conversation peers and AUTH friends, filtering blocked peers. The server computes recipients; client-supplied peer IDs have no effect. Empty lastSeenAt denotes an unknown last-seen time. Friends also receive normal connect/disconnect broadcasts without needing a shared conversation.
- Android pauses its shared chat WebSocket when the activity stops, except for a retained ongoing call. Foreground resume reconnects using the existing current-token resolver. Logout clears reconnect state. Server presence remains based on registered sessions: another online device can keep the same account online.
- REST conversation `lastMessage` may include nullable `senderName`, resolved from AUTH. Existing message types, mediaRef and upload endpoints remain unchanged.
- IMAGE metadata may add `batchId` (UUID string) and `imageCount` (positive integer) to describe a single photo selection. Each image is still a separate normal IMAGE message. These fields are presentation hints, not authorization or an atomic album transaction. VIDEO metadata may add `durationMs` when locally available; missing duration is valid.
- `message.created` FCM data adds `messageType` and, for images, `imageCount`. Photo/video bodies describe the media and sender; FILE bodies preserve the filename. Android localizes image/video descriptions from these fields. Existing generic text push behavior and recipient/event deduplication are preserved. Media bytes and text-message content are not added to push data.
- Direct captures use the same authenticated upload/CHAT flow and existing MIME/10 MiB policy. No database migration is required for these additive metadata fields.

## Group experience fixes (December 2026)

- Android's shared CHAT HTTP client resolves `AuthTokenProvider.accessToken()` for every request. An HTTP 401 closes the response, calls `refreshAfterUnauthorized()`, and retries once. A second 401 or a transport error terminates the request. A caller-supplied old bearer token cannot override the configured provider. Call-session HTTP and media downloads follow the same single-401-retry policy. List/room reloads do not retain a bearer token field.
- `PATCH /conversations/{id}` accepts `{ "name": "New group name" }`. An active OWNER or ADMIN may rename a GROUP; names are trimmed and must contain 1–120 characters. Missing/invalid authentication returns 401; invalid ID/body/name or a direct conversation returns 400; insufficient membership/role returns 403; absent conversations return 404. Success returns the normal `ConversationSummaryDto`.
- `PATCH /conversations/{id}/members/{userId}` additionally accepts `role: "OWNER"` for an existing active member. Only the current OWNER may transfer ownership to another member; the former owner becomes ADMIN. PostgreSQL serializes role/member/name mutations with the conversation row lock.
- Group creation, member additions/removals/leaving, role changes/transfers and renaming persist a server-generated SYSTEM message and broadcast `message.created` to active members. Metadata contains `event: "group.<ACTION>"`, `textVi`, and `textEn`. Existing `group.members_changed` still reaches active and affected users; it additionally includes nullable `conversationName` for renames. Client-sent SYSTEM messages remain forbidden. The server persistence path supports the actor having just left the group.
- Message DTOs additionally return `readBy: [{ userId, readAt, displayName?, avatarUrl? }]`, defaulting to an empty list. PostgreSQL batches the receipt query, excludes the sender and readers who disable read receipts. Existing live receipt events retain userId/timestamp; Android merges them per reader and stores the list in local cache schema 4. Group sent messages expose a tappable reader-name summary and details.
- Actual group-call joins and departures persist SYSTEM entries (`call.group.JOINED`, `call.group.LEFT`) with bilingual text. Repeated join/leave requests do not generate another participation entry. End cards reuse `call.ended` metadata with `mode: "GROUP"` and the existing duration/outcome fields. Android resolves participant names from the member endpoint; phase labels and controls are localized, and elapsed time uses a monotonic clock anchored to connectedAt.

These fields require no new backend migration beyond the pending call-session/card migrations already documented. Group mutations and their chat-event insert currently use separate transactions; participation callbacks also follow session persistence. A server failure between these steps can omit the corresponding system entry. They do not provide a durable transactional outbox. Terminal call cards retain the existing durable retry flag. Source changes and static checks are recorded in `docs/qa/group_experience.md`; compilation, runtime and device behavior remain unverified.

## QR, profile audience and conversation alerts

Android adds CameraX 1.4.2 camera preview/analysis with the existing ZXing 3.5.3 decoder and system photo picker. Camera permission is requested only in the scanner; gallery scanning remains available if denied. Only a QR payload matching `androidchat://profile/<positive Long ID>` is submitted to the existing authenticated `POST /users/resolve-profile`; scanned arbitrary URLs are not opened. The backend remains responsible for active-user, block and discovery/privacy checks. Scanning does not automatically send a friend request. The QR UI exposes copy-link and share-image actions instead of a raw payload label. PNG sharing uses a read grant to a file in the dedicated FileProvider `qr_share/` cache path.

Personal information retains its existing `ONLY_ME` default and saved visibility. Each editor-list row displays its audience, and the editor explains that private fields remain hidden from others. No profile value or visibility is automatically published and no backend API/schema change is required.

Conversation notification settings remain device-local and account/conversation scoped. Both direct and group chats use the existing preference store: `muteUntil` controls messages; `callAlerts` controls incoming calls independently; `hidden` suppresses both. Group members may change their own notification settings without OWNER/ADMIN privileges. Foreground incoming snapshots and background/missed-call notifications honor the same call-alert predicate. Suppressed invitations do not navigate to the call screen or auto-decline the remote call. Locally accepted/ongoing and outgoing calls keep receiving state updates, and terminal events still clean up call state. New UI labels explain message-only mute and the separate incoming-call switch. Settings are not synchronized to other devices or the server by this change.

## Session/network recovery follow-up

No backend endpoint, payload, permission or schema changes. Android room entry starts cache/history loading without awaiting token refresh in the UI coroutine. The production CHAT client still resolves the current token and returns REST failures through Result. Other Main UI token reads handle refresh I/O failures with a localized retry hint; they do not clear the local session. Cancellation continues to cancel the action.

WebSocket reconnect retries transient token-provider failures and transport failures with capped exponential backoff (1 second up to 30 seconds), without an eight-attempt limit. An offline startup may register the socket URL and wait for a current token before opening its first socket. A null token means no valid session and stops reconnect; a second handshake 401 after refresh or policy close 1008 also stops. Background pause/logout cancel retry work; generation checks discard old token completions after pause, logout or a new connect. Recovery uses polling and may take up to the capped delay plus token/handshake latency after connectivity returns; no network callback is required.

Manual group-call recovery preserves the call ID, accepted media resources and RECONNECTING phase while GET /calls/{id} resolves. It rebuilds peers/negotiations and joins the same call only if local membership needs restoring. It does not leave the server call first. Nonterminal recovery failures remain ERROR with a retry action; only actual terminal snapshots/manual leave produce LEFT. Duplicate reconnect taps are ignored while recovery is pending, and stale completions cannot undo a manual leave.


### Group-call recovery signaling (2026-12-05)

`call.signal` additionally accepts `signalType: "RENEGOTIATE"` for an active GROUP call. Required fields: existing `conversationId`, `callId`, a joined `targetUserId` lower than the authenticated sender ID, and a nonblank UUID `negotiationId`; no SDP/candidate body. Both peers must be active joined participants and current conversation members. Existing authenticated session binding and call policy checks apply. DIRECT, terminal, self-targeted, wrong-direction, unjoined and invalid/missing-UUID requests are rejected through the existing signaling authorization error path.

The relay sets trusted `fromUserId`, preserves target/UUID and strips SDP. The lower-ID receiver replaces its peer connection and sends OFFER with the requested UUID. The requester rebuilds as answerer and accepts that recovery epoch, then normal ANSWER/ICE exchange continues. Lower-ID recovery may send a fresh OFFER directly. Duplicate requests are ignored within a bounded client cache. This is an additive signal value: compatible backend and both Android peers are needed; there is no old-client recovery guarantee or new REST/schema requirement. See `docs/qa/group_recovery_followup.md` for membership compensation and verification limits.
