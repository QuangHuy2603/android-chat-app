# Lộ trình kiểm thử thủ công — một máy → sửa UI → ba máy thật

Ngày lập: 16/11/2026. Workspace `D:\HCMUTE\LapTrinhDiDong\mobile-main`.
Tài liệu này là hướng dẫn chạy mới, **chưa phải kết quả đã kiểm thủ công**. Dùng kèm `MANUAL_QA_RESULTS.md` và `UI_BUG_TEMPLATE.md` trong cùng thư mục.

## 1. Thứ tự thực hiện

| Chặng | Ai thực hiện | Mục tiêu | Điều kiện chuyển chặng |
|---|---|---|---|
| A — Kiểm trên A71 | Chính chủ thao tác | Đi hết màn hình/luồng, ghi lỗi UI và lỗi chức năng riêng | Có checklist và ảnh/bước tái hiện của lỗi cần sửa |
| B — Sửa giao diện | Agent sửa, chính chủ xác nhận | Sửa theo từng nhóm lỗi đã tái hiện; giữ hành vi đã PASS | Build/tests/lint phù hợp PASS, chính chủ kiểm lại màn ảnh hưởng |
| C — Kiểm ba máy thật | Ba người hoặc chính chủ điều phối | Chứng minh gửi/nhận/đồng bộ/quyền/persistence/media thật | Các luồng bắt buộc có kết quả, bằng chứng và gap rõ ràng |

Chặng A kiểm giao diện và thao tác trên một máy; không cố chứng minh chat realtime ba người bằng cách đổi tài khoản liên tục. Những ca cần người nhận được giữ cho C. Sau mỗi nhóm 5–10 case, lưu kết quả rồi nghỉ nếu cần; không cần chạy hết trong một phiên.

## 2. Quy ước kết quả và ghi bằng chứng

- `PASS`: tự thực hiện đủ bước, thấy đúng kết quả mong đợi.
- `FAIL`: đã thực hiện, hành vi sai; có bước tái hiện và actual.
- `BLOCKED`: không thể đến bước cần kiểm vì phụ thuộc/môi trường.
- `NOT_RUN`: chưa làm. `NOT_AVAILABLE`: bản APK không có đường UI/tính năng cần kiểm; vẫn là gap nếu rubric/kế hoạch yêu cầu, không tự chuyển thành PASS/N/A.
- Kết quả các Phase trước chỉ là tham khảo; không điền sẵn PASS vào lượt kiểm tay này.
- Mỗi lỗi: case ID, máy/Android, màn hình, các bước, mong đợi/thực tế, số lần tái hiện, ảnh/video QA. Đặt tên ví dụ `A13_20261116_01_keyboard.png`.
- Che email/số điện thoại cá nhân, thông báo hệ thống hoặc nội dung ngoài QA trước khi chia sẻ. Không gửi mật khẩu/OTP/token. Không chụp màn hình đang hiện bí mật đăng nhập.
- Phân biệt `UI`: bố cục/chữ/màu/touch/điều hướng; `FUNCTIONAL`: gửi sai, mất dữ liệu/quyền; `ENVIRONMENT`: backend/picker hệ thống. Có thể một lỗi mang nhiều nhãn, nhưng ghi bằng chứng riêng.

Mức ưu tiên: `P0` crash, mất dữ liệu, lộ dữ liệu hoặc không thể dùng luồng chính; `P1` nút quan trọng không bấm được, bàn phím che thao tác, chữ/màu khiến không đọc được; `P2` spacing, căn lề, icon, màu hoặc nội dung chưa nhất quán. Các lỗi P0/P1 được xử lý trước chỉnh thẩm mỹ.

## 3. Chuẩn bị trước khi mở app

### 3.1. Môi trường QA

Giữ Backend `http://127.0.0.1:18080`, PostgreSQL QA `127.0.0.1:55484`, DB `android_chat_qa`, package `vn.edu.hcmute.androidchat`. Không trỏ sang DB `android_chat`, không thao tác container `postgres-android-chat`/volume nhóm.

PowerShell chỉ đọc để xác nhận:

```powershell
Set-Location D:\HCMUTE\LapTrinhDiDong\mobile-main
Invoke-RestMethod http://127.0.0.1:18080/health
docker ps --format '{{.Names}} {{.Status}} {{.Ports}}'
$adb = 'C:\Users\huy\AppData\Local\Android\Sdk\platform-tools\adb.exe'
& $adb devices -l
& $adb -s R58N221253X reverse --list
```

Health phải có Backend UP và Database UP; QA container bind đúng 55484. Nếu reverse của A71 thiếu, thiết lập lại **đúng cổng này**:

```powershell
& $adb -s R58N221253X reverse tcp:18080 tcp:18080
```

Nếu Backend không chạy, dừng case phụ thuộc mạng và nhờ Agent khởi động đúng môi trường QA; không tự chạy config mặc định hoặc đưa credentials vào terminal transcript/báo cáo.

Chỉ mở launcher chính Android Chat. Không dùng launcher MEDIA debug hoặc instrumentation để đánh dấu manual UI PASS. Giữ app data, không uninstall/clear data. Nếu cần bản APK mới: kiểm cùng package/chữ ký rồi update giữ dữ liệu; Agent chuẩn bị bản QA để bạn cài.

### 3.2. Tài khoản và dữ liệu

- Có thể giữ tài khoản QA đang đăng nhập trên A71 để rà UI trước. Tạo tài khoản riêng cho lượt ba máy nếu muốn dễ quản lý: hiển thị `QA-MANUAL-A`, `QA-MANUAL-B`, `QA-MANUAL-C`; username không trùng; email tổng hợp `@example.invalid`. Bạn tự đặt và lưu mật khẩu ngoài repo.
- Không lấy thông tin đăng nhập từ log/report. Nếu chưa có tài khoản, dùng form đăng ký trên QA; không dùng email/phone/cá nhân đang có dữ liệu thật.
- Chuẩn bị nội dung: `QA-MANUAL-001 Xin chào Việt Nam 😀`, ba dòng văn bản, một chuỗi khoảng 2.000 ký tự tự soạn/paste và tên nhóm `QA-MANUAL-GROUP`.
- Fixture có sẵn trên A71: `/sdcard/Download/AndroidChat_QA_Phase7_20261116/` gồm JPEG, PNG, PDF, TXT tổng hợp. Video/batch dùng fixture QA bổ sung, không chọn video/ảnh cá nhân. Chưa cần tạo video cho chặng A.
- Xác minh phone/OTP chỉ dùng số và cơ chế QA được người phụ trách xác nhận. Dev OTP không phải bằng chứng SMS thật. Không dùng số người khác hoặc bịa OTP cố định. Chưa có dữ liệu/provider phù hợp thì ghi BLOCKED.

### 3.3. Blocker đã biết

A71 hiện có lỗi DocumentsUI hệ thống: OPEN_DOCUMENT crash/không trả file. Phase 8 chứng minh bốn định dạng upload được qua repository trên thiết bị, **chưa chứng minh picker UI**. Thử chọn duy nhất fixture QA một lần để ghi trạng thái hiện tại; nếu vẫn lỗi, đánh BLOCKED các bước chọn/upload, tiếp tục phần độc lập. Không lặp rollback/reboot, không sửa quyền đặc biệt, không reset máy. Avatar/wallpaper/batch cũng có thể bị chặn nếu dùng picker đó.

## 4. Chặng A — kiểm trên một A71

Trong mỗi màn: kiểm ở vị trí đầu/cuối khi cuộn, khi bàn phím mở/đóng và khi quay lại. Ghi lỗi ngay lúc thấy; không phải nhớ đến cuối phiên.

### A1. Khởi động và AUTH

| ID | Tự thao tác | Kết quả mong đợi |
|---|---|---|
| A01 | Mở launcher chính; đóng/mở lại app | Không crash; đúng tài khoản QA; phiên hợp lệ được giữ; trạng thái kết nối phản ánh thực tế |
| A02 | Nếu đang đăng nhập, vào Profile xem thông tin; logout QA và hủy dialog lần đầu, xác nhận lần sau | Hủy giữ phiên; xác nhận về login; không còn nội dung chat riêng trên màn login |
| A03 | Màn login: chạm từng ô, mở bàn phím, chuyển focus; thử trống/email sai/mật khẩu sai với QA | Label/error dễ đọc, gắn đúng ô; nút submit không bị che; không crash hoặc báo thành công giả |
| A04 | Kiểm nút hiện/ẩn mật khẩu nếu có; chuyển login/register và Back | Đúng ngữ nghĩa, không tự submit; điều hướng không mắc kẹt; không lưu mật khẩu ra chỗ công khai |
| A05 | Đăng ký một identity QA mới qua UI | Validation hợp lý; sau thành công vào app, đúng user; ghi riêng trạng thái Connected/Disconnected ngay sau đăng ký (theo dõi DEV-01) |
| A06 | Logout rồi login đúng QA; gõ/paste Unicode vào trường tên ở luồng phù hợp | Đăng nhập thành công; không lẫn tài khoản cũ; lỗi/màn loading được dọn đúng |

Không tạo liên tục nhiều tài khoản hoặc spam thử sai; một lượt hợp lệ và các lỗi validation là đủ để rà màn.

### A2. Chat list và chat trực tiếp

| ID | Tự thao tác | Kết quả mong đợi |
|---|---|---|
| A07 | Xem list, row dài/ngắn, thời gian, unread nếu có; cuộn list | Tên/preview/time không chồng; vùng bấm đúng row; empty/loading/error phân biệt được |
| A08 | Mở hội thoại QA trực tiếp và một nhóm | Direct hiện đúng tên peer, không `Chat #id` khi peer hợp lệ; nhóm giữ tên nhóm — regression DEV-04 |
| A09 | Nhìn toolbar; bấm Back, search, attachment và menu an toàn rồi hủy | Nút có ý nghĩa, vùng chạm đúng, không vô tình gọi; trở về đúng màn; không bấm phone/video ở chặng này |
| A10 | Gửi một tin Unicode/emoji và một tin ba dòng; thử bấm Send khi chỉ có khoảng trắng | Tin hợp lệ thành một bubble đúng nội dung; trạng thái gửi rõ; không gửi tin rỗng |
| A11 | Soạn khoảng 2.000 ký tự bằng paste từ nội dung QA; kiểm đầu/cuối rồi gửi một lần | Không cắt input; composer còn dùng được; bubble xuống dòng/scroll hợp lý. Lưu chuỗi gốc cho đối chiếu ở C |
| A12 | Soạn draft, Back về list rồi mở lại; ghi actual theo màn/luồng | Không tự gửi hoặc nhân đôi; nếu sản phẩm chưa giữ draft qua navigation, ghi để thống nhất yêu cầu, không suy từ rotation |
| A13 | Mở bàn phím trong room, gõ nhiều dòng; đóng bàn phím | Composer/Send không bị che, toolbar/list không đè; nội dung đang gõ không tự mất |
| A14 | Soạn draft có emoji → xoay ngang/dọc → kiểm draft → gửi đúng một lần | Draft và cursor/selection ở mức dùng được; không mất chữ/nhân đôi tin; chỉ chính chủ thay rotation và trả về thiết lập ban đầu |
| A15 | Cuộn qua tin dài/ảnh/file/lịch sử; về tin mới | Không cắt bubble, chữ/time/status không chồng, scroll không khóa; ghi rõ nếu không tìm được cách về tin mới |
| A16 | Long press một tin QA; thử mở menu rồi hủy | Menu nằm trong màn, nhãn đọc được, không che thao tác; hủy không sửa/xóa/gửi gì |
| A17 | Reply tin QA; sửa tin của mình; reaction; tìm từ khóa QA | Banner/reply/menu/kết quả search rõ, composer thoát mode được; hành vi đúng. Đồng bộ phía nhận kiểm ở C |
| A18 | Forward/ghim/thu hồi/xóa trên các tin QA riêng biệt; ghi từng loại và dialog | Chọn đúng đích/phạm vi, không xóa nhầm; `xóa` và `thu hồi` được phân biệt theo nhãn/hành vi; chỉ tác động tin QA |

### A3. Contacts, phone, friend và block

| ID | Tự thao tác | Kết quả mong đợi |
|---|---|---|
| A19 | Mở Contacts; tìm username QA tồn tại rồi chuỗi không tồn tại | Result/empty/error rõ, không chồng bàn phím; chạm đúng người; không hiện dữ liệu tài khoản khác |
| A20 | Tìm phone với dữ liệu rỗng/sai định dạng; nếu đã có số QA thì thử chuẩn hóa | Validation dễ hiểu; không tiết lộ số riêng tư từ search thông thường |
| A21 | Phone verification: sai code rồi code QA hợp lệ; bật/tắt discoverability nếu có UI | Không verify code sai; trạng thái phản ánh server. Chưa có UI/cơ chế QA thì ghi NOT_AVAILABLE/BLOCKED, không suy từ API |
| A22 | Xem request sent/received/friends, mở profile người QA | Tabs/status/nút không cắt chữ; empty state và refresh rõ; tương tác hai bên giữ cho C |
| A23 | Block/unblock một QA peer; đọc dialog và trạng thái | Xác nhận đúng người; UI phản hồi đúng, không tự mất history không liên quan; hiệu lực chặn kiểm với máy B ở C |

### A4. Group và Profile/Settings

| ID | Tự thao tác | Kết quả mong đợi |
|---|---|---|
| A24 | Mở Create group, nhập tên dài, chọn/bỏ member; hủy một lần | Tên/member/chip/buttons dùng được, không tạo nhóm khi hủy; nếu thiếu friend ghi BLOCKED bước tạo |
| A25 | Mở nhóm QA có sẵn, Group members và các menu vai trò | Tên nhóm đúng; member/role/nút không chồng; quyền không dành cho mình không mời gọi thao tác gây hiểu nhầm |
| A26 | Profile: tên/bio ngắn, dài đến giới hạn; lưu thay đổi QA; rời màn rồi mở lại | Counter/validation/Save/loading rõ; giá trị được lưu đúng; tên dài không phá header/list |
| A27 | Avatar: mở chọn ảnh QA rồi hủy; nếu picker hoạt động thì chọn ảnh QA | Hủy an toàn; nếu system picker lỗi thì ghi ENVIRONMENT/BLOCKED, không gọi là upload FAIL |
| A28 | Đổi VI → EN, đi qua login/list/room/Contacts/group/Profile rồi trả lại ngôn ngữ muốn dùng | Không còn nhãn chưa dịch ở các màn đã kiểm; chữ dài không che nút; toast/dialog/error cùng ngôn ngữ |
| A29 | Light → Dark → System, xem list/room/form/dialog/error rồi trả lại | Chữ/icon/input/error đọc được, không chữ trắng nền trắng hoặc khối trắng bất thường; lựa chọn còn sau mở lại |
| A30 | Kiểm mục session/account switch nếu có UI; chỉ chọn QA | Đúng session/user; không lẫn cache/chat/avatar. Không có UI thì ghi NOT_AVAILABLE, không thay bằng thao tác API |

### A5. Media và các màn phụ

| ID | Tự thao tác | Kết quả mong đợi |
|---|---|---|
| A31 | Attachment → Document → thử chọn đúng thư mục/file QA; sau đó Cancel | Picker trả URI hoặc ghi BLOCKED kèm lỗi. Hủy quay lại room, không có upload/message mới |
| A32 | Nếu chọn được: lần lượt JPEG, PNG, PDF, TXT → preview → upload → Send | Tên/MIME/size/progress/error rõ; chỉ gửi sau hành động đúng. Nếu picker bị chặn thì cả luồng giữ BLOCKED |
| A33 | Xem bốn attachment QA đã có từ Phase 8, không cần upload lại | Thumbnail, tên file/dung lượng/bubble/time đúng; đây chỉ là kiểm hiển thị các tin đã tạo trước |
| A34 | Mở batch, sticker, wallpaper; chọn QA/sticker có sẵn rồi hủy hoặc gửi có chủ đích | Grid/button/state không vỡ, Cancel không tạo tác dụng phụ; batch thực tế để C; wallpaper picker có thể BLOCKED |
| A35 | Mở location screen nếu có, chọn từ chối quyền rồi quay lại | Không ép quyền, error/retry/back rõ. Không chia sẻ tọa độ thật; nếu chưa có nguồn vị trí QA thì giữ actual-send NOT_RUN |
| A36 | Chỉ xem menu/nhãn voice và call, không kích hoạt ghi/gọi ở lượt rà UI | Nút phân biệt được, không mở ghi/gọi khi thao tác khác. Permission/audio/media transport kiểm riêng bởi chính chủ ở C |

### A6. Kiểm giao diện có hệ thống

| ID | Tự thao tác | Kết quả mong đợi |
|---|---|---|
| A37 | Với login, room, Contacts, create group, Profile: cuộn đến cuối và thử Back | Không có nút ngoài màn/không cuộn tới; Back đi đúng cấp, không đóng app bất ngờ |
| A38 | Chính chủ chọn font lớn trong Settings thiết bị, rà năm màn ở A37 rồi khôi phục giá trị cũ | Chữ/nút/input vẫn đọc và dùng được; screenshot phải ghi font/display-size thực tế, không chỉ ghi “large” |
| A39 | Portrait/landscape ở room, Contacts và Profile; mở bàn phím | Không đè/cắt/khóa scroll; trường đang nhập không tự gửi hoặc sửa sai. Khôi phục thiết lập ban đầu |
| A40 | Home 30 giây rồi trở lại; tắt/mở màn hình và tự unlock | Đúng tài khoản/màn dữ liệu; không duplicate send, không lộ session khác, reconnect không kẹt |
| A41 | Khi có trạng thái loading/error thực tế, ghi ảnh trước/sau retry | Không spinner vô hạn, retry không nhân đôi. Chỉ thử outage theo mục mạng bên dưới, không giả PASS bằng toggle Wi-Fi trên USB reverse |
| A42 | Rà cuối: chính tả, nội dung lỗi, icon/nhãn, spacing, loading/empty, nút bấm/độ tương phản | Ghi từng lỗi UI độc lập, màn và điều kiện tái hiện rõ; đánh giá bằng quan sát/thao tác thật, không từ UIAutomator bounds |

**Gửi cho Agent sau chặng A:** checklist đã điền + 5–10 lỗi ưu tiên đầu tiên, mỗi lỗi có screenshot/bước tái hiện. Có thể gửi theo nhóm: AUTH → CHAT → CONTACTS/GROUP → SETTINGS/MEDIA. Không cần đợi xong mọi case mới gửi nhóm lỗi đầu.

## 5. Chặng B — cách sửa và chốt giao diện

1. Agent đối chiếu lỗi với screenshot/current source. Nếu lỗi về phong cách/thẩm mỹ, dùng ảnh thiết kế nhóm duyệt/Stitch có nội dung truy cập được hoặc ảnh bạn chốt; không tuyên bố khớp Stitch từ link chưa xem được.
2. Phân loại: lỗi Compose/layout, lỗi chức năng và lỗi môi trường. DocumentsUI không được “chữa giao diện” bằng cách giả chọn file hoặc bỏ SAF.
3. Sửa P0/P1 trước, theo từng nhóm màn, tránh refactor module không liên quan. Báo rõ source thay đổi; chưa đổi public API/schema nếu không cần.
4. Mỗi bản gửi kiểm lại có tên/mã bản và APK hash do Agent ghi. Build/lint/test liên quan chạy thật; không suppress lint hoặc đổi expected chỉ để xanh. Nếu sửa backend thì chạy backend/PG regression phù hợp.
5. Chính chủ update APK giữ app data; chạy lại case FAIL và case lân cận: login/session, direct/group title, send, keyboard, rotation, VI/EN, dark/light trên màn sửa.
6. Ghi `FIXED` sau sửa source; chỉ đổi `VERIFIED` sau khi chính chủ thao tác lại thấy đúng. Nếu còn lỗi quay về OPEN kèm actual mới. Giữ bằng chứng trước/sau.

**Gate sang ba máy:** không còn crash/mất dữ liệu/leak được xác nhận; login/list/direct/group/Contacts/Profile dùng được; Send và nút quan trọng không bị che; rotation draft không mất/duplicate; các lỗi UI P1 đã kiểm lại. Lỗi thẩm mỹ nhỏ có thể ghi accepted gap. Picker A71 còn hỏng thì vẫn có thể kiểm text/group/security ba máy, nhưng full media ba máy chưa được coi hoàn tất.

## 6. Chặng C — kiểm hệ thống thật với ba máy

### 6.1. Setup ba máy, ba tài khoản

- Máy A = Samsung A71/QA-MANUAL-A; máy B và C ghi model/Android thật vào results. Cài cùng bản APK QA cuối chặng B, cùng endpoint và cùng môi trường DB QA; ghi SHA256 APK một lần và bản trên từng máy.
- Đăng nhập ba user QA khác nhau. Tạo ba quan hệ bạn cần thiết, direct A↔B và nhóm A+B+C. Chưa mời C vào direct A↔B; dùng C kiểm boundary.
- Cách giữ nguyên URL `127.0.0.1:18080`: cả ba máy kết nối ADB với cùng PC chạy Backend; thiết lập reverse cho **từng serial thật**, không dùng `adb reverse` không chỉ serial khi có nhiều máy.

```powershell
& $adb devices -l
$serialA = 'R58N221253X'
$serialB = 'THAY_BANG_SERIAL_THAT_CUA_B'
$serialC = 'THAY_BANG_SERIAL_THAT_CUA_C'
& $adb -s $serialA reverse tcp:18080 tcp:18080
& $adb -s $serialB reverse tcp:18080 tcp:18080
& $adb -s $serialC reverse tcp:18080 tcp:18080
& $adb -s $serialA reverse --list
& $adb -s $serialB reverse --list
& $adb -s $serialC reverse --list
```

Không chạy nguyên placeholder B/C. Nếu không kết nối được cả ba với PC thì dừng setup; nhờ Agent chuẩn bị một cấu hình kết nối QA cụ thể, không tự đổi endpoint, mở firewall rộng hoặc trỏ DB khác. USB reverse là kiểm ba thiết bị thật trên mạng QA; **không chứng minh Internet/NAT/TURN**.

### 6.2. AUTH, contacts và session

| ID | Kịch bản ba máy | Kết quả phải quan sát |
|---|---|---|
| T01 | A/B/C đăng nhập; mỗi máy xem profile và chat list | Đúng user, không lẫn cache/tin/thiết lập riêng; Connected có cơ sở |
| T02 | A tìm B theo username; B tìm A; C tìm chuỗi không có | Đúng identity; không rò số/fields riêng tư; empty/error đúng |
| T03 | A gửi friend request B; B accept; C gửi request A rồi A reject | Cả phía gửi/nhận cập nhật đúng; không duplicate relation |
| T04 | Thử cancel request chưa accept và gửi lại theo UI hỗ trợ | Đúng status/counter/buttons; không mắc kẹt pending. Không có đường UI thì ghi NOT_AVAILABLE |
| T05 | B bật/tắt discoverability sau verify số QA; A tìm phone rồi gửi request từ kết quả phone, B accept; C tìm khi off | Chỉ tìm thấy theo policy hiện hành; code sai không verify; dev flow không tính SMS thật |
| T06 | A block B; B thử nhắn A/tạo direct/forward liên quan; sau đó unblock | Thao tác bị policy chặn thực sự, không chỉ ẩn UI; unblock phục hồi; ghi riêng behavior nhóm không bị ảnh hưởng ngoài policy |
| T07 | Chỉ trên QA: login A thêm vào một máy sau khi logout user ở máy đó; revoke đúng session A qua UI nếu có; khôi phục B/C sau case | Session bị revoke không tiếp tục đọc/gửi dù access token chưa hết hạn; session khác hợp lệ vẫn dùng được. Nếu thiếu UI cần Agent kiểm evidence API riêng, không gọi UI PASS |
| T08 | Logout rồi login user khác trên cùng máy QA | Không còn message/profile/media từ user trước; chỉ logout/revoke đúng QA, không xóa app data |

### 6.3. Chat 1–1, nhóm và đồng bộ

| ID | Kịch bản ba máy | Kết quả phải quan sát |
|---|---|---|
| T09 | A→B gửi 5 tin đánh số, B→A 5 tin; không refresh bằng tay | Hai bên nhận đủ, đúng thứ tự hợp lý, một bản mỗi clientMessageId; C không nhận direct này |
| T10 | A gõ chưa gửi; B quan sát typing; A ngừng/thoát room | Typing đúng peer/chat và tự hết; không stuck ở chat khác |
| T11 | B để nền, A gửi; B mở list rồi room | Phân biệt accepted/delivered/read theo thực tế; unread đúng, mở room cập nhật; không gọi “đã đọc” khi mới server ACK |
| T12 | Gửi Unicode/emoji/ba dòng và chuỗi dài đã lưu từ A11 | Máy nhận đủ đầu/cuối/ký tự; không cắt. Hash nếu cần Agent đối chiếu chỉ các tin QA |
| T13 | A tạo nhóm A+B+C; cả ba gửi vòng 1–2–3, mỗi người ba tin | Cả ba nhận đủ, tên nhóm/member/sender đúng, không nhầm direct; không duplicate |
| T14 | Trong nhóm: A reply tin B; B edit tin của B; C reaction | Tham chiếu/nội dung edited/reaction đồng bộ ba phía, restart/reopen không mất |
| T15 | A pin/unpin, forward một tin QA sang đúng chat, recall một tin khác | Phạm vi/nhãn/trạng thái đồng bộ; recall không chỉ biến mất một máy; forward không vượt quyền media |
| T16 | Xóa một tin QA theo đúng chức năng hiện có | Đọc dialog, ghi rõ delete-for-me hay global behavior; không đánh FAIL chỉ vì tự giả định giống app khác |
| T17 | A đổi tên nhóm; xem B/C; đổi quyền thành viên nếu UI hỗ trợ | Role/label/nút và dữ liệu cập nhật đúng; user không quyền không thực hiện quản trị thành công |
| T18 | A remove C khỏi nhóm; C thử gửi và truy cập dữ liệu mới; A thêm lại C nếu policy cho phép | Server chặn người bị remove; quyền/history sau rejoin đúng policy, ghi actual rõ; không mở DB để sửa membership |
| T19 | C tự leave nhóm QA; A/B tiếp tục nhắn | C không tiếp tục gửi/nhận như active member; A/B không bị hỏng; mời lại chỉ bằng luồng hợp lệ |
| T20 | Tìm lịch sử, tải trang cũ, về tin mới trên cả ba | Không mất/trùng trang; search đúng conversation và không lộ direct khác |

### 6.4. Media UI thật và quyền truy cập

Trước hết kiểm picker trên **từng máy**. Máy nào picker lỗi thì ghi tên máy/case BLOCKED; không đổi thành toàn bộ media server FAIL. Có thể chạy luồng chọn/gửi trên B/C nếu picker của chúng hoạt động, nhưng không suy A71 đã PASS chọn file.

| ID | Kịch bản ba máy | Kết quả phải quan sát |
|---|---|---|
| T21 | A→B lần lượt JPEG, PNG, PDF, TXT qua chọn→upload→Send; đổi vai B→A; C làm outsider | Thực sự thao tác picker/UI, recipient nhận đúng loại/metadata, tải đủ. Nếu A picker block, tách B-send/A-receive PASS khỏi A-send BLOCKED |
| T22 | Nhóm A+B+C gửi media từ máy có picker hoạt động | Cả ba đủ attachment, thumbnail/file name/size; download riêng từng máy; fixture hash khớp khi đối chiếu được |
| T23 | Video QA nhỏ hợp lệ, file audio tổng hợp nếu UI hỗ trợ; batch 3–5 ảnh | Người nhận đủ, đúng thứ tự/metadata, progress theo item, không duplicate; chỉ chính chủ chủ động xem/phát audio/video, không dùng nội dung cá nhân |
| T24 | Chọn rồi Cancel; hủy upload; retry có chủ đích | Cancel không tạo message READY giả; retry đúng file, không tự nhân đôi tin; không đòi UI chưa có mà ghi PASS |
| T25 | Fixture vượt giới hạn hiện tại 10 MiB và MIME không hỗ trợ; file rỗng riêng | Bị từ chối rõ, app không crash, không tạo message thành công; chọn file QA tương ứng trước mới kết luận validation |
| T26 | C không thuộc direct A↔B thử truy cập attachment qua đường hợp lệ có sẵn; C bị remove thử media nhóm | Không xem/tải được ngoài policy. Nếu UI không cung cấp cách thử, ghi UI NOT_RUN và nhờ Agent kiểm HTTP ACL bằng QA riêng, không tự trộn với UI PASS |
| T27 | Đóng/mở app, lịch sử media vẫn còn; chính chủ phối hợp restart riêng Backend QA rồi tải lại | PostgreSQL metadata, message và storage còn; tải đúng bytes/hash. Restart do Agent điều phối đúng tiến trình QA, không restart/xóa DB/container nhóm |

Hash manual: dùng file QA gốc và bản download **mới lấy từ UI**; nếu có thể đưa hai file đó vào thư mục QA trên PC, chạy `Get-FileHash -Algorithm SHA256 -LiteralPath 'DUONG_DAN_FILE_QA'`. Không dùng file gốc chép lại làm “bản download”. Nếu không lấy được byte download/không có action download, ghi chưa xác minh integrity UI; không lấy hash instrumentation Phase 8 thay vào.

### 6.5. Mạng, lifecycle và persistence

**Lưu ý quan trọng:** tắt Wi-Fi trên điện thoại đang dùng USB reverse thường không cắt đường tới Backend. Xóa reverse cũng có thể không làm socket hiện có ngắt ngay. Không đánh offline PASS khi chưa chứng minh request/socket mới thực sự thất bại.

Chọn thời điểm với Agent để tạo outage QA có kiểm soát và khôi phục ngay; không tắt mạng hệ thống PC, kill java tùy ý hoặc đụng PostgreSQL nhóm. Dùng marker tin riêng mỗi lần. Nếu phải thử hết hạn token thì chờ/quan sát refresh hợp lệ, không chỉnh đồng hồ hệ thống hoặc token.

| ID | Kịch bản ba máy | Kết quả phải quan sát |
|---|---|---|
| T28 | Sau khi xác nhận A thật sự offline, A gửi marker một lần; khôi phục kết nối | Pending/failure hiển thị rõ; retry/reconnect chỉ tạo một tin; B/C không mất các tin của họ |
| T29 | Khi A offline, B/C gửi nhóm; A reconnect | A bù đủ lịch sử, receipt/unread/presence hợp lý; không chỉ hiện event mới sau reconnect |
| T30 | Background/foreground; lock/unlock do chính chủ; mở lại app; chuyển room | Kết nối/session/history còn đúng, không duplicate handler hoặc stale UI |
| T31 | Soạn draft rồi rotation; xoay khi gửi/đang xem nhóm trên từng loại máy | Không mất draft, không gửi lại, không cắt layout/composer; ảnh hưởng chỉ đúng hành động dự kiến |
| T32 | Restart riêng Backend QA sau khi ghi marker/message/media | Ba máy reconnect có kiểm soát; history vẫn từ PostgreSQL thật, media vẫn tải được; không đăng xuất giả hoặc mất dữ liệu |
| T33 | Khi đang dùng lâu, đến chu kỳ token refresh; tiếp tục gửi rồi logout | Refresh không đưa app về login vô cớ; logout/revocation thực sự có hiệu lực. Chưa chờ tới thì NOT_RUN |

### 6.6. Voice, call và các chức năng còn lại

Các case có mic/camera/audio do **chính chủ chủ động thao tác**, không giao Agent tự bật. Dùng lời đọc tổng hợp ngắn như “QA voice một hai ba”, tránh ghi người xung quanh. Ghi rõ máy phát, máy nhận và điều kiện mạng. Ba máy đủ chat nhóm không tự chứng minh group WebRTC.

| ID | Kịch bản | Kết quả phải quan sát |
|---|---|---|
| T34 | Voice: lần đầu từ chối quyền; sau đó chính chủ cho phép, record→stop→cancel; record mới→send→B play/pause | Từ chối không crash; cancel không gửi; duration, upload, playback/seek nếu có dùng được; nhận thật, không chỉ metadata |
| T35 | Chính chủ gọi thoại A↔B: reject, answer, mute/unmute, end | Hai đầu nghe thật, mute/end có hiệu lực; không âm thanh còn sau kết thúc; recording icon không giả call success |
| T36 | Chính chủ gọi video A↔B: camera deny, cho phép ở lượt riêng, bật/tắt camera, end | Hai đầu thấy/nghe thật khi đã cho phép; denial xử lý rõ, tài nguyên được giải phóng. Mạng QA thành công không chứng minh TURN/NAT ngoài Internet |
| T37 | Sticker, wallpaper, theme/language trên ba máy; location chỉ nếu có dữ liệu tổng hợp phù hợp | Sticker nhất quán; setting riêng không áp sai user; không gửi tọa độ cá nhân. Tính năng không có UI ghi NOT_AVAILABLE |
| T38 | Push khi B nền và khi B logout; chỉ nếu Firebase/environment thực sự được cấu hình | Notification đúng chat/user, không trùng vô lý; tap vào đúng room; sau logout không lộ nội dung user cũ. Không cấu hình thì BLOCKED |
| T39 | Group call ≥3, E2EE, multi-account theo phạm vi bản hiện tại | Tách từng mục: P2 chưa sẵn sàng ghi NOT_AVAILABLE/EXPERIMENTAL; E2EE không thể chứng minh chỉ nhìn UI/không thấy plaintext trong một screenshot |

## 7. Chốt kết quả sau ba máy

1. Tổng hợp theo từng case/máy, không gộp “media PASS” khi chỉ một chiều/một loại/một máy thành công.
2. Với case FAIL: tái hiện tối thiểu một lần nếu an toàn, ghi marker và thời điểm để Agent đối chiếu đúng QA log/rows, rồi sửa tối thiểu + retest case ảnh hưởng.
3. Với BLOCKED: ghi chính xác phụ thuộc (picker A71, provider SMS, Firebase, peer/network, thiếu UI), không xóa dòng khỏi checklist.
4. Lưu APK version/hash, ba model/Android, endpoint QA, kết quả và evidence. Không đưa credentials vào hồ sơ.
5. Chỉ chốt sẵn sàng demo/nộp khi các luồng bắt buộc được chứng minh và mọi gap được nhóm chấp nhận minh bạch. Không tự suy ra 60/60 từ test count.

## 8. Bắt đầu ngay hôm nay

1. Điền metadata trong `MANUAL_QA_RESULTS.md`.
2. Kiểm health/reverse, mở Android Chat trên A71.
3. Làm A01–A18 trước; đánh PASS/FAIL/BLOCKED từng dòng.
4. Gửi nhóm lỗi đầu theo `UI_BUG_TEMPLATE.md`; Agent sửa giao diện và trả bản kiểm lại.
5. Tiếp A19–A42; chỉ sau gate B mới setup ba máy T01–T39.

Tài liệu do Codex hỗ trợ soạn từ kế hoạch 37 chức năng, API/source hiện tại và báo cáo Phase 7/8; nhóm cần review/hiểu. Đây là lộ trình, không tạo bằng chứng test giả và không thay đổi source production.
