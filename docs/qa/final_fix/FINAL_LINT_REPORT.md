# Báo cáo Android lint cuối

## Kết quả

Lệnh: `./gradlew testDebugUnitTest lintDebug assembleDebug` trong `android-app`, ngày 16/11/2026. Task `lintDebug` kết thúc thành công.

| Thời điểm | Errors | Warnings | Hints | Diễn giải |
|---|---:|---:|---:|---|
| Baseline từ kiểm toán độc lập | 39 | 61 | 2 | Nhiều lỗi resources, API compatibility, constants và localization. |
| Sau sửa | **0** | 59 | 2 | Không suppress hàng loạt, không tạo baseline; hai hints vẫn được báo riêng. |

Artifact được tạo trong lượt mới: `android-app/app/build/reports/lint-results-debug.html`, `lint-results-debug.sarif`, `lint-results-debug.txt`, `lint-results-debug.xml`.

Phase 5 chạy lại bằng `.\gradlew.bat testDebugUnitTest lintDebug assembleDebug --rerun-tasks`; 56 tasks executed, `BUILD SUCCESSFUL in 1m 48s`. Kết quả giữ nguyên: 0 errors, 59 warnings, 2 hints; report được tạo lại trong lượt này.

## Cải thiện đã xác minh

- Bật core-library desugaring cho `java.time` trên minSdk 24.
- Sửa notification importance constant không hợp lệ.
- Bổ sung Vietnamese debug resource còn thiếu.
- Dời các chuỗi giao diện MainActivity, notification preview, attachment và location sang `values`/`values-vi`.
- Tạo formatter theo locale hiện tại, xử lý timestamp không hợp lệ trong test hiện có.
- Sửa pattern Compose gọi API activity-context theo lint.
- Sửa lỗi escape trong `local.properties` để Gradle đọc SDK path trên máy build.

## Nhóm findings còn lại

SARIF/text report liệt kê 61 finding: 20 `UseKtx`; 14 `UnusedResources`; 5 `ModifierParameter`; 5 `NewerVersionAvailable`; 4 `GradleDependency`; 4 `PluralsCandidate`; 2 `EmptySuperCall`; 2 `AutoboxingStateCreation`; 2 `UseTomlInstead`; và mỗi loại 1 `AppBundleLocaleChanges`, `RedundantLabel`, `AndroidGradlePluginVersion`. HTML tổng hợp hiển thị 59 warnings + 2 hints.

Phần lớn là thay đổi phong cách Compose/KTX, tài nguyên/theme cũ, plural formatting và gợi ý phiên bản dependency; các phiên bản chưa được nâng đồng loạt để tránh thay đổi dependency ngoài phạm vi và phát sinh regression không có yêu cầu. `AppBundleLocaleChanges` cần quyết định cấu hình app bundle/language delivery trước khi phát hành qua Play; chưa đóng gói release bundle trong task này. Một số `EmptySuperCall` có thể dọn an toàn nhưng không ảnh hưởng build/runtime hiện tại.

## Giới hạn

`lintDebug` không thay thế API 24/25 runtime test. Cần xác nhận formatter/desugaring trên Galaxy A71 hoặc thiết bị API24/25, kiểm tra in-app locale switching và tạo release app bundle trước khi nộp/phát hành. Không dùng lint green làm bằng chứng UI/accessibility đầy đủ.
