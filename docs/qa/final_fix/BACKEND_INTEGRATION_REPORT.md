> **Cập nhật mới nhất 16/11/2026:** Port 55484 đã được duyệt và QA PostgreSQL chạy thành công. Migrations PASS;15 tables,33 indexes,15 FKs. 43 live API/WS checks +11 persistence/oversize checks PASS. READY FOR FULL MANUAL QA; chưa production/submission. Các dòng BLOCKED do Docker/port bên dưới là lịch sử và được thay thế bởi POSTGRESQL_INTEGRATION_RESULTS.md / LIVE_API_TEST_RESULTS.md / FINAL_RUBRIC_GAP_ANALYSIS.md. Không sửa production source trong lượt này.

# Báo cáo backend và PostgreSQL

Ngày kiểm tra: 16/11/2026. Các thông tin schema bên dưới là kết quả read-only đã thu ở Phase 4. Phase 5 Docker client/server truy cập được; PostgreSQL nhóm được inspect read-only và vẫn running với volume cũ. Không chạy migration, DDL/DML, seed, restart hoặc thay đổi container/volume.

## Kết quả tự động

- Backend `./gradlew.bat build`: `BUILD SUCCESSFUL`; toàn bộ 12 suites/72 tests PASS (0 failure/error/skip).
- Tests dựng Ktor bằng `testApplication`; AUTH/CHAT fixtures dùng in-memory repositories, media dùng fixture/test storage. Đây không phải PostgreSQL integration.
- `DevServerTest` đã thay Netty server chờ vô hạn bằng test host kết thúc cùng test.
- Production session validation được bật ngoài `dev`/`test`; khi cần session repository mà DB thiếu, request auth trả unavailable/fail-closed. Production không chạy auth stateless chỉ vì DB không cấu hình.
- DB_URL không được cấp cho test Gradle; tests không trỏ vào PostgreSQL hiện hữu.

## PostgreSQL hiện hữu (read-only)

- Container `postgres-android-chat`, image PostgreSQL 16 Alpine, trạng thái `Up`; cổng bind loopback `127.0.0.1:5432`.
- `pg_isready` nhận kết nối; volume `pgdata_android_chat` đang gắn làm persistent data directory.
- Phase 4 read-only ghi nhận database `android_chat` và `postgres`, cùng một kết quả catalog đếm 14 bảng trong schema `public`. Independent audit trước đó liệt kê 15 bảng tên cụ thể; chưa có Phase 5 catalog query để đối chiếu. Lượt Phase 5 dừng khi phát hiện requested QA port reserved.
- Không tìm thấy bảng migration ledger theo các tên dò `flyway_schema_history`, `schema_migrations`, `schema_version`.
- HTTP health backend tại `127.0.0.1:8080/health` không phản hồi ở thời điểm kiểm tra; không khởi động backend.

## Migrations và rủi ro

Source có `backend/migrations/V001` đến `V006`; README mô tả thứ tự thủ công. Không có migration runner/ledger được phát hiện. `DatabaseConfig.ensureSchemaUpgrades` chạy một số DDL nâng cấp lúc khởi động theo kiểu idempotent và ghi log lỗi, nên chưa có bằng chứng đủ để khẳng định migration/schema hiện tại khớp chính xác với source. Không thêm ledger hoặc chạy V001–V006 trên DB của nhóm vì có thể đụng schema/data hiện hữu.

Không thực hiện restart để kiểm tra persistence; không kiểm tra query/write bằng repository PostgreSQL; không chạy health/auth/contacts/media endpoint sống. Vì thế **PostgreSQL integration: NOT RUN / BLOCKED**, không được tính là PASS.

## Phase 5 environment update

Docker version/ps/volume calls thành công. Container/volume QA không tồn tại trước lần tạo; port 55432 thuộc Windows excluded range. Failed-start container Created và volume mới được rollback; container `postgres-android-chat` vẫn running trên `pgdata_android_chat`. Không áp migration hoặc tạo DB QA. Xem [POSTGRESQL_INTEGRATION_RESULTS.md](POSTGRESQL_INTEGRATION_RESULTS.md) để biết preflight, rollback, static migration count 15 và phân tích discrepancy.

## Điều kiện để tiếp tục an toàn

Người dùng đã cho phép DB test cô lập nhưng yêu cầu dừng khi có conflict. Cần người dùng chọn/cho phép host port loopback thay thế ngoài excluded range; không tự đổi port. Sau đó kiểm tra collision lại và tiếp tục trên QA DB riêng; credential chỉ lưu local, không chia sẻ trong repo/báo cáo.
