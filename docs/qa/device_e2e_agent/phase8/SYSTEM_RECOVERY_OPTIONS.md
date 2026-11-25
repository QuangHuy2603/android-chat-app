# Phase 8 — System recovery options

## Trạng thái

Chưa tìm được quy trình chính thức được xác minh có thể sửa chính xác grant/documenter của build A71 này. Đã xác nhận denial ngoài Android Chat; nguyên nhân sâu của permission state chưa chốt. Khác chữ ký Google/platform không tự chứng minh APK sai. Không đề xuất cài APK tải ngoài hoặc thay package chỉ dựa vào tên/chữ ký khác.

Phase 7 đã rollback factory và reboot, đều không chữa được. Phase 8 **không lặp lại** và không thực hiện thay đổi hệ thống mới. Test-only URI provider không phải cách sửa DocumentsUI và không làm các app khác hết lỗi SAF.

## Các hướng dành cho chính chủ, chưa thực hiện

1. **Trao bằng chứng cho Samsung/chủ quản thiết bị** để kiểm tra quyền documenter và cấu hình firmware/package. Chỉ chia sẻ log đã lọc trong diagnosis, không tự upload bugreport đầy đủ có thể chứa dữ liệu cá nhân. Yêu cầu phương án bảo toàn dữ liệu; không chấp nhận clear/reset/flash như bước mặc định.
2. **Kiểm tra bản cập nhật chính thức có sẵn**, nếu chủ máy muốn. [Samsung hướng dẫn Software update](https://www.samsung.com/sg/support/mobile-devices/how-to-update-your-samsung-galaxy-phone-or-tablet/). Đây là kênh cập nhật chính thức, **không phải bằng chứng có bản sửa cho model/region hoặc cho lỗi này**. Chưa mở màn cập nhật, download hay install. Cập nhật có thể thay component/quyền/API, dùng mạng/dung lượng, restart máy và ảnh hưởng môi trường QA; phải được chính chủ phê duyệt riêng trước mọi thay đổi, chuẩn bị backup do chủ máy quản lý. Nếu phát sinh bước xóa/khôi phục/flash thì dừng, ngoài phạm vi này.

Tài liệu [AOSP DocumentsUI](https://source.android.com/docs/core/ota/modular-system/documentsui) giải thích module và đặc quyền nhưng không cung cấp một lệnh sửa quyền an toàn cho firmware Samsung đang quan sát. Không dùng `pm grant` cho signature|documenter, không appops/role reset, root, clear data hoặc chỉnh system files. Không thực hiện factory reset/can thiệp đặc quyền.

## Điều kiện quay lại full UI media QA

Sau một phương án hệ thống được chính chủ duyệt và hoàn tất: kiểm lại resolver/user/grant, thử OPEN_DOCUMENT từ caller QA độc lập và Android Chat, chỉ chọn fixture QA. Chỉ khi trả được URI hợp lệ mới chạy UI chọn→upload→send→PC nhận→download/hash. Mọi bước khôi phục mới đều đang **NOT EXECUTED / REQUIRES OWNER APPROVAL**. Không có yêu cầu duyệt treo cho một thao tác Agent đang tự tiếp tục.
