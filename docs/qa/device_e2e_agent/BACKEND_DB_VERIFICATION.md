# Device→Backend/PostgreSQL verification

Ngày 16/11/2026. Thiết bị thật Samsung SM-A715F, Android11/API30. ADB reverse18080. Backend Ktor QA18080/PostgreSQL QA55484. Không sửa production code hoặc Git; không dùng emulator; không mic/camera/audio/call. Không thay DB/container nhóm. Tài khoản do Agent tạo là dữ liệu giả trong android_chat_qa.

Device-created user id8 có phone_verified_at và bio Synthetic-QA-bio. QA friendships cho id8=2;group id5 có3 members;direct id4 có3 messages;group id5 có1 message;direct reaction count1;QA A revoked sessions count1. SQL chỉ đọc các IDs mới do Agent tạo;logs/qa-db-check.txt.

PC peer B kết nối WS thật trước A gửi;nhận message.created,rồi gửi reply với ACK. logs/peer-result.json +06_two_way.png chứng minh hai phía. Nội dung tiếng Việt/emoji hiển thị trên UI. Không dùng Phase5 results thay device evidence. Group send DB persisted nhưng PC group receiver chưa được capture.

Synthetic files ở /sdcard/Download/AndroidChat_QA_20261116 không ghi đè file cũ. Chưa qua SAF selection nên không claim file upload/storage rows cho lượt device. Container nhóm không thay đổi.


## Phase6B

QA user11/12 vàconversations6/7/8 làfixture mới. logs/6b-db-assertions.txt:direct reply1,recall1,forward1,uniqueoffline1,paging60,hidden1;roleBADMIN,readdedCACTIVE,leftALEFT;freshuser12verified,friendrequestC→12REJECTED,longlength446. UI block/unblock cóPC403/200;discoverabilityPC200/404. GroupPCactualevent ở6b-group-peer.json. OTPuser11vẫnunverifiedsauexpiry/attemptlimit;serverstatuses400/429riêngkhôngcócode.

KtorQAđãdừngvàrestartcókiểmtraJava/portđểtesttransport;khôngrestartPostgreSQLhoặcthayDBnhóm.
