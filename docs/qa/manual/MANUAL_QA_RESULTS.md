# Nhật ký kiểm thử thủ công

**Trạng thái ban đầu: tất cả NOT_RUN.** Điền actual do chính chủ quan sát; không sao chép PASS từ Phase 7/8.

## Metadata lượt kiểm

- Ngày/giờ, người kiểm:
- APK tên/mã bản/SHA256:
- Backend/DB QA: 18080 / 55484; health đã kiểm lúc:
- Máy A, Android, serial: A71 / API30 / R58N221253X
- Máy B, Android, serial:
- Máy C, Android, serial:
- Tài khoản hiển thị A/B/C (không ghi mật khẩu/token):
- Ngôn ngữ/theme/font/display size ban đầu:
- Kết nối từng máy/reverse đã kiểm:
- Picker từng máy: chưa thử / hoạt động / bị chặn

## Kết quả

| Case | Máy/user | PASS/FAIL/BLOCKED/NOT_RUN/NOT_AVAILABLE | Actual ngắn | Evidence | Bug ID | Bản retest/kết quả |
|---|---|---|---|---|---|---|
| A01 | A | NOT_RUN | | | | |
| A02 | A | NOT_RUN | | | | |
| A03 | A | NOT_RUN | | | | |
| A04 | A | NOT_RUN | | | | |
| A05 | A | NOT_RUN | | | | |
| A06 | A | NOT_RUN | | | | |
| A07 | A | NOT_RUN | | | | |
| A08 | A | NOT_RUN | | | | |
| A09 | A | NOT_RUN | | | | |
| A10 | A | NOT_RUN | | | | |
| A11 | A | NOT_RUN | | | | |
| A12 | A | NOT_RUN | | | | |
| A13 | A | NOT_RUN | | | | |
| A14 | A | NOT_RUN | | | | |
| A15 | A | NOT_RUN | | | | |
| A16 | A | NOT_RUN | | | | |
| A17 | A | NOT_RUN | | | | |
| A18 | A | NOT_RUN | | | | |
| A19 | A | NOT_RUN | | | | |
| A20 | A | NOT_RUN | | | | |
| A21 | A | NOT_RUN | | | | |
| A22 | A | NOT_RUN | | | | |
| A23 | A | NOT_RUN | | | | |
| A24 | A | NOT_RUN | | | | |
| A25 | A | NOT_RUN | | | | |
| A26 | A | NOT_RUN | | | | |
| A27 | A | NOT_RUN | | | | |
| A28 | A | NOT_RUN | | | | |
| A29 | A | NOT_RUN | | | | |
| A30 | A | NOT_RUN | | | | |
| A31 | A | NOT_RUN | | | | |
| A32 | A | NOT_RUN | | | | |
| A33 | A | NOT_RUN | | | | |
| A34 | A | NOT_RUN | | | | |
| A35 | A | NOT_RUN | | | | |
| A36 | A | NOT_RUN | | | | |
| A37 | A | NOT_RUN | | | | |
| A38 | A | NOT_RUN | | | | |
| A39 | A | NOT_RUN | | | | |
| A40 | A | NOT_RUN | | | | |
| A41 | A | NOT_RUN | | | | |
| A42 | A | NOT_RUN | | | | |
| T01 | A/B/C | NOT_RUN | | | | |
| T02 | A/B/C | NOT_RUN | | | | |
| T03 | A/B/C | NOT_RUN | | | | |
| T04 | A/B/C | NOT_RUN | | | | |
| T05 | A/B/C | NOT_RUN | | | | |
| T06 | A/B/C | NOT_RUN | | | | |
| T07 | A/B/C | NOT_RUN | | | | |
| T08 | A/B/C | NOT_RUN | | | | |
| T09 | A/B/C | NOT_RUN | | | | |
| T10 | A/B/C | NOT_RUN | | | | |
| T11 | A/B/C | NOT_RUN | | | | |
| T12 | A/B/C | NOT_RUN | | | | |
| T13 | A/B/C | NOT_RUN | | | | |
| T14 | A/B/C | NOT_RUN | | | | |
| T15 | A/B/C | NOT_RUN | | | | |
| T16 | A/B/C | NOT_RUN | | | | |
| T17 | A/B/C | NOT_RUN | | | | |
| T18 | A/B/C | NOT_RUN | | | | |
| T19 | A/B/C | NOT_RUN | | | | |
| T20 | A/B/C | NOT_RUN | | | | |
| T21 | A/B/C | NOT_RUN | | | | |
| T22 | A/B/C | NOT_RUN | | | | |
| T23 | A/B/C | NOT_RUN | | | | |
| T24 | A/B/C | NOT_RUN | | | | |
| T25 | A/B/C | NOT_RUN | | | | |
| T26 | A/B/C | NOT_RUN | | | | |
| T27 | A/B/C | NOT_RUN | | | | |
| T28 | A/B/C | NOT_RUN | | | | |
| T29 | A/B/C | NOT_RUN | | | | |
| T30 | A/B/C | NOT_RUN | | | | |
| T31 | A/B/C | NOT_RUN | | | | |
| T32 | A/B/C | NOT_RUN | | | | |
| T33 | A/B/C | NOT_RUN | | | | |
| T34 | A/B/C | NOT_RUN | | | | |
| T35 | A/B/C | NOT_RUN | | | | |
| T36 | A/B/C | NOT_RUN | | | | |
| T37 | A/B/C | NOT_RUN | | | | |
| T38 | A/B/C | NOT_RUN | | | | |
| T39 | A/B/C | NOT_RUN | | | | |

Một case có nhiều bước/loại file/hướng gửi thì thêm dòng con, ví dụ `T21 JPEG B→A`, `T21 TXT A→B`. Không đánh PASS cả dòng khi chỉ một phần đã chạy.

## Danh sách lỗi và quyết định

| Bug ID | Case | Tóm tắt | P0/P1/P2 | OPEN/FIXED/VERIFIED/BLOCKED | Bản sửa | Evidence trước/sau |
|---|---|---|---|---|---|---|
| | | | | | | |

## Gate B — giao diện sẵn sàng cho ba máy

- [ ] Đã rà A01–A42; case chưa chạy/block có lý do.
- [ ] Không còn P0/P1 UI đang OPEN trên luồng chính, hoặc ghi rõ gate chưa đạt.
- [ ] Những case sửa đã được chính chủ kiểm lại, gồm keyboard/rotation/theme/language liên quan.
- [ ] APK QA cuối và hash đã được ghi, ba máy dùng cùng bản.
- [ ] Danh sách blocker còn lại được giữ minh bạch; picker integration không bị gộp với UI PASS.

## Kết luận lượt ba máy

- Core AUTH/contacts/direct/group:
- Media theo từng máy/hướng/định dạng:
- Offline/reconnect/persistence:
- Authorization/session:
- Voice/call/push và các mục P2:
- FAIL cần sửa:
- BLOCKED/NOT_RUN còn lại:
- Quyết định demo/nộp và rủi ro nhóm chấp nhận:
