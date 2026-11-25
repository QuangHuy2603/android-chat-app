# Phase 8 — DocumentsUI diagnosis

Ngày 16/11/2026, Asia/Saigon. Samsung A71 SM-A715F, Android 11/API 30; chỉ user 0. Đã đọc toàn bộ sáu báo cáo Phase 7 trước khi làm. Phạm vi MEDIA P0, kiểm thử sau feature freeze; không thay đổi giao diện. Stitch: NOT VERIFIED, không có tuyên bố đối chiếu thiết kế. Workspace là bản snapshot không có `.git`; `git status` báo not a git repository. Không tạo hoặc sửa lịch sử Git.

## Kết luận

**System picker FAIL; PICKER_UI_E2E_BLOCKED.** Lỗi truy cập provider tái hiện từ caller QA độc lập, ngoài Android Chat. Xác nhận trạng thái quyền hệ thống không cho picker hoạt động; chưa xác định được nguyên nhân sâu khiến PackageManager không cấp đặc quyền documenter. Không kết luận chỉ từ một dòng grant thiếu, và không kết luận APK giả/chữ ký sai chỉ vì khác platform certificate.

## Package, resolver, user và permission

| Kiểm tra | Bằng chứng thực tế |
|---|---|
| `com.google.android.documentsui` | UID 10076; factory `/system/priv-app/DocumentsUIGoogle`; version `aml_doc_302000000`, code 302000000, minSdk 29/targetSdk 30 |
| `com.android.documentsui` | Không có package này trong inventory DocumentsUI; tên class `com.android.documentsui.picker.PickActivity` bên trong package Google không phải package thứ hai |
| OPEN_DOCUMENT | User 0, OPENABLE, MIME `*/*` resolve đến `com.google.android.documentsui/com.android.documentsui.picker.PickActivity` |
| GET_CONTENT | Cùng category/type resolve tới `com.google.android.providers.media.module/com.android.providers.media.photopicker.PhotoPickerGetContentActivity`; đây là đường khác, không chứng minh DocumentsUI đã sửa |
| User/profile | Current user 0; máy còn work profile 10 và Secure Folder 150. Không switch, browse hay sửa các profile đó. Picker crash là `u0a76`, không phải chạy nhầm work profile |
| MANAGE_DOCUMENTS | Định nghĩa bởi `android`, protection `signature|documenter`. Google picker có requested permission nhưng install grants không có. `dumpsys package check-permission ... com.google.android.documentsui 0` trả `-1` |
| Holder quyền | Không tìm thấy bất kỳ `MANAGE_DOCUMENTS: granted=true` trong full package dump, bao gồm shared UID. Không phải một package `com.android.documentsui` khác đang giữ quyền. Đây là kết quả snapshot, không suy ra trạng thái lịch sử |

Evidence: `evidence/system-diagnostics.json`, `permission-check.json`, `manage-documents-granted-context.json`. Một số CLI/resource được thử chỉ đọc không tồn tại trên build này (`resolve-content-provider`, role get-role-holders, config_documentsUIComponent); không diễn giải lỗi command thành lỗi provider/role. Dùng dumpsys package, resolver và APK manifest thay thế. Không giả định đã đọc được lựa chọn documenter nội bộ của PackageManager.

## Signing và provider

Đã pull riêng ba APK hệ thống công khai để đọc bằng apksigner/aapt2; không đọc app data. `apksigner verify --print-certs` trả exit 0 cả ba:

- DocumentsUI signer SHA256: `9a4b85344486ecf51ff805eb9d23179779beb7ec8191935aca67f0f409025297`.
- ExternalStorageProvider và framework-res cùng signer SHA256: `34df0e7a9f1cf1892e45c056b4973cd81ccf148a4050d11aea4ac5a65f900a42`.

Khác signer platform loại trừ việc tự suy ra quyền qua cùng chữ ký, nhưng không tự chứng minh signature mismatch bất thường. DocumentsUI có đường cấp riêng `documenter`; [AOSP DocumentsUI module documentation](https://source.android.com/docs/core/ota/modular-system/documentsui) mô tả cơ chế quyền và module riêng. Vì chưa đọc được quyết định documenter nội bộ trên Samsung, nguyên nhân sâu của grant thiếu vẫn **UNRESOLVED**.

Provider thuộc `com.android.externalstorage`, UID 10071, version 11/target 30, system APK `/system/priv-app/ExternalStorageProvider/ExternalStorageProvider.apk`. Authority `com.android.externalstorage.documents`, class `.ExternalStorageProvider`, exported và grantUriPermissions bật, permission `MANAGE_DOCUMENTS`. Package installed/không suspended/không disabled ở user 0; component đăng ký trong resolver. Provider `.TestDocumentsProvider` disabled là component khác, không phải ExternalStorageProvider chính bị tắt. Evidence: `signatures-provider.json`.

**Khả năng query roots thành công từ một ứng dụng hệ thống có quyền hợp lệ: NOT VERIFIED.** Không có holder grant trong snapshot và không có test APK được ký platform. Không impersonate UID hệ thống, không cấp đặc quyền để tạo positive control. Package/manifest cho thấy provider được bật và đăng ký, nhưng không đủ kết luận root query/storage implementation hoàn toàn khỏe. Denial hiện tại xảy ra ở ranh giới mở provider, trước khi đọc fixture.

## Caller độc lập và SecurityException hiện hành

APK kiểm thử `vn.edu.hcmute.androidchat.test` có Activity Java thuần Android, chạy ngoài instrumentation. Nó phát `ACTION_OPEN_DOCUMENT`, category OPENABLE, MIME `*/*`, MIME extras PDF/TXT, chỉ gợi ý URI thư mục QA. Không mở màn dữ liệu của ứng dụng cá nhân. Đây là **ứng dụng test độc lập**, không phải thử thành công trên một ứng dụng bên thứ ba thông dụng.

22:13:25.659: caller độc lập phát intent. 22:13:25.862: DocumentsUI PID 26628 crash ở `ProvidersCache.loadRootsForAuthority`; exception:

```text
java.lang.SecurityException: Permission Denial: opening provider
com.android.externalstorage.ExternalStorageProvider ...
com.google.android.documentsui/u0a76 ... requires that you obtain access using
ACTION_OPEN_DOCUMENT or related APIs
```

22:13:25.911: caller nhận result 0/CANCELED, `uriReturned=false`. Cùng provider/process boundary như Android Chat ở Phase 7. Không ghi nhận upload failure khi chưa chọn file. Evidence: `independent-picker.txt`.

## Những gì không làm

Phase 8 không chạy pm grant/revoke, appops set, root, uninstall-system-updates, clear data, role reset hoặc reboot. Grant/revoke duy nhất là **URI read tạm của bốn fixture do test provider sở hữu**, được mục 3 của yêu cầu cho phép; không phải grant quyền hệ thống. Không thay picker contract production. Không chụp/browse file cá nhân, bật micro/camera, phát audio hoặc gọi điện.
