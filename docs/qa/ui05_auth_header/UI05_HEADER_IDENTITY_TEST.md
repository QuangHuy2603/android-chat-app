# UI-05 — Header identity

Nguồn duy nhất là AuthViewModel.uiState.authenticatedUser.user, vốn được restore/login từ /users/me/auth API và cập nhật sau profile save. MainActivity đã truyền displayName; UI-05 bổ sung username cùng snapshot. Header resolver dùng displayName trim hợp lệ → username trim → stringResource neutral account placeholder. Không nhận email/token/password hoặc conversation title; không remember/cache tên riêng trong header.

Bottom Navigation dùng nguyên nav_chats (Đoạn chat). Subtitle dùng nguyên connectionLabel của ChatListUiState.connectionState. Avatar default initial/remote-avatar displayName đồng bộ headerName. Column weight và Text maxLines1/ellipsis giới hạn tên dài mà không đổi typography/palette.

## Isolation

SessionViewModels, account cache và session-keyed composition của UI-04 giữ nguyên. Khi Auth identity đổi, MainActivity render header trực tiếp từ cùng auth snapshot của session mới. Profile completion helper chỉ chấp nhận đúng owner session UUID và đúng user ID. Unit test trả response A khi B active, re-login cùng A với UUID mới hoặc logout null đều giữ nguyên current state; current-owner success cập nhật profile name.

## Loại bằng chứng

- Unit: fallback displayName/username/placeholder; stale profile rejection và accepted current profile update.
- Ui05HeaderRenderTest trên A71: production AuthViewModel + controlled repository, saveProfile đổi tên và header cập nhật không logout; tên dài hợp lệ trong giới hạn 80 ký tự ellipsize một dòng ở font1.3; subtitle Connected/Reconnecting và Bottom Navigation vẫn hiển thị; Light/Dark có ảnh. Đây là device render/integration với repository kiểm soát, không phải live PATCH profile.
- Ui05LiveHeaderDeviceTest: MainActivity + Backend/PostgreSQL QA thật; demo01 → demo02 → demo01, header assert bằng actual authenticated profile của từng tài khoản và Bottom Navigation vẫn Đoạn chat. Initial demo login dùng production RemoteAuthRepository để tạo session test riêng; các login sau dùng production AuthViewModel.submit trên cùng Activity. Có search/reset state regression từ UI-04, không thao tác friend/message.

Không sửa tên demo hoặc profile cá nhân để tạo evidence. Không tuyên bố live profile-write E2E; successful profile callback/reactive UI được kiểm bằng controlled repository, còn account-switch là live thật. Header screenshots demo01/demo02 và headersByUserId trong JSON đối chiếu với source identity. Không tuyên bố đã quay mọi frame OEM; account/header được dựng từ cùng auth state, và các chuyển phiên thực đã được assert.
