@echo off
title Campus Loop Public Demo
powershell.exe -NoLogo -NoProfile -ExecutionPolicy Bypass -File "%~dp0start-demo.ps1" %*
if errorlevel 1 (
  echo.
  echo Start failed. Read the error above and check the log files under D:\dsh\_ui_runtime\public.
  pause
)
