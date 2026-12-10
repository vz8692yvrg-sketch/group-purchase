@echo off
setlocal
cd /d "%~dp0"
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0scripts\app.ps1" status %*
set "RC=%ERRORLEVEL%"
echo.
pause
endlocal
exit /b %RC%
