# UI-14 — Thay đổi Settings

Đã bỏ tiêu đề lớn Thông tin; hàng đầu là Thông tin cá nhân, có click action mở PERSONAL_INFORMATION. Không còn badge preview của hàng này. Giữ Cài đặt, các hàng còn lại và Logout ghim đáy.

Production files: MainActivity.kt; feature/settings/ui/SettingsScreens.kt; feature/settings/ui/EditPersonalInformationScreen.kt; feature/settings/ui/ProfileScreen.kt; feature/settings/PersonalInformationViewModel.kt; values/ui14_strings.xml; values-vi/ui14_strings.xml. API contract cập nhật trong docs/api-contract.md.

UI reference: theo mô tả UI-14 và Blue Design System hiện có. Stitch NOT VERIFIED. Đã kiểm tra sáu screenshot UI-14 trên A71 thật; Settings/light/dark/editor/privacy/Profile đã có bằng chứng tại screenshots. Không dùng ảnh UI-13 thay thế.

Device tests mới: Ui14PersonalInformationTest.kt và Ui14PersonalInformationLiveTest.kt. stage_device.py tạo fixture tổng hợp riêng, credentials chỉ ở bộ nhớ/cache private.
