@echo off
setlocal
cd /d "%~dp0"
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0scripts\app.ps1" stop %*
set "RC=%ERRORLEVEL%"
echo.
if not "%RC%"=="0" echo [x] stop failed with exit code %RC%.
pause
endlocal
exit /b %RC%
