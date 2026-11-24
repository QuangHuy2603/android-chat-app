# UI-15 — File thay đổi

Production Android:
- feature/chat/ui/DirectChatTopBar.kt: title click entry, giữ icon callbacks.
- feature/chat/ui/ChatRoomScreen.kt: callback nullable cho direct title; group giữ nguyên.
- MainActivity.kt: session-scoped profile VM, route và Back wiring, kiểm peer metadata.
- feature/settings/OtherUserProfileViewModel.kt: remote read repository, state, cancellation/generation guard.
- feature/settings/ui/OtherUserProfileScreen.kt: detail topbar, loading/error/retry, read-only content.
- feature/settings/ui/ProfileScreen.kt: tái sử dụng toàn bộ avatar/name/bio/fields với hideEmptyFields, default false giữ own profile cũ.
- values/ui15_strings.xml và values-vi/ui15_strings.xml.

Backend: auth/PersonalInformation.kt thêm response DTO; AuthService.kt thêm read service dùng privacy filter UI14; AuthRoutes.kt thêm GET authorized no-store. Không migration/schema mới, không thay profile update hoặc session contract.

Tests: OtherUserProfileViewModelTest.kt; Ui15ProfileRenderTest.kt; Ui15OtherProfileLiveTest.kt; PostgresPersonalInformationTest.kt thêm assertions DTO. QA helpers và sáu ảnh trong thư mục này. Production không mock hoặc dùng in-memory thay cho PostgreSQL QA.
