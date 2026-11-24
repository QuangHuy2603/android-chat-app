# Mẫu gửi lỗi UI/chức năng

Copy khối dưới đây cho mỗi lỗi. Một lỗi một khối; chưa biết nguyên nhân thì ghi “chưa xác định”. Không cần tự đoán file source.

```text
ID lỗi: UI-001
Case checklist: A13
Loại: UI / FUNCTIONAL / ENVIRONMENT / chưa xác định
Mức: P0 / P1 / P2
Máy + Android:
Bản APK / mã bản:
Màn hình:
Ngôn ngữ + theme:
Font/display size + ngang/dọc + bàn phím mở/đóng:

Điều kiện trước khi làm:
1.
2.

Bước tái hiện:
1.
2.
3.

Mong đợi:
Thực tế:
Tần suất: ... lần / ... lần thử
Thời điểm + marker QA nếu liên quan gửi/nhận:
Ảnh/video đã che thông tin riêng:
Ảnh thiết kế nhóm đã duyệt nếu đây là yêu cầu đổi phong cách:

Sau bản sửa (để trống khi báo lỗi):
Bản sửa:
Đã làm lại bước nào:
Kết quả: VERIFIED / vẫn lỗi / chưa kiểm lại
Ảnh sau sửa:
```

Ví dụ: “A13, A71/API30, VI/Dark, dọc, font mặc định, Samsung Keyboard mở. Vào QA room → nhập 5 dòng → nút Gửi nằm sau bàn phím, không bấm được. Mong đợi composer và Gửi còn nhìn/bấm được. Tái hiện 3/3. Ảnh đính kèm.”

Với lỗi thẩm mỹ, đánh dấu vị trí và mô tả cụ thể: khoảng cách quá rộng, icon không thẳng hàng, chữ thiếu tương phản, nội dung tiếng Anh chưa dịch. Agent sẽ giữ phần không liên quan và kiểm lại chức năng sau sửa.
