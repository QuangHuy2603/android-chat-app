# UI-04 — Files thay đổi

## Production Android (dưới android-app/app/src/main)

- java/vn/edu/hcmute/androidchat/MainActivity.kt: session-keyed UI/jobs/VM lifetime, private cache ownership, global search wiring, friend direct routing/back navigation.
- java/vn/edu/hcmute/androidchat/core/session/SessionViewModels.kt (mới): retained owner của ViewModelStore theo authenticated identity.
- java/vn/edu/hcmute/androidchat/feature/chat/data/ChatLocalCache.kt: DB filename theo user; không xóa legacy cache.
- java/vn/edu/hcmute/androidchat/feature/chat/viewmodel/ChatListViewModel.kt: cancel/revision guard cho message search, bỏ stale results; direct opening/error/retry state.
- java/vn/edu/hcmute/androidchat/feature/chat/model/ChatModels.kt: direct opening/error fields với defaults tương thích.
- java/vn/edu/hcmute/androidchat/feature/chat/ui/ChatListScreen.kt: grouped conversations/people, loading/error/retry/empty, semantic colors, IME padding, localized search labels.
- java/vn/edu/hcmute/androidchat/feature/contacts/data/ContactsRepository.kt: unfriend HTTP, cancellation fences; không thêm cache.
- java/vn/edu/hcmute/androidchat/feature/contacts/viewmodel/ContactsViewModel.kt: debounce/stale guard, unified name/phone routing, unfriend state, refresh/mutation race guards.
- java/vn/edu/hcmute/androidchat/feature/contacts/model/FriendOrdering.kt (mới): Collator tiếng Việt, fallback và stable tie-breaks.
- java/vn/edu/hcmute/androidchat/feature/contacts/ui/ContactsSearchScreen.kt: friends mặc định, bốn section gọn, row open, menu chữ, confirm/cancel unfriend, refresh khi resume.
- java/vn/edu/hcmute/androidchat/feature/auth/ui/AuthEntryScreen.kt: text Show/Hide, không đổi validation/auth/IME flow.
- res/values/strings.xml và res/values-vi/strings.xml: nhãn VI/EN, không thêm icon.

## Backend/config/contract

- backend/src/main/kotlin/vn/edu/hcmute/androidchat/backend/auth/AuthRepository.kt: atomic canonical friendship delete; literal SQL LIKE escaping.
- backend/src/main/kotlin/vn/edu/hcmute/androidchat/backend/auth/AuthService.kt: validate actor/peer và remove friendship.
- backend/src/main/kotlin/vn/edu/hcmute/androidchat/backend/auth/AuthRoutes.kt: authenticated DELETE /friends/{targetUserId}.
- backend/build.gradle.kts: associate integration compilation với main để kiểm internal repository mà không mở rộng production visibility.
- docs/api-contract.md: additive endpoint và mô tả search; README.md: AI disclosure.

Không sửa migrations/schema, media repository, voice/WebRTC source, password policy, authentication API hay icon assets. Không thêm dependency production.

## Tests và evidence

ContactsViewModelTest: session boundary, delayed non-cancellable response, phone routing/deduplication, VI ordering, unfriend error/retry, refresh race. AuthRoutesTest: unfriend auth/actor/two sides/re-request; in-memory fixture triển khai operation mới. PostgresUi04FriendsTest (mới): real repository, pair isolation, direct idempotence/preservation, wildcard/underscore và phone/block privacy. ChatViewModelsTest: direct failure không navigate và retry thành công. AuthEntryScreenTest: actual transformed layout/focus/cursor/new-form reset. Ui04ContactsDeviceTest (mới): fixture UI A–Z/actions/sections/global groups. Ui04LiveDeviceTest (mới): actual MainActivity + Remote APIs + PostgreSQL QA, private inputs và finally restore.

ContactsRepository fake implementation trong ThemeConsistencyDeviceTest được bổ sung method unfriend rõ ràng (unsupported nếu fixture không dùng); không đổi assertion theme cũ. Host live_qa.py tạo fixture riêng, stage private input, kiểm peer/API/privacy và không dùng demo friendships.
