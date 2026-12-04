# Ghi chú cập nhật sau khi test full

Ngày ghi nhận: 2026-12-04  
Trạng thái: Chờ thực hiện sau khi hoàn tất đợt kiểm thử thủ công trên thiết bị thật.

## Yêu cầu bổ sung cho tính năng Kết bạn

1. **Thông báo khi có lời mời kết bạn mới**
   - **Backend**: Khi `POST /friend-requests` (và các thao tác cập nhật trạng thái `/accept`, `/reject`, `DELETE /friend-requests/{id}`) thành công, phát sự kiện realtime qua WebSocket (`ChatSessionRegistry`) cho người nhận và gửi FCM offline qua `FcmPushService` (`dispatchOfflinePushEvent`) nếu người nhận không online.
   - **Android**: Lắng nghe sự kiện WebSocket để đồng bộ lại danh sách lời mời kết bạn; bổ sung nhánh xử lý thông báo lời mời kết bạn trong `ChatNotificationManager` và điều hướng vào màn `FRIEND_REQUESTS` khi người dùng bấm thông báo.

2. **Hiện badge đếm số lời mời kết bạn (`1`, `2`, ...)**
   - Đảm bảo `contactsViewModel.loadConnections()` được nạp ngay khi phiên đăng nhập sẵn sàng (và làm mới khi nhận sự kiện WebSocket).
   - Hiển thị `BadgedBox` / `Badge` với số lượng `incomingRequests.size` trên tab Danh bạ (`MainTabScaffold`), nút `+` và mục *Lời mời kết bạn* (`MainSearchTopBar`).

3. **Hiển thị thời gian đã gửi từ bao lâu trong trang Lời mời kết bạn**
   - Trong màn danh sách lời mời kết bạn (`ContactsSearchScreen` / `FriendRequestRow`), parse mốc `createdAt` của `FriendRequest` và hiển thị thời gian tương đối (ví dụ: *Vừa xong*, *5 phút trước*, *2 giờ trước*, *3 ngày trước*) ở cả danh sách lời mời đến và lời mời đã gửi.

## Lỗi / cải tiến phát hiện trong lúc test thiết bị thật

4. **Khôi phục phiên đăng nhập khi mở app lúc mất mạng (Offline Session Restore)**
   - **Hiện trạng**: `KeystoreAuthSessionStore` đã lưu `auth_session_secure.xml`, nhưng `RemoteAuthRepository.restoreSession()` bắt buộc gọi `GET /users/me` qua mạng; nếu gặp lỗi mạng (`AuthNetworkException`), `AuthViewModel.restoreSession()` đặt `authenticatedUser = null` và đẩy người dùng ra màn hình đăng nhập dù token/session chưa hết hạn hay bị thu hồi.
   - **Hướng sửa**: Chỉ xóa/đăng xuất phiên khi server trả `401` hoặc `refreshToken` hết hạn/bị thu hồi; khi lỗi mạng lúc khởi động, đọc lại `user` + `sessionId` đã lưu cục bộ từ `AuthSessionStore` để vào app ở trạng thái offline/reconnecting (và tự đồng bộ lại `GET /users/me` khi có mạng).

5. **Tiêu đề thông báo tin nhắn & cuộc gọi hiển thị tên người gửi thay vì `Trò chuyện #62` / `Người dùng #...`**
   - **Hiện trạng**:
     - Khi app đang mở nền (`MainActivity.kt` dòng 824–827), `LaunchedEffect(sessionId)` đọc `listState.conversations` (có thể là snapshot cũ hoặc chưa kịp tải cuộc trò chuyện mới) nên rơi vào fallback `notification_conversation_fallback` (`"Trò chuyện #%1$d"` → `"Trò chuyện #62"`). Tương tự, cuộc gọi đến qua WebSocket ở dòng 855 dùng `notification_user_fallback` (`callerId`).
     - Khi đẩy FCM từ backend (`FcmPushService.kt` dòng 176–177), `message.created` đang hardcode `title = "Tin nhắn mới"` và `body = "Bạn có tin nhắn mới"`, chưa kèm tên người gửi / tên cuộc trò chuyện.
   - **Hướng sửa**:
     - Backend gửi kèm `senderName` (và/hoặc `conversationTitle`) trong payload `message.created` / `call.*` (cả WebSocket và FCM), hoặc tra từ DB trước khi bắn FCM.
     - Android ưu tiên đọc `chatListViewModel.uiState.value.conversations` / `senderName` từ payload (hoặc gọi tra nhanh nếu thiếu) thay vì rơi vào `"Trò chuyện #<id>"`.

6. **Lỗi khoảng trắng / ô trắng ở dưới cùng trên máy A71 (`ChatRoomScreen.kt`)**
   - **Hiện trạng**: Đã chụp ảnh màn hình thực tế trên `SM_A715F` (`R58N221253X`): thanh `bottomBar` (`CardWhite`) có phần khoảng trắng dưới ô nhập tin nhắn và khi mở/đóng `MessageActionBottomSheet` (`ModalBottomSheet` đóng đột ngột bằng `selectedActionMessage = null`) kết hợp `Scaffold(...).imePadding()` + `windowSoftInputMode="adjustResize"` dễ bị dư khoảng trắng ở dưới cùng.
   - **Hướng sửa**: Tách rõ `navigationBarsPadding()` / `imePadding()` ở `bottomBar` của `ChatRoomScreen.kt`, đóng `ModalBottomSheet` mượt qua `sheetState.hide()` và kiểm tra lại trực tiếp trên `SM_A715F`.

## Yêu cầu bổ sung cho trải nghiệm trong phòng chat

7. **Thông báo khi Ghim / Bỏ ghim tin nhắn**
   - Hiển thị thông báo rõ ràng khi thao tác ghim hoặc bỏ ghim (vd: *"Đã ghim tin nhắn"*, *"Đã bỏ ghim tin nhắn"* — qua Snackbar và/hoặc thông báo hệ thống trong luồng chat).

8. **Đồng bộ đổi nền / màu nền cuộc trò chuyện cho cả 2 phía (Đổi biệt danh không cần thông báo)**
   - **Hiện trạng**: Hình nền cuộc trò chuyện đang lưu cục bộ theo từng máy (`chat_wallpaper.xml` trong `SharedPreferences`), nên người 1 đổi nền (vd: màu hồng) thì máy người 2 không đổi theo.
   - **Hướng sửa**: Lưu cấu hình nền/chủ đề theo cuộc trò chuyện trên backend + đồng bộ realtime qua WebSocket để khi một người đổi nền, phía còn lại trong cuộc trò chuyện cũng cập nhật theo.
   - **Lưu ý phạm vi**: Đổi biệt danh giữ nguyên như hiện tại, **không cần** phát thông báo.

9. **Trang cá nhân người khác bị trống trắng khi chưa có thông tin (`OtherUserProfileScreen.kt` / `ProfileScreen.kt`)**
   - **Hiện trạng**: Đã chụp ảnh thực tế trên `SM_A715F` (`R58N221253X`): khi xem trang cá nhân của `Xuaan`, `OtherUserProfileScreen.kt` dòng 20 truyền `hideEmptyFields = true` vào `ProfileScreen(...)`. Nếu user chưa có `bio` hay thông tin cá nhân nào công khai, toàn bộ phần bên dưới avatar và tên bị để trắng trơn.
   - **Hướng sửa**: Khi các thông tin chi tiết đều trống/ẩn, hiển thị một trạng thái rỗng rõ ràng (vd: *"Người dùng chưa cập nhật thông tin cá nhân"* hoặc thẻ thông tin ngắn) thay vì để khoảng trắng trống.

10. **Đổi tên gợi nhớ (biệt danh) chỉ hiện trong phòng chat, thoát ra danh sách chat vẫn là tên mặc định (`MainActivity.kt`)**
    - **Hiện trạng**: Đã xác nhận trong `direct_conversation_settings.xml` trên `SM_A715F` đã lưu `104:62:alias = hoang`. Tuy nhiên ở `MainActivity.kt` dòng 473–488, `roomState` đọc trực tiếp từ `directPreferences.get(...)` mỗi lần recompose nên trong phòng chat thấy ngay, còn `listState` lại bọc trong `remember(rawListState, ownerId, preferenceRevision)` phụ thuộc vào `OnSharedPreferenceChangeListener` (Android lưu listener trong `WeakHashMap`, dễ bị GC thu hồi hoặc không kích hoạt cập nhật khi quay về `CHAT_LIST`).
    - **Hướng sửa**: Quản lý thay đổi `DirectConversationPreferences` bằng `StateFlow` / callback cập nhật trực tiếp từ `DirectInfoViewModel` (hoặc không phụ thuộc `WeakHashMap` listener của `SharedPreferences`) để `listState` và `roomState` luôn đồng bộ tên gợi nhớ ngay lập tức.

## Lỗi và bổ sung cho tính năng Gọi 1–1

11. **Máy người nhận hiện `"Người dùng #104"` thay vì tên người gọi (`CallViewModel.kt` / `MainActivity.kt`)**
    - **Hiện trạng**: `CallViewModel.onSessionSnapshot` (dòng 86) gọi `showIncoming(snapshot.callId, snapshot.callerId, snapshot.media, snapshot.conversationId)` nhưng không truyền `peerName`, nên `CallScreen.kt` (dòng 315–317) rơi vào fallback `"Người dùng #$it"`. Thông báo cuộc gọi đến ở `MainActivity.kt` (dòng 855) cũng dùng `notification_user_fallback`.
    - **Hướng sửa**: Gửi kèm `callerName` (và/hoặc tra từ `conversations` / `friends` / `/users/{id}/profile`) để màn hình cuộc gọi đến và thông báo luôn hiển thị đúng tên (ưu tiên tên gợi nhớ nếu có).

12. **Xử lý hết giờ chờ gọi (`timeout = 30s`) chưa tự thoát và báo sai thông điệp (`CallViewModel.kt` / `CallScreen.kt`)**
    - **Hiện trạng**: Timeout hiện tại là **30 giây** (`CallSessionRegistry.kt` dòng 49 và `CallViewModel.kt` dòng 131, 152). Khi hết 30s, `CallViewModel.onTimeout()` (dòng 455–465) set `phase = CallPhase.ERROR, error = "Call timed out"`. Trong `CallScreen.kt` dòng 77–81 chỉ gọi `onCallEnded` khi `ENDED`/`DECLINED` chứ **không thoát khi `ERROR`**, và dòng 372 hiển thị `"Lỗi kết nối"` + `"Call timed out"` khiến máy người nhận bị kẹt đứng im ở màn hình gọi.
    - **Hướng sửa**:
      - Giữ nguyên hành vi bấm kết thúc / từ chối thủ công hiện tại (đã thoát hợp lý cả 2 bên qua `ENDED` / `DECLINED`).
      - Phân biệt hết giờ không trả lời (`MISSED` / `EXPIRED`) với lỗi mạng.
      - Máy **người nhận**: khi hết giờ / cuộc gọi nhỡ phải tự đóng màn hình gọi ngay (và phát thông báo cuộc gọi nhỡ).
      - Máy **người gọi**: thông báo rõ *"Không liên lạc được"* / *"Người nhận không bắt máy"* rồi tự đóng trang gọi gọn gàng (hoặc hiển thị thông báo ngắn rồi thoát).

13. **Hiển thị thẻ nhật ký cuộc gọi (thành công / nhỡ / thất bại) ngay trong luồng chat**
    - **Hiện trạng**: Cuộc gọi mới chỉ lưu ở `call_sessions` / `CallHistory`, chưa tạo bong bóng sự kiện cuộc gọi trong phòng chat (`ChatRoomScreen`).
    - **Yêu cầu giao diện (theo ảnh mẫu `C:/Users/Xuan/.gemini/antigravity/brain/3415bbe9-82d7-4511-aa81-6b336dd5806f/.user_uploaded/media_1796395117416_4e5f0003.png`)**:
      - Khi cuộc gọi kết thúc (dù thành công, bị từ chối, nhỡ hay thất bại) gắn với `conversationId`, backend ghi và đẩy tin nhắn/thẻ cuộc gọi vào phòng chat cho cả 2 phía.
      - **Cuộc gọi thành công**: icon tròn + tiêu đề *"Cuộc gọi thoại"* / *"Cuộc gọi video"* + thời lượng gọi bên dưới (vd: *`9 giây`*, *`1 phút 20 giây`*) + nút **"Gọi lại"** trong bubble.
      - **Cuộc gọi nhỡ / thất bại**: icon tròn cuộc gọi nhỡ + tiêu đề *"Đã nhỡ cuộc gọi thoại"* / *"Đã nhỡ cuộc gọi video"* / *"Gọi thất bại"* (nhấn màu đỏ phần trạng thái nhỡ/thất bại theo yêu cầu trước) + giờ gọi (vd: *`21:37`*) + nút **"Gọi lại"** trong bubble (bấm gọi lại trực tiếp).

14. **Lỗi gọi Video không hiện camera đối phương (chỉ thấy mình) và có cuộc bị rớt sau 20s (`CallScreen.kt` / `WebRtcCallClient.kt` / `CallViewModel.kt`)**
    - **Hiện trạng đo được từ logcat thật (`21:34:04–21:34:42` & `21:35:51–21:36:14`)**:
      - Không phải do máy Samsung yếu: camera và `HardwareVideoEncoder` (`OMX.qcom.video.encoder.vp8`) trên A71 chạy 21–30 fps, Note 5 chạy 26 fps.
      - Trên `SM_A715F`, renderer video đối phương (`SurfaceViewRenderer` 1080×2309) nhận `0` frame giải mã (`Frames received: 0`, không có `HardwareVideoDecoder`), đồng thời renderer PiP bị mất surface (`EglRenderer: Dropping frame - No surface`, `86/117/119` frame nhận nhưng `0` frame render) khi hai `SurfaceViewRenderer` chồng nhau trong `Surface` bo góc của `CallScreen.kt`.
      - Ở lần gọi `21:35:51`, máy gọi khởi tạo `NetworkMonitor` nhưng máy nhận không nhận/áp dụng được `OFFER` nên tự `POST /calls/end` đúng sau 20 giây (`armDeadline(20_000)`).
    - **Hướng sửa**:
      - Kiểm tra lại luồng chuyển tiếp `CallSignal` (`OFFER` / `ANSWER` / `ICE_CANDIDATE`) giữa `CallSessionRuntime.observeTransport()`, `CallViewModel.onIncomingSignal()` và `negotiationId`, thêm log chẩn đoán signaling/ICE state để tìm nguyên nhân rớt 20s và không nhận remote stream.
      - Sửa `WebRtcVideoSurface` trong `CallScreen.kt` (tránh hai `SurfaceViewRenderer` xung đột surface/z-order hoặc dùng `TextureViewRenderer` cho PiP bo góc, giữ ổn định `SurfaceHolder` khi `remoteTrack` thay đổi).

15. **Crash native `SIGABRT` trên Note 5 khi kết thúc cuộc gọi video (`WebRtcCallClient.kt`)**
    - **Hiện trạng đo được từ logcat `SM_N920C` lúc `21:34:43.175`**: ngay sau khi bấm kết thúc cuộc gọi video, tiến trình app (`pid 8177`) chết đột ngột với `FORTIFY: pthread_mutex_lock called on a destroyed mutex` trên `signaling_thread` (`Fatal signal 6 SIGABRT`).
    - **Hướng sửa**: Kiểm tra thứ tự giải phóng tài nguyên trong `WebRtcCallClient.close()` (`peerConnection?.close()` / `dispose()`, `videoCapturer`, `videoSource`, `peerConnectionFactory`, `eglBase`) để không `dispose` factory/source khi `signaling_thread` vẫn đang chạy callback.

16. **Lỗi cuộc gọi thứ 2 bị kẹt ở `"Đang kết nối..."` rồi tự ngắt sau 20s (`CallViewModel.kt`)**
    - **Nguyên nhân gốc đã xác định**: `CallViewModel` lưu `negotiationId` (dòng 56) và `offerSent` (dòng 57), nhưng `releaseMediaResources()` (dòng 618–633) và `showIncoming()` (dòng 134–153) **không reset `negotiationId = null` (và `offerSent = false`)** khi kết thúc cuộc gọi trước. Sang cuộc gọi tiếp theo trên cùng phiên, máy gọi tạo `negotiationId` mới nhưng máy nhận chạy `onIncomingSignal` (dòng 300: `this.negotiationId != null && this.negotiationId != negotiationId`) nên **vứt bỏ toàn bộ `OFFER` và `ICE_CANDIDATE`**, khiến cả 2 máy treo ở `"Đang kết nối..."` đủ 20s (`armDeadline(20_000)`) rồi ngắt.
    - **Hướng sửa**: Reset `negotiationId = null` và `offerSent = false` trong `releaseMediaResources()`, `startOutgoing()` và `showIncoming()` (cũng kiểm tra tương tự cho `GroupCallViewModel`).

## Cải tiến đính kèm / Media

17. **Tích hợp chọn và gửi nhiều ảnh từ album ngay trong mục Ảnh của Đính kèm (`MediaPickerScreen.kt` / `ChatRoomScreen.kt`)**
    - **Hiện trạng**: `AttachmentOptionsSheet` (`ChatRoomScreen.kt` dòng 1637–1652) đang tách thành 2 mục riêng (`stable_chat_pick_file` mở `MediaPickerScreen` chỉ dùng `PickVisualMedia()` chọn 1 ảnh, còn `stable_chat_multi_image` mới mở `BatchMediaScreen` dùng `PickMultipleVisualMedia()`).
    - **Hướng sửa**: Khi chọn Ảnh trong mục Đính kèm (`MediaPickerScreen`), dùng luôn `PickMultipleVisualMedia()` để nếu người dùng chọn 1 hoặc nhiều ảnh từ album thì xem trước và gửi luôn một lượt, gộp gọn trải nghiệm không phải tách 2 chỗ.

18. **Hiển thị ngày/tháng/năm thông minh cho kết quả tìm kiếm tin nhắn (`ChatTimeFormatter.kt` / `ChatRoomScreen.kt` / `UnifiedSearchScreen.kt`)**
    - **Hiện trạng**: `InRoomSearchBar` (`ChatRoomScreen.kt` dòng 703) đang gọi `ChatTimeFormatter.formatTimeOnly(item.createdAt)` nên tin nhắn cũ hay năm ngoái cũng chỉ hiện mỗi `HH:mm` (`21:40`), còn `UnifiedSearchScreen.kt` (dòng 179) chưa hiển thị thời gian ở kết quả tin nhắn.
    - **Hướng sửa**: Thêm hàm format thời gian tìm kiếm trong `ChatTimeFormatter.kt` (áp dụng cho cả tìm trong phòng và tìm tổng):
      - Hôm nay: `HH:mm` (`21:40`)
      - Khác ngày trong cùng năm: `dd/MM HH:mm` (hoặc `dd/MM`)
      - Từ năm trước trở về trước: `dd/MM/yyyy HH:mm` (hoặc `dd/MM/yyyy`)

19. **Hiển thị trạng thái Online / Offline bao nhiêu phút trước trong tab Danh bạ (`FriendActionRow.kt` / `ContactsSearchScreen.kt`)**
    - **Hiện trạng**: `FriendActionRow.kt` (dòng 55–66) hiện chỉ hiển thị avatar, tên, `@username` và 2 nút gọi thoại/video; chưa dùng dữ liệu presence (`isOnline` / `peerLastSeenAt` từ `ChatListViewModel.presenceForPeer`) để hiện trạng thái hoạt động.
    - **Hướng sửa**: Truyền map trạng thái online / `lastSeenAt` (từ `ChatListViewModel` / WebSocket `presence` + `/friends` nếu cần) vào `ContactsSearchScreen` → `FriendActionRow` để hiển thị chấm xanh *"Đang hoạt động"* hoặc *"Hoạt động X phút/giờ trước"* (giống phụ đề ở phòng chat).

20. **Chuyển Offline khi thoát ra nền (`ON_STOP`) và hiển thị `"Hoạt động X phút trước"` (`MainActivity.kt` / `ChatTimeFormatter.kt`)**
    - **Hiện trạng**:
      - Khi bấm Home / khóa màn hình (`MainActivity.kt` dòng 512 `ON_STOP`), app chỉ đặt `isAppForeground = false` chứ **không ngắt WebSocket**, nên nếu tiến trình còn sống nền (như `userId=104` trên A71) thì đối phương vẫn thấy *"Đang hoạt động"*; chỉ chuyển offline khi vuốt tắt hẳn app khỏi Recent Apps hoặc mất mạng qua timeout (~30–55s của Ktor `pingPeriod=25s, timeout=30s`).
      - Khi đã offline, `ChatTimeFormatter.formatLastSeen` hiện chuỗi `"Hoạt động lần cuối HH:mm"` (vd: *"Hoạt động lần cuối 21:48"*) chứ chưa hiện dạng tương đối *"1 phút trước"*, *"2 phút trước"*.
    - **Hướng sửa**:
      - Cập nhật presence offline khi app vào nền (`ON_STOP`, trừ khi đang trong cuộc gọi) và online lại khi mở lại (`ON_START`).
      - Bổ sung format tương đối trong `ChatTimeFormatter.formatLastSeen`: dưới 1 phút (*"Vừa mới hoạt động"*), dưới 60 phút (*"Hoạt động X phút trước"*), dưới 24 giờ (*"Hoạt động X giờ trước"*), rồi mới tới *"Hôm qua HH:mm"* / *"dd/MM HH:mm"*.

21. **Chụp ảnh & Quay video trực tiếp khi đính kèm (`MediaPickerScreen.kt` / `ChatRoomScreen.kt`)**
    - **Hiện trạng**: Trong `feature/media` (`MediaPickerScreen.kt` dòng 119–141) hiện mới chỉ có `PickVisualMedia` (chọn từ album) và `OpenDocument` (chọn tệp), hoàn toàn chưa có `TakePicture` hay `CaptureVideo` để chụp/quay trực tiếp bằng camera. `AndroidManifest.xml` đã khai báo quyền `CAMERA` và `FileProvider`.
    - **Hướng sửa**: Thêm tùy chọn **Chụp ảnh** (`ActivityResultContracts.TakePicture()`) và **Quay video** (`ActivityResultContracts.CaptureVideo()`) dùng `FileProvider` (xin quyền `CAMERA` nếu cần) trong luồng Đính kèm / `MediaPickerScreen`, xem trước rồi tải lên và gửi thẳng vào cuộc trò chuyện.

22. **Ẩn tên file kỹ thuật ở ảnh/video; hiển thị tóm tắt tự nhiên (chỉ giữ tên file cho tài liệu)**
    - **Hiện trạng**:
      - Trong `ChatRoomScreen.kt` (dòng 1297–1305), dưới ảnh đã hiển thị preview vẫn in thêm `fileName` (vd `IMG_...jpg`), và `MessageType.VIDEO` (dòng 1310–1317) lấy `fileName` làm tiêu đề.
      - Ở danh sách chat (`ChatApiService.kt` dòng 186–189), `lastMessagePreview` hiện thẳng `content` (tên file ảnh/video) thay vì tóm tắt theo loại media.
    - **Hướng sửa**:
      - Bong bóng `IMAGE` chỉ hiện ảnh (không in tên file bên dưới); bong bóng `VIDEO` hiện nhãn *"Video"* + thời lượng/dung lượng (không in tên file kỹ thuật). Chỉ `MessageType.FILE` (tài liệu) mới hiển thị tên file & định dạng.
      - Ở danh sách chat, thông báo đẩy và trích dẫn trả lời: đổi sang mô tả tự nhiên như *"[Tên] đã gửi 1 ảnh"*, *"[Tên] đã gửi nhiều ảnh"*, *"[Tên] đã gửi 1 video"* (còn tài liệu vẫn giữ tên tệp).

23. **Thêm nút `...` (`⋮`) bên cạnh mỗi tin nhắn để mở nhanh menu thao tác (`ChatRoomScreen.kt`)**
    - **Hiện trạng**: Trong `MessageBubble` (`ChatRoomScreen.kt` dòng 958–982), với ảnh/video/file/vị trí khi chạm nhẹ sẽ mở xem media nên bắt buộc phải nhấn giữ (`onLongClick`) mới mở được `MessageActionBottomSheet` (thả cảm xúc, trả lời, ghim, sao chép, chuyển tiếp, thu hồi, xóa).
    - **Hướng sửa**: Thêm nút tròn nhỏ `⋮` / `...` đặt sát bên cạnh mỗi bong bóng tin nhắn (bên trái với tin mình gửi, bên phải với tin nhận — giống vị trí trong ảnh mẫu `media_1796395117416_4e5f0003.png`) để chạm vào là mở ngay `MessageActionBottomSheet` mà không cần nhấn giữ, đồng thời vẫn giữ nguyên thao tác nhấn giữ.

## Lỗi phát hiện khi test Nhóm

24. **Lỗi `Missing or invalid access token` (401) khi tải nhóm mới / đồng bộ chat sau ~15 phút (`ChatListViewModel.kt` / `ChatRoomViewModel.kt` / `MainActivity.kt`)**
    - **Nguyên nhân gốc đã xác định từ log backend (`21:56:51–21:57:52`)**:
      - Máy A71 tạo nhóm `#65` thành công (`201 Created`), nhưng máy `SM_N920C` mở app từ `21:34:49` nên `ChatListViewModel` giữ cứng `lastAccessToken` cũ (dòng 43, 55, 109, 378–382). Khi nhận sự kiện có nhóm mới và gọi `reloadConversations()`, app gửi lại token đã hết hạn → backend trả `401 Unauthorized: Missing or invalid access token` liên tục, khiến máy `SM_N920C` không tải được nhóm `#65` (và thông báo nhóm vừa nổi Heads-up thu gọn lên thanh trạng thái, bấm vào cũng chưa mở được phòng vì `listState.conversations` chưa có `#65`).
    - **Hướng sửa**: Cho `ChatListViewModel` / `ChatRoomViewModel` (và mọi chỗ dùng `cachedAccessToken` trong `MainActivity.kt`) lấy token qua `AuthTokenProvider` (`accessToken()`) và tự động retry 1 lần qua `refreshAfterUnauthorized()` khi gặp HTTP `401`, không giữ cứng `lastAccessToken` tĩnh.

25. **Thông báo hệ thống ngay trong luồng chat khi thay đổi thành viên / vai trò nhóm (`ChatRoutes.kt` / `ChatRoomScreen.kt`)**
    - **Hiện trạng**: Các thao tác quản lý nhóm ở `ChatRoutes.kt` (`broadcastGroupMembersChanged` dòng 507–528) chỉ bắn sự kiện `group.members_changed` để tải lại danh sách thành viên, chưa lưu và đẩy tin nhắn hệ thống (`SYSTEM`) vào khung chat.
    - **Hướng sửa**: Khi có thao tác bổ nhiệm/gỡ phó nhóm, chuyển nhóm trưởng, thêm thành viên, mời/xóa thành viên khỏi nhóm, tự rời nhóm hoặc đổi tên nhóm, backend tạo bản ghi tin nhắn hệ thống (`message.created`) và Android hiển thị thẻ thông báo giữa dòng chat (vd: *"Xuân đã được bổ nhiệm làm phó nhóm"*, *"Nhóm trưởng đã mời Xuân ra khỏi nhóm"*, *"Xuân đã rời nhóm"*...).

26. **Sửa hiển thị tiếng Việt, tên thật thành viên và bổ sung điều khiển đầy đủ trong Gọi nhóm (`GroupCallScreen.kt` / `GroupCallViewModel.kt`)**
    - **Hiện trạng**:
      - `GroupCallScreen.kt` dòng 172 truyền trực tiếp `state.phase.name` nên hiện chữ tiếng Anh thô (`JOINED`, `LEFT`, `RINGING`, ...) dù app đang chọn tiếng Việt.
      - `GroupCallScreen.kt` dòng 217 hiện `Bạn #105` / `Thành viên #104` theo `participantId` thay vì tên người dùng thật.
      - Thanh điều khiển ở dòng 244–262 mới chỉ có Mic, Camera, Rời cuộc gọi — **chưa có nút lật camera (`switchCamera`)**, loa ngoài, và bộ đếm thời gian gọi như màn gọi 1–1 (`CallScreen.kt`).
    - **Hướng sửa**: Map `GroupCallPhase` sang chuỗi tiếng Việt/EN chuẩn (`Đã tham gia`, `Đã rời`, `Đang gọi`...); hiển thị tên thật (`"Bạn"` cho mình và `displayName` cho các thành viên khác); bổ sung nút lật camera (`switchCamera`), loa ngoài và bộ đếm giờ cuộc gọi nhóm.

27. **Lưu nhật ký cuộc gọi nhóm vào trong luồng chat**
    - **Hướng sửa**: Ghi nhận và hiển thị thẻ/tin nhắn sự kiện cuộc gọi nhóm ngay trong đoạn chat nhóm (vd: *"Xuân đã tham gia cuộc gọi"*, *"Xuân đã rời cuộc gọi"*, *"Cuộc gọi nhóm đã kết thúc"* kèm thời lượng).

28. **Hiển thị chi tiết ai đã đọc tin nhắn trong chat nhóm (`ChatRoomScreen.kt` / Backend)**
    - **Hiện trạng**: `ChatRoomScreen.kt` (dòng 1104, 1711–1716) mới hiển thị một nhãn chung `"Đã đọc"` giống chat 1–1, chưa biết những thành viên nào trong nhóm đã xem.
    - **Hướng sửa**: Mở rộng receipt đọc tin nhắn theo từng thành viên trong nhóm (backend trả danh sách `readBy` / userId + thời điểm đọc; Android hiển thị avatar nhỏ hoặc dòng *"Xuân, Công Huy đã xem"* và chạm để xem danh sách chi tiết).

29. **Mở khóa & hoàn thiện tính năng đổi tên nhóm cho Nhóm trưởng / Phó nhóm (`GroupInfoScreen.kt` / `ChatRoutes.kt`)**
    - **Hiện trạng**: Trong `GroupInfoScreen.kt` dòng 39, nút cây viết (`Icons.Default.Edit`) bị code cứng thành `Box` mờ (`alpha = .6f`, `.semantics { disabled() }`, không có `onClick`), đồng thời backend `ChatRoutes.kt` chưa có endpoint `PATCH /conversations/{id}` để đổi tên nhóm.
    - **Hướng sửa**: Thêm endpoint `PATCH /conversations/{id}` (cho phép `OWNER` / `ADMIN`), phát WebSocket cập nhật tên nhóm + tin nhắn hệ thống vào chat, và thay `Box` bị khóa trong `GroupInfoScreen.kt` bằng `IconButton` mở hộp thoại đổi tên nhóm.

## Cải tiến tính năng Mã QR & Hồ sơ

30. **Bổ sung Camera quét mã QR (và chọn ảnh QR) + ẩn chuỗi kỹ thuật `androidchat://profile/...` (`MyQrScreen.kt`)**
    - **Hiện trạng** (đã chụp màn hình `screen_a71_qr.png` và kiểm tra `MyQrScreen.kt` dòng 24–41):
      - Chữ `androidchat://profile/104` dưới mã QR không phải lỗi crash mà là payload liên kết hồ sơ được mã hóa trong QR; bên dưới mới chỉ có ô nhập/dán tay *"Dán liên kết AndroidChat"* + nút *"Mở hồ sơ"*.
      - App hiện mới dùng `ZXing QRCodeWriter` để **tạo** QR, chưa có tính năng mở Camera quét mã QR trực tiếp (hoặc quét từ ảnh QR trong album).
    - **Hướng sửa**:
      - Thêm nút/màn hình **Quét mã QR** bằng Camera (dùng `CameraX` + `ZXing` / `BarcodeScanner` đã/sẽ tích hợp, kèm tùy chọn chọn ảnh QR từ thư viện) ở menu `+` / thanh tìm kiếm và trên màn *Mã QR của tôi*.
      - Thay dòng text thô `androidchat://profile/104` trên UI bằng nút **Sao chép liên kết** / **Chia sẻ mã QR** thân thiện hơn.

31. **Làm rõ quyền riêng tư khi chỉnh Thông tin cá nhân (`EditPersonalInformationScreen.kt` / `PersonalInformation.kt`)**
    - **Nguyên nhân đã xác nhận trong DB**: Thông tin của `Quang huy` (`id=104`) đã lưu đúng (`"hometown": {"value": "ok", "visibility": "ONLY_ME"}`, `"livingPlace": {"value": "ok", "visibility": "ONLY_ME"}`), nhưng vì mặc định của mọi trường là `ONLY_ME` (*"Chỉ mình tôi"*) và danh sách bên ngoài không hiển thị nhãn quyền riêng tư nên người dùng chỉnh xong tưởng máy khác bị lỗi không thấy.
    - **Hướng sửa**: Hiển thị phụ đề quyền riêng tư nhỏ (*Chỉ mình tôi* / *Bạn bè* / *Công khai*) ở từng dòng trong `EditPersonalInformationScreen.kt` (dòng 58) và cân nhắc mặc định `FRIENDS` khi người dùng điền thông tin mới lần đầu (hoặc nhắc chọn *Đối tượng xem* rõ ràng hơn).

32. **Đồng bộ tùy chọn "Tắt thông báo" & "Báo cuộc gọi đến" khi đang mở app (`MainActivity.kt` / `DirectInfoScreen.kt` / `GroupInfoScreen.kt`)**
    - **Hiện trạng** (`DirectConversationPreferences.kt`, `DirectInfoScreen.kt` dòng 86 & 101–104, `ChatNotificationManager.kt` dòng 72 & 111–115, `MainActivity.kt` dòng 527–535 & 852):
      - Nút nhanh *"Tắt thông báo"* chỉ đặt `muteUntil` (`messagesEnabled()`), tức chỉ tắt thông báo **tin nhắn mới**, còn **"Báo cuộc gọi đến"** (`callAlerts`, mặc định `true`) là công tắc riêng bên trong mục *Thông báo*.
      - Ngay cả khi đã gạt tắt `callAlerts = false`: `ChatNotificationManager.showIncomingCallNotification` chỉ chặn notification trên thanh trạng thái khi app ở nền, còn khi **đang mở app** thì `MainActivity.kt` gọi `receiveCallSnapshot(snapshot)` thẳng mà không kiểm tra `callAlerts` (hoặc `hidden`), nên màn hình cuộc gọi đến vẫn bật lên bình thường.
      - Ở màn *Thông tin nhóm* (`GroupInfoScreen.kt` dòng 60 & 71), nút *Tắt thông báo* và mục *Thông báo* vẫn đang là bản xem trước (`onClick = null`).
    - **Hướng sửa**:
      - Làm rõ tùy chọn hoặc thêm lựa chọn tắt cả thông báo cuộc gọi khi tắt thông báo đoạn chat; khi `callAlerts = false` (hoặc đoạn chat đang ẩn `hidden`), tránh bật notification/âm báo chuông (hoặc chỉ hiện banner nhỏ không đổ chuông khi ở foreground tùy thiết kế); hoàn thiện tắt thông báo cho nhóm chat.





















