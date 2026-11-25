# UI19 — Ảnh, file, link

Gallery đọc lịch sử conversation hiện tại qua ChatApiService.listMessages, phân trang 100/tải thêm; loại recalled message và ID khác. Tabs: Ảnh (gồm video), File, Link, Tin nhắn thoại. Không tuyên bố danh sách đã đầy đủ trước khi tải hết các trang.

- Image/PDF/TXT: viewer nội bộ private, chỉ URI đã download qua API có token; không truy cập toàn bộ storage. Ảnh giới hạn kích thước decode ~2048; PDF từng trang; TXT preview tối đa 128 KiB. Nội dung lớn hơn cần viewer ngoài/tải đầy đủ theo luồng app.
- Video/audio/voice và file khác: ACTION_VIEW + FLAG_GRANT_READ_URI_PERMISSION; không có handler thì báo lỗi, không crash. Không tự chạy voice/video trong QA này.
- Link: chỉ http/https, mở ACTION_VIEW, lỗi handler được xử lý; không chạy script/URI đặc quyền.
- Cache download theo account; xác thực lại download thay vì tin file cache cũ; không mở kết quả nếu session thay đổi trong lúc tải.

## Bằng chứng thực tế

`fixture_evidence.json`: PNG 640×400, TXT 2120 bytes, PDF hợp lệ; media thực trên Backend QA/Storage/PostgreSQL, SHA256 owner download PASS.
`live_api_verification.json`: PC recipient đọc được metadata/message và download khớp SHA256 cho cả ba; outsider bị 403/404, thiếu token 401. Đây là API/security evidence, không thay thế UI viewer evidence.

DEVICE_VIEWER_STATUS: PASS — A71 production gallery → authenticated download → native private viewer → actual rendered PNG/TXT/PDF → Back về gallery. Test đợi content node và native ActivityMonitor, screenshot cuối đã kiểm tra bằng mắt. SHA256 phía recipient/API cũng PASS.

Ảnh: `screenshots/image_preview.png`; PDF: `screenshots/pdf_preview.png`; TXT: `screenshots/text_preview.png`; gallery/link: `screenshots/media_images.png`, `media_files.png`, `media_links.png`. Manifest SHA256 của 15 screenshot ở `screenshots/manifest.json`.

Link được xác nhận hiển thị trong đúng conversation và đã nối ACTION_VIEW; chưa thao tác browser ngoài để ghi nhận nội dung website. Video/voice playback và trường hợp thiết bị không có handler file lạ: NOT RUN ON DEVICE. Không gộp các mục này thành media UI PASS toàn bộ định dạng.

System SAF/DocumentsUI không được thay đổi trong UI19. Upload từ system picker không được coi là PASS bởi task này. Bằng chứng UI19 tập trung gallery→download→viewer.
