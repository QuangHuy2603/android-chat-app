# UI18 — source audit và phạm vi

Task CHAT UI theo kế hoạch nhóm; có điều hướng tới AUTH profile/MEDIA call nhưng giữ contracts. AGENTS/rubric (qua bộ tài liệu đã đọc)/kế hoạch40ngày/API contract được đối chiếu. mobile-main không có .git; không commit/đổi history. Ảnh tham khảo không có trong attachment hiện tại: VISUAL_REFERENCE_UNVERIFIED, triển khai theo bố cục mô tả.

Hiện trạng: ChatRoomTopBar shared có4icons; Direct name gọi onPeerProfile; group name/menu gọi GROUP_MEMBERS. ConversationInfo có media metadata preview; OtherUserProfile thật sẵn có. GroupMembersScreen/ViewModel hỗ trợ add/remove/role/leave; không có GroupInfo, group avatar model hoặc rename/group avatar API. Conversation search có API/VM/InRoomSearchBar nhưng thiếu entry. Không có mute/invite link/board/classify/translate/hide implementation hợp lệ trong scope.

Kế hoạch: 3icons shared + tên→Info; GroupInfo overview GET membership mới trước renderprivate; members childBack đúng cấp; reuse media section/search UI/add sheet. Profile cũ chuyển tới action Profile ở Direct Info. Unsupported rows/Edit/mute disabled, preview rõ. Không Backend/schema/permission changes, không sửaComposer/main tab/ProfilePrivacy. Regression build/unit/lint + callbacks/layout + A71 read-only QA; không call hay membership mutation trên máy.

Sửa bảo vệ read state cần thiết: clear member snapshot khi GET mới/error và generation guard để response nhóm cũ không thay dữ liệu nhóm hiện tại; không đổi role policy.

Avatar audit bổ sung: Backend DTO đã có avatarUrl nhưng Android conversation mapper bỏ qua. Giữ optional field đó vào model và đưa GroupInfo; nếu có URL thật dùng UserAvatar hiện có, nếu không có dùng Groups fallback. Không thêm API/schema/avatar editor nhóm.


## File production đã sửa

- MainActivity.kt: routes GROUP_INFO/child Back, guarded title callbacks, existing Profile entry, search/add-sheet wiring, fresh membership read.
- feature/chat/ui/DirectChatTopBar.kt: shared3icons/nameInfo; ChatRoomScreen.kt: existing search entry activation; ConversationInfoScreen.kt: shared metadata preview và existing profile action.
- feature/groups/ui/GroupInfoScreen.kt mới; GroupMembersScreen.kt: reuse Add sheet/tag; viewmodel/GroupMembersViewModel.kt: clear/generation guard cho read snapshot.
- feature/chat/model/ChatModels.kt và data/ChatApiService.kt: giữ optional group avatarUrl từ DTO hiện có.
- res/values/strings_ui18.xml và values-vi/strings_ui18.xml.

Không sửa Backend, API permission, DB/schema/container, Composer, MainSearchTopBar hoặc Profile/Privacy UI17. Những test và live assertions thật nằm trong UI18_REGRESSION_REPORT.md. Status UI/navigation: DONE theo yêu cầu mô tả; previews và phần manual media/call không được coi là hoàn tất chức năng.
