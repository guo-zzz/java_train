@echo off
powershell.exe -NoLogo -NoProfile -ExecutionPolicy Bypass -File "%~dp0public-stop.ps1" %*
exit /b %errorlevel%
