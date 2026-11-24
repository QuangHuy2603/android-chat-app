# UI-14 — Authorization evidence

live-results.json: 22 PASS qua HTTP thực tế tới 18080 và query PostgreSQL QA. Fixture thành công: IDs 95,96,97, độc lập demo01–demo10. Script live_qa.py tạo credentials ngẫu nhiên trong bộ nhớ, không ghi ra source/log/report. Một lượt trước dừng do test không parse được empty HTTP 405; các fixture của lượt đó vẫn được giữ, không xóa dữ liệu. Lượt cuối xử lý đúng response và PASS.

Đã kiểm tra: default ONLY_ME; save bảy fields; owner read; stranger bị lọc; pending không phải friend; accept rồi friend được xem FRIENDS; friend không thấy ONLY_ME; unfriend thu hồi; block từ chối profile; anonymous 401; PATCH hồ sơ người khác 404/405; Search không chứa giá trị mới; ngày tương lai 400; failed Save không đổi document; account isolation; PostgreSQL document khớp payload.

PostgresPersonalInformationTest còn kiểm tra service/repository thật qua pool QA và repo mới, current friendship/block. PersonalInformationTest kiểm tra ngày không hợp lệ/leap date, enum, oversize, xóa giá trị và lọc private.

Chưa chạy account switch/late response hoặc full UI privacy trên thiết bị thật. Bổ sung live A71: Save/Back của fixture riêng ID111 và PostgreSQL row khớp; chi tiết device-results.json. Không lấy API PASS làm PASS cho các scenario UI chưa chạy.
