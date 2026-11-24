# UI17 — Audit ban đầu

Môi trường đã xác minh: A71 R58N221253X online; Backend 18080 và Database UP; QA postgres bind 127.0.0.1:55484; container nhóm 5432 riêng biệt, không thao tác.

Đã có: User/AuthRepository/session store; Profile V1 shared với OtherUserProfile; PersonalInformation bảy fields + visibility mặc định ONLY_ME, PostgreSQL V007; Save/Cancel generation guard AuthViewModel; avatar GetContent decode pending; phone verification/discovery; global user_blocks; nhóm/direct APIs, WS receipt, call invite/answer và legacy call.signal.

Thiếu: editor từng field (hiện full form PATCH); QR (Settings preview); Bio/avatar còn chung ProfileSettingsScreen; avatar history chưa lưu; privacy page đang là ContactsSearchScreen section PRIVACY; không có persisted message/call/read/source preferences; block một loại chung; receipt READ broadcast và history deliveryStatus chưa lọc privacy. Friend-request hiện chỉ nhận targetUserId, chưa xác minh nguồn. Avatar URL PATCH hiện chưa kiểm ownership đầy đủ; avatar file ghi trước DB cần cleanup khi DB thất bại.

Các boundary phải sửa: AUTH models/repository/routes; Chat REST/WS send/forward và READ disclosure; call invite/answer/signaling; Android Settings/field/bio/avatar/QR/privacy + session-scoped state. Không sửa group permissions hoặc media WebRTC engine. Không dùng checkbox local thay authorization server.

Ảnh tham khảo gốc chưa được quan sát đầy đủ trong context hiện tại. Triển khai theo cấu trúc UI17 và Blue Design System; không tuyên bố pixel-perfect ảnh/Stitch.


## Đích thay đổi và bàn giao

Implementation: Settings overview/field editor, Avatar/Bio/QR và Privacy pages; session-scoped state; contacts discovery proof plumbing; Backend typed preferences/blocks/owner avatar history/verified source proofs; REST/WS/message/call/read enforcement; V008 additive QA migration. Contract bổ sung ở docs/api-contract.md.

Nguồn Android: MainActivity.kt; feature/settings/PersonalInformationViewModel.kt, ProfileToolsViewModel.kt; ui/EditPersonalInformationScreen.kt, ProfileEditors.kt, MyQrScreen.kt, CommunicationPrivacyScreen.kt, SettingsScreens.kt; feature/auth/{data/AuthRepository.kt,data/AuthHttpApi.kt,viewmodel/AuthViewModel.kt,model/AuthModels.kt}; feature/contacts/{data/ContactsRepository.kt,viewmodel/ContactsViewModel.kt,ui/ContactsSearchScreen.kt}; app/build.gradle.kts; res/xml/file_paths.xml; values/strings_ui17.xml và values-vi/strings_ui17.xml.

Nguồn Backend: Application.kt; auth/{AuthModels,AuthRepository,AuthService,AuthRoutes,ProfilePrivacy,CallSignalPolicy}.kt; chat/{ChatRoutes,ChatWebSocketRoutes,ChatRepository}.kt; media/CallRoutes.kt; migrations/V008__profile_privacy_avatar_history.sql. Tests và scripts QA liệt kê trong UI17_REGRESSION_REPORT.md.

Đọc cùng 13 báo cáo chuyên đề trong thư mục này, các JSON kết quả, logs và screenshots. Kết luận chức năng theo evidence, các gate manual còn lại ghi trong UI17_REMAINING_ISSUES.md; không claim full picker/camera/media-call E2E.


## Kết luận theo tính năng

| Hạng mục | Mức bằng chứng |
|---|---|
| Bảy trường / targeted save / privacy / Bio | UI_FUNCTIONAL_PASS trên A71 + PostgreSQL |
| Avatar preview/Save/history | DEVICE_INTEGRATION_PASS + history UI PASS |
| Camera và system picker chọn avatar | NOT_RUN / PICKER_UI_E2E_BLOCKED bởi DEV-03 cũ |
| QR tạo thật / dán identifier / profile resolver / Back | PASS; decoder độc lập PASS |
| Privacy sheets / source switches / typed unblock | A71 + API + PostgreSQL PASS |
| Read/message/call/privacy/source enforcement | PG + REST/WS/signaling PASS; không phải media hardware PASS |
| Logout/login và Backend restart persistence | PASS, 6 endpoints khớp snapshot |
| Đồng bộ danh bạ | Giữ flow chung; consent Cancel PASS; không đọc contacts cá nhân |
| OS camera/image QR scanner / gọi media 3 máy | Chưa kiểm / manual gate còn lại |

Sẵn sàng cho manual review phạm vi UI/profile/privacy đã kiểm. Chưa tuyên bố hoàn tất camera/SAF/voice-video E2E hoặc rubric 60/60. Đọc UI17_REMAINING_ISSUES.md trước demo tổng thể.

Kết quả cuối: Android build PASS, 191 unit tests PASS, lint 0 errors; Backend 79 PASS; PostgreSQL QA integration 5 PASS; live REST/WS/signaling 21 nhóm PASS; avatar security 3 nhóm PASS; A71 3/3 PASS; 15 screenshot + QR decoder độc lập PASS; persistence sau Backend restart 6/6 endpoints PASS. Backend/Database UP ở18080/55484. Source/tests có hỗ trợ AI; xem khai báo README §9.

Lưu ý handoff metadata: full fingerprint 99 users khớp tại snapshot sau tests, trước khi mở lại app bằng phiên gốc. Khi mở lại, presence sẵn có cập nhật last_seen_at nên full users hash đổi; không khẳng định byte-identical sau thao tác đó. Không user cũ nào có updated_at thay đổi sau migration; 12 block gốc vẫn khớp hash. Không rollback presence để làm đẹp báo cáo. Chi tiết preservation_results.json.
