# Phase 7 — Regression

## Kết quả cuối

| Hạng mục | Lệnh / evidence | Actual |
|---|---|---|
| Backend full build/tests | gradlew.bat build integrationTest installDist | BUILD SUCCESSFUL;72 fixture/unit tests PASS |
| PostgreSQL repository regression | integrationTest với QA_DB_URL exact55484/android_chat_qa và password local env | 1 test PASS;two viewers,rename,group,outsider,deleted peer assertions |
| Android unit/build | gradlew.bat testDebugUnitTest lintDebug assembleDebug -PAUTH_API_BASE_URL=http://127.0.0.1:18080 | 136 tests PASS;BUILD SUCCESSFUL |
| Final Android test-APK/lint | assembleDebugAndroidTest lintDebug cùng QA property | BUILD SUCCESSFUL;0 lint errors,59 warnings,2 hints |
| Real A71 instrumentation | am instrument -w -e class ...Phase7LongMessageDeviceTest ...AndroidJUnitRunner | OK(1 test),2.071chars entered/read-back/sent |
| Long-message recipient/DB | Concurrent PC WS listener + QA DB SHA256 | hashes equal;matches_expected true |
| DEV-04 device | Safe install-r,open list/room | QA PC Peer displayed;group title unchanged |
| QA health | GET127.0.0.1:18080/health | UP/databaseUP |

JUnit XML: backend/build/test-results/test, backend/build/test-results/integrationTest, android-app/app/build/test-results/testDebugUnitTest. Counts in evidence/regression-counts.json:136+72+1 realDB,0 failure/error/skipped. Device test is a separate1 instrumentation test, recorded as text, not conflated with local unit XML.

APK signer remained4b2c77d825b75071b280d6d3256f90f9e0a8e752267de16cb1ae79573cd4e2fe. adb install-r succeeded;no uninstall/clear. Android production code unchanged;assemble may reuse valid outputs. Separate test APK installed for the explicit QA case.

## Failures during harness development

Invalid test imports and Kotlin indexing syntax caused compile failures, then were corrected. First instrumented long-message test timed out because its bubble was not materialized in LazyColumn;DB proved full content already stored. Final test preserves strict input read-back,composer-clear and bubble assertion, adds scroll to node and unique run marker. Final run PASS;PC receiver now handles unrelated receipts rather than failing after30events. No test disabled,ignored or lint suppressed.

## Layout/reconnect limits

Direct room reviewed at font1.0 and1.3;peer title and composer/send semantics remain. Status subtitle uses ellipsis at larger font;not a full accessibility review. Original font0.8 restored. No new DEV01 disconnected behavior during QA backend restart/reopen;fresh-register evidence remains Phase6B,not rerun without related change. DEV02 is not declared an accessibility defect from zero UIAutomator bounds alone.
