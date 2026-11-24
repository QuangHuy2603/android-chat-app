# Device test matrix

Ngày 16/11/2026. Thiết bị thật Samsung SM-A715F, Android11/API30. ADB reverse18080. Backend Ktor QA18080/PostgreSQL QA55484. Không sửa production code hoặc Git; không dùng emulator; không mic/camera/audio/call. Không thay DB/container nhóm. Tài khoản do Agent tạo là dữ liệu giả trong android_chat_qa.

Mỗi dòng là một scenario quan sát, không phải JUnit test. Preconditions/actions/expected-actual được ghi trong bảng; không tính API-only evidence thành UI pass.

|ID|Test|Preconditions|UI/ADB actions|Expected/Actual observed|Status|Evidence|
|---|---|---|---|---|---|---|
|A01|Device/preflight|device + reverse + health|ADB devices/model/API,reverse list,health|SM-A715F/API30;18080 mapping;DB UP|DEVICE_BACKEND_E2E_PASS|logs/qa-db-check.txt|
|A02|Signature/update|Installed app|pull installed APK,apksigner compare,install -r|Same SHA256 signer;Success;data retained|DEVICE_UI_VERIFIED_PASS|screenshots/01_login.png|
|A03|Launch|Updated APK|am start;fresh dump|Login visible;no existing personal session used|DEVICE_UI_VERIFIED_PASS|screenshots/01_login.png|
|B01|Empty email validation|Login blank|Tap submit|Vietnamese valid-email error|DEVICE_UI_VERIFIED_PASS|UI dump observed during run|
|B02|Registration|Synthetic new identity|Registration tab;4 fields;create;Samsung Pass Not now|Chat list;new user id8 in QA DB|DEVICE_BACKEND_E2E_PASS|screenshots/02_registered_chatlist.png|
|B03|Initial realtime|New registration|Observe chat list then cold reopen|Initially disconnected;connected after cold reopen|PARTIAL|screenshots/02_registered_chatlist.png|
|B04|Cold-start session|QA A signed in|force-stop only app;am start;fresh dump|Restored session;Chat #4;connected|DEVICE_UI_VERIFIED_PASS|screenshots/04_room.png|
|B05|Profile bio|QA A|Profile bio;Save changes|Synthetic-QA-bio persisted in QA DB|DEVICE_BACKEND_E2E_PASS|screenshots/12_profile_english.png|
|B06|Logout|Only generated QA A|Sign out;confirm|Login UI;QA A revoked session count1|DEVICE_BACKEND_E2E_PASS|logs/qa-db-check.txt|
|B07|Wrong password|Synthetic alternate account|Type wrong password;submit|Incorrect email/password error|DEVICE_UI_VERIFIED_PASS|Observed fresh qa_wrong hierarchy|
|B08|Correct login/account switch|Alternate QA account|Replace password;submit|Connected;empty list,no A rooms visible|DEVICE_BACKEND_E2E_PASS|screenshots/14_account_switch_empty.png|
|C01|Phone request/verify|Synthetic E.164;dev provider|Contacts;request;enter dev code;verify|Verified label;QA DB verified=true|DEVICE_BACKEND_E2E_PASS|screenshots/03_verified_friend.png|
|C02|Search username|PC synthetic peer|Enter exact peer username;Search|QA PC Peer result|DEVICE_UI_VERIFIED_PASS|Observed search hierarchy|
|C03|Friend accept|PC peer request to A|Contacts refresh;Accept|Friend row;QA DB relation persisted|DEVICE_BACKEND_E2E_PASS|screenshots/03_verified_friend.png|
|C04|Second friend accept|Third synthetic peer request|Accept on device|Two QA friends in DB|DEVICE_BACKEND_E2E_PASS|logs/qa-db-check.txt|
|D01|A sends to PC B|Direct created by PC B;B WS listening|Open room;type message;Send|PC receives message.created;DB row|DEVICE_BACKEND_E2E_PASS|logs/peer-result.json|
|D02|B replies to A|B live socket|PC sends Vietnamese+emoji;phone observes|Unicode reply visible below A message|DEVICE_BACKEND_E2E_PASS|screenshots/06_two_way.png|
|D03|Message ordering/history|Two persisted messages|Observe list;reopen room|A then B in time order|DEVICE_UI_VERIFIED_PASS|screenshots/06_two_way.png|
|D04|Reaction|Own QA message|Long-press;tap thumbs up|Thumbs up count1;DB reaction row|DEVICE_BACKEND_E2E_PASS|screenshots/07_edit_reaction.png|
|D05|Edit|Own message|Long-press;Edit;replace composer;Save|QA-edited-002;edited label|DEVICE_UI_VERIFIED_PASS|screenshots/07_edit_reaction.png|
|D06|Pin/unpin|Own message|Long-press;Pin;banner unpin|Pinned banner seen;unpin invoked,not separately captured|PARTIAL|Observed qa_pin hierarchy|
|D07|Offline/retry|USB reverse connection already open|Remove reverse;send;restore finally|Existing socket stayed live;sent;does not prove offline retry|PARTIAL|screenshots/10_offline.png|
|D08|Receipts on actual device|Direct room|Observe sent label;PC reply ACK|Sent shown;delivered/read device state not separately tested|PARTIAL|screenshots/06_two_way.png|
|E01|Group min-members validation|Only one QA friend selected|Group name;select1;Create|Stays form;selected1,min2 label|DEVICE_UI_VERIFIED_PASS|Observed qa_groupval hierarchy|
|E02|Create group|Two QA friends selected|Select second friend;Create|Group room;DB id5 has3 members|DEVICE_BACKEND_E2E_PASS|screenshots/11_created_group.png|
|E03|Group send|Group id5|Composer;Send QA-GROUP-DEVICE-001|DB group message count1;PC receive not captured|PARTIAL|logs/qa-db-check.txt|
|F01|Attachment chooser|Group room|Attach;Photo/video/files;Documents|Attachment category and system SAF open|DEVICE_UI_VERIFIED_PASS|Observed picker hierarchy|
|F02|SAF QA file selection|New QA PNG/TXT in dedicated Downloads folder|Search exact QA_ONLY_text;index only QA file;retry|No matching file in Recent;no personal file opened|BLOCKED|Private picker work not included in deliverables|
|G01|Rotation MainActivity/draft|Chat #4;unsent QA draft|Approved settings temporary landscape/portrait;finally restore|Chat #4,draft retained both;rotation1 then0|DEVICE_UI_VERIFIED_PASS|screenshots/08_landscape_draft.png;09_portrait_draft.png|
|G02|Background/foreground|QA profile|HOME;am start app|Current profile restored|DEVICE_UI_VERIFIED_PASS|Observed app hierarchy|
|H01|VI/EN switching|QA profile|Select English;observe;restore Vietnamese|English profile labels;VI restored|DEVICE_UI_VERIFIED_PASS|screenshots/13_profile_english.png|
|H02|Crash/ANR snapshot|Current app PID|PID-scoped recent logcat and meminfo|See scoped log;not exhaustive whole-session audit|PARTIAL|logs/crash-check.txt;memory-snapshot.txt|
|I01|Voice record/play|Separate audio approval required|Only attachment labels inspected|No microphone/audio activated|USER_MANUAL_REQUIRED|REMAINING_MANUAL_TESTS.md|
|I02|WebRTC media|Second engine and separate approval required|Only static labels inspected|No calls;no peer media verification|BLOCKED|REMAINING_MANUAL_TESTS.md|

Counts: {"DEVICE_BACKEND_E2E_PASS": 12, "DEVICE_UI_VERIFIED_PASS": 13, "PARTIAL": 6, "BLOCKED": 2, "USER_MANUAL_REQUIRED": 1}

Các chức năng chưa chạy: password policy registration đầy đủ,display name/avatar,phone wrong-code/discoverability toggle/search-phone UI,friend reject UI,block/unblock UI,reply/recall/delete/forward,large text,pagination,group add/remove/leave/role,media upload/download/cancel/retry/batch trên thiết bị. Trạng thái NOT TESTED/PARTIAL, không gán PASS từ Phase5.


## Phase 6B — Kết quả bổ sung, thay thế các gap tương ứng

39 scenario mới: 32 PASS, 1 FAIL, 3 PARTIAL, 3 BLOCKED. Trong đó 2 checks chỉ API; fixture/MIME và source-metadata là kiểm tra hỗ trợ, không được tính là UI E2E.

Không cộng số này thành tổng UI tests độc lập với Phase6: đây là tiếp tục các gap, có API-only/source checks. PASS dưới đây cần đọc cùng Actual và evidence.

|ID|Scenario|Kết quả|Actual|Evidence mới|
|---|---|---|---|---|
|6B-01|Fixture/MIME inspection|PASS|QA PNG/TXT exist; document MIME PDF/TXT; new valid JPEG/PDF prepared|6b-fixtures.json|
|6B-02|SAF Downloads navigation|BLOCKED|No drawer or Downloads menu; user also cannot find QA files|6b_saf_toolbar.png|
|6B-03|Cancel picker|PASS|Returns attachment category; no upload|observed UI|
|6B-04|Photo QA selection|BLOCKED|QA exact-name MediaStore rows exist, dimensions NULL; no safe QA thumbnail selectable|provider inspection|
|6B-05|Avatar QA upload|BLOCKED|Same photo-picker limitation|observed UI|
|6B-06|DEV-01 fresh register|PASS|Register201 then WS connected in245ms; UI connected in later snapshots;not reproduced|6b-register-connection.json|
|6B-07|DEV-02 semantics|PARTIAL|Zero/clipped bounds is tool observation; TalkBack not run|screenshots|
|6B-08|DEV-04 direct title|FAIL|API name=null,peerUserId9;backend c.name;client fallback Chat id|6b-direct-metadata.json|
|6B-09|Cold new connection offline|PASS|No reverse+cold start gives connection error;restored reverse recovers session|6b_offline_restore_error.png|
|6B-10|Pending/reconnect/dedup|PASS|QA backend stopped;unsent+retry UI;restart auto-send;unique DB count1|6b_pending_offline.png|
|6B-11|Read receipts|PASS|PC sent DELIVERED/READ;phone read label;intermediate delivered UI not captured|6b_reconnected_read.png|
|6B-12|Reply UI|PASS|Quoted target UI;DB reply_to_id|6b-db-assertions.txt|
|6B-13|Pin/unpin|PASS|Banner seen;unpin banner gone;DB pins0|6b_pinned.png|
|6B-14|Recall|PASS|Own QA reply recalled;UI recalled bubble;DB deleted_at|6b-db-assertions.txt|
|6B-15|Forward|PASS|Phone chooses QA group;forwarded_from_id1;forward label in group|6b_group_two_way.png|
|6B-16|Local delete|PASS|Incoming bubble removed;message_hidden row1|QA DB|
|6B-17|Group two-way|PASS|PC received device event and replied;phone shows reply|6b-group-peer.json|
|6B-18|Group role|PASS|Phone promotes peer;UI admin badge and DB ADMIN|observed UI/DB|
|6B-19|Remove/access denial|PASS|UI removes member;DB REMOVED;removed user403|observed UI/API/DB|
|6B-20|Add member|PASS|Expand sheet,select QA friend,Add1;DB ACTIVE and3memberUI|observed UI/DB|
|6B-21|Member UI privileges|PASS|Normal member has no admin actions;Leave visible|6b_member_permissions.png|
|6B-22|Leave group|PASS|Phone leaves;DB LEFT;history/members403|observed UI/API/DB|
|6B-23|Outsider denial API ONLY|PASS|New QA group outsider gets403;not device E2E|6b-group-negative-api.json|
|6B-24|Non-admin denial API ONLY|PASS|Member role-change request403;not device E2E|6b-group-negative-api.json|
|6B-25|Cursor pagination|PASS|Load older button switches visible PAGE030 to PAGE000;60 seeded|6b_loaded_older.png|
|6B-26|Long input|PARTIAL|Requested1210chars;IME retained446;446 persisted once;not1210integrity proof|6b_long_sent.png|
|6B-27|Display name|PASS|Phone save;DB QA6B-Renamed|6b_display_name.png|
|6B-28|Short password policy|PASS|UI rejects short password,min10;upperbound nottested|6b_registration_weak_password.png|
|6B-29|Discovery ON/OFF|PASS|Phone toggles;PC lookup200ON,404OFF|6b-discovery-toggle.json|
|6B-30|Phone search UI|PASS|Phone result section returns QA PC Peer|6b_phone_result.png|
|6B-31|Friend reject|PASS|Phone rejects thirdQA request,acceptsPC;pending empty|6b_friend_reject_accept.png|
|6B-32|Block/unblock UI|PASS|Phone block:PC403;phone unblock:PC200|6b-ui-block-server.json|
|6B-33|Contacts rotation|PASS|Title and phone state retained landscape/portrait;restore|6b-contacts-rotation.json|
|6B-34|Settings rotation|PASS|Profile retained landscape;portrait restored|6b-settings-rotation-font.json|
|6B-35|Large font/layout|PARTIAL|Temporary1.3 topform fits,scroll needed;restore;notall screens|6b_settings_largefont.png|
|6B-36|Wrong OTP|PASS|Actual invalid verification request400;notattemptlimit|6b-otp-server-status.txt|
|6B-37|OTP attempt limit|PASS|Strict field-equality check;5wrong network requests400;original correct code400 at249sec<300;UI/DBremainunverified|6b-otp-attempt-limit.json;6b-otp-final-server-status.txt|
|6B-38|OTP expiry|PASS|Fresh challenge original code submitted after323sec with exact field equality;server400;DBunverified|6b-otp-expiry.json;6b-otp-final-server-status.txt|
|6B-39|OTP request throttling|PASS|Fourth request from device UI returns429 within15-minute window|6b-otp-request-limit.txt|

Thao tác cụ thể và expected/actual theo luồng trong PHASE6B_TEST_REPORT.md; scripts qa_ui.py/qa_otp.py chỉ là harness. Files trong cột evidence là logs/ hoặc screenshots/ nếu có extension; observed UI/DB được đối chiếu với transcript chạy và logs/6b-db-assertions.txt.
