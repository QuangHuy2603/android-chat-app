# Logcat/performance report

Ngày 16/11/2026. Thiết bị thật Samsung SM-A715F, Android11/API30. ADB reverse18080. Backend Ktor QA18080/PostgreSQL QA55484. Không sửa production code hoặc Git; không dùng emulator; không mic/camera/audio/call. Không thay DB/container nhóm. Tài khoản do Agent tạo là dữ liệu giả trong android_chat_qa.

Chỉ query logcat current app PID recent1000 lines,lọc FATAL EXCEPTION/ANR/Fatal signal. Kết quả logs/crash-check.txt. Không dump logcat hệ thống hoặc lưu request/auth bodies. Đây là snapshot giới hạn,không phải crash-free guarantee cho toàn phiên. Memory snapshot ở logs/memory-snapshot.txt,không có CPU profiling hoặc leak/ANR stress test. Không chạy audio/media benchmark.
