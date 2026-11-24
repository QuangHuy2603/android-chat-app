# Full regression — Phase 5

Ngày 16/11/2026. QA: `android-chat-qa-postgres`, DB `android_chat_qa`, volume `android_chat_qa_pgdata`, `127.0.0.1:55484`. Ktor QA cổng 18080, JDBC `jdbc:postgresql://127.0.0.1:55484/android_chat_qa`. Không dùng repository in-memory cho lượt live này. Password đọc từ local temp ACL current-user-only; không ghi giá trị vào repo/log/report. Container/volume nhóm không bị thay đổi.

Không thay đổi production source trong lượt integration mới. Có thêm live QA harness và sanitized evidence. Regression vừa thực thi trước đó trên cùng production source vẫn hợp lệ:

| Lệnh | Expected | Actual |
|---|---|---|
| Android `gradlew.bat testDebugUnitTest lintDebug assembleDebug --rerun-tasks` | Tests/build PASS, lint 0 errors | 23 suites,133 tests PASS,0 failure/error/skip; lint 0 errors,59 warnings,2 hints; BUILD SUCCESSFUL |
| Backend `gradlew.bat build --rerun-tasks` | Tests/build PASS | 12 suites,72 tests PASS,0 failure/error/skip; BUILD SUCCESSFUL |
| Backend `gradlew.bat installDist` | Runnable distribution | PASS; direct Java launch works; Windows .bat exceeds command-line length |
| PostgreSQL migrations | V001–V006 apply atomically per file | PASS,15 tables,33 indexes,15 FKs |
| Live HTTP/WS | Status/semantic assertions | 43/43 checks PASS |
| Restart/persistence/oversize | Persisted session/message/media; frame rejected; health UP | 11/11 checks PASS |

JUnit XML: android-app/app/build/test-results/testDebugUnitTest và backend/build/test-results/test. Live evidence không thay thế XML; tổng 205 unit/fixture tests + 54 live assertions. Không rerun build vô ích sau docs/harness-only edits. Không skip/disable tests hoặc suppress lint.
