@echo off
chcp 65001 >nul
powershell.exe -NoLogo -NoProfile -ExecutionPolicy Bypass -File "%~dp0scripts\Start-Qa.ps1"
set "qaExit=%ERRORLEVEL%"
echo.
if not "%qaExit%"=="0" echo QA CHUA SAN SANG - doc thong bao loi o tren.
pause
exit /b %qaExit%
