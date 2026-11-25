# UI-06 — Files và UI thay đổi

Production, dưới android-app/app/src/main/:

- feature/search/ui/UnifiedSearchScreen.kt (mới): Back + single search field + Clear, auto focus/IME, one scrollable content, Recent horizontal avatars, conditional result groups, public user/request sheet. Material3 colors/style hiện có; không QR/mini-app/banner/decorative icon. Existing message search có thể submit từ IME Search, không thêm nút search lớn.
- feature/contacts/data/RecentContactHistory.kt (mới): private local per-user lookup references, cap12/dedup/order, no credentials/profile snapshot storage.
- feature/contacts/viewmodel/ContactsViewModel.kt: recent revalidation, explicit selection, current friendship read, selection cancellation, local storage error isolation; same search/name/phone/cursor/debounce path. Block thành công không bị đánh dấu thất bại vì optional local history I/O.
- feature/auth/AuthFeature.kt: construct history adapter, supply authenticated owner ID cho ContactsViewModel factory. Không tạo SearchViewModel độc lập.
- MainActivity.kt: unified route/origin, two entry callbacks, query reset on entry/exit, current conversation/message handlers reused, session-local route state holder để giữ filters/Contacts section. Existing SessionViewModels/cache identity logic giữ nguyên.
- feature/chat/ui/ChatListScreen.kt: pill entry thay TextField; bỏ people/message inline search UI. Home luôn hiển thị list theo filter, không bị query search screen lọc ngầm. Header/avatar/account name/bottom navigation giữ nguyên.
- feature/contacts/ui/ContactsSearchScreen.kt: Tìm bạn là entry callback; bỏ hai blocks SearchFields/results cũ. Giữ friends A–Z, requests, privacy/phone verification/sync consent/block/unfriend. Expose existing error-resource mapping thay vì copy.
- res/values/strings.xml và values-vi/strings.xml: Recent/Clear/min query/public profile/history error; remove only obsolete strings của layouts bị bỏ.

Source path Java/Kotlin ở trên có prefix java/vn/edu/hcmute/androidchat/. Không sửa Backend/schema/API, media/voice/WebRTC, DocumentsUI, password icon hoặc displayName header source của UI-05. README có AI disclosure.

Tests: ContactsViewModelTest thêm history scope/dedup/cap/selection/metadata/privacy/stale response/disk error assertions. Ui06UnifiedSearchLiveTest (mới) kiểm MainActivity thật. Ui06SearchRenderTest (mới) bổ sung font1.3/long name/scroll/theme bằng repository kiểm soát. Ui04ContactsDeviceTest được chuyển selector/subject sang shared screen nhưng giữ click/menu/paging assertions; Ui04/Ui05 live tests dùng selector/entry mới, không làm yếu identity assertions. UI04 live mutation suite không chạy trong UI-06 vì task cấm tự tạo/đổi relationships.
