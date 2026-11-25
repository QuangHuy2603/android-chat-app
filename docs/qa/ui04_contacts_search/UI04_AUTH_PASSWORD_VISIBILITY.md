# UI-04 — Hiện/Ẩn mật khẩu

Login và Register dùng chung AuthForm: mặc định PasswordVisualTransformation; TextButton Hiện chuyển sang VisualTransformation.None và nhãn Ẩn, nhấn tiếp che lại. Không có confirm-password field trong màn hình hiện tại nên không thêm trường mới. EN dùng Show/Hide qua resources.

Boolean chỉ ở remember trong form keyed theo mode. Không lưu DataStore, không log password; form mới và lần quay lại form luôn hidden. Không đổi value khi toggle, keyboardType Password được giữ để tránh đổi keyboard; test A71 so sánh selection/focus/value trước/sau và GetTextLayoutResult để chứng minh actual glyphs chuyển giữa masked/unmasked. Semantics Password vẫn có thể tồn tại do keyboard type, không được dùng việc bỏ semantics này làm tiêu chí visibility.

Auth validation/register→login flow cũ được giữ. Bộ AuthEntryScreenTest gồm các tests cũ và visibility regression. Không thêm icon hoặc redesign auth.

Ảnh login_password_visible.png cố ý chụp sau khi xóa nội dung trong khi control còn nhãn Ẩn. Nội dung render đã được assert trước đó bằng input tổng hợp không phải credentials. Không chụp hay lưu plaintext mật khẩu đăng nhập thật trong evidence. Các ảnh hidden và register_hidden không thể hiện plaintext.
