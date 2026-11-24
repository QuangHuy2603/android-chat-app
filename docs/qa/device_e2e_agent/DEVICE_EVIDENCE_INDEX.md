# Evidence index

Ngày 16/11/2026. Thiết bị thật Samsung SM-A715F, Android11/API30. ADB reverse18080. Backend Ktor QA18080/PostgreSQL QA55484. Không sửa production code hoặc Git; không dùng emulator; không mic/camera/audio/call. Không thay DB/container nhóm. Tài khoản do Agent tạo là dữ liệu giả trong android_chat_qa.

- screenshots/01_login.png
- screenshots/02_registered_chatlist.png
- screenshots/03_verified_friend.png
- screenshots/04_room.png
- screenshots/05_draft.png
- screenshots/06_two_way.png
- screenshots/07_edit_reaction.png
- screenshots/08_landscape_draft.png
- screenshots/09_portrait_draft.png
- screenshots/10_offline.png
- screenshots/11_created_group.png
- screenshots/12_profile_english.png
- screenshots/13_profile_english.png
- screenshots/14_account_switch_empty.png

Logs sanitized: peer-result.json chỉ booleans;qa-db-check.txt aggregate/QA bio;crash-check.txt scoped assessment;memory-snapshot.txt current app memory. Không lưu raw logcat,JWT,password,OTP trong deliverables. private_work là scratch local (APK/dumps/fixtures),không phải evidence public; sẽ loại dumps chứa text input/OTP trước bàn giao.

ADB commands thực: devices-l,reverse--list,pm path,dumpsys package,apksigner verify,pull installed APK,install-r,am start,UIAutomator dump,input tap/text/keyevent/swipe,screencap,pid scoped logcat,dumpsys meminfo. Rotation temporary settings được duyệt riêng và restore;reverse-remove/restore chỉ QA.


## Evidence Phase6B

- screenshots/6b_contacts_rotation0.png
- screenshots/6b_contacts_rotation1.png
- screenshots/6b_display_name.png
- screenshots/6b_fresh_register_connected.png
- screenshots/6b_fresh_register_connection.png
- screenshots/6b_friend_reject_accept.png
- screenshots/6b_group_roles.png
- screenshots/6b_group_two_way.png
- screenshots/6b_loaded_older.png
- screenshots/6b_long_sent.png
- screenshots/6b_long_text.png
- screenshots/6b_member_permissions.png
- screenshots/6b_offline_restore_error.png
- screenshots/6b_pagination_oldest.png
- screenshots/6b_pending_offline.png
- screenshots/6b_phone_result.png
- screenshots/6b_phone_search.png
- screenshots/6b_pinned.png
- screenshots/6b_reconnected_read.png
- screenshots/6b_registration_weak_password.png
- screenshots/6b_saf_toolbar.png
- screenshots/6b_settings_landscape.png
- screenshots/6b_settings_largefont.png

- logs/6b-backend-connections.txt
- logs/6b-contacts-rotation.json
- logs/6b-counts.json
- logs/6b-crash-snapshot.txt
- logs/6b-db-assertions.txt
- logs/6b-direct-metadata.json
- logs/6b-discovery-toggle.json
- logs/6b-fixtures.json
- logs/6b-group-negative-api.json
- logs/6b-group-peer.json
- logs/6b-otp-attempt-limit.json
- logs/6b-otp-expiry.json
- logs/6b-otp-final-server-status.txt
- logs/6b-otp-request-limit.txt
- logs/6b-otp-server-status.txt
- logs/6b-pagination-visible.json
- logs/6b-register-connection.json
- logs/6b-scenario-ledger.json
- logs/6b-settings-rotation-font.json
- logs/6b-ui-block-server.json

qa_ui.py/qa_otp.py là helper QA,không chứa credential hoặc OTP thật. Root provider errors và metadata của file cá nhân không được lưu trong deliverables. Fixture SHA256 trong logs/6b-fixtures.json.
