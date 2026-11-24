# UI-05 — Password icon

Khi hidden: Icons.Filled.Visibility + PasswordVisualTransformation. Khi visible: Icons.Filled.VisibilityOff + VisualTransformation.None. IconButton tối thiểu 48dp, màu MaterialTheme.colorScheme.onSurfaceVariant. contentDescription đổi theo action: VI Hiện mật khẩu / Ẩn mật khẩu; EN Show password / Hide password. IconButton có click semantics tiêu chuẩn; không còn chữ Hiện/Ẩn ở trailing content.

State chỉ là remember trong AuthForm được key theo mode; không DataStore hay log password. Login/Register chung component. Không có confirm-password field nên không tự thêm trường mới. Đổi transformation không gọi onPasswordChanged, không đổi keyboardType/focus hay giá trị; code validation và login/register được giữ.

A71 AuthEntryScreenTest kiểm: hidden mặc định; actual TextLayoutResult unmasked/masked khi toggle; password value, selection và focus không đổi; register actual glyphs tương tự; register đang visible → quay Login thì icon trở về action Hiện mật khẩu. Test EN kiểm contentDescription, click và bounds >=48dp, không còn Text Show. Existing auth/navigation/keyboard tests cũng chạy.

Ảnh login_password_visible.png được chụp với field rỗng sau khi đã assert actual visible glyphs bằng dữ liệu tổng hợp; không lưu mật khẩu đang hiện rõ. Các ảnh hidden cũng không lộ plaintext. Login thật trong live test dùng production AuthViewModel.submit với credentials private; không chụp password thật.

Accessibility đã kiểm semantics/action labels/touch size. Chưa bật TalkBack để nghe spoken output vì task cấm phát audio; không coi semantics assertion là đã nghiệm thu TalkBack toàn diện.
