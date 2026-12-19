@echo off
rem Compatibility entry point: now launches MySQL, the app, and the public tunnel together.
call "%~dp0start-demo.cmd" %*
exit /b %errorlevel%
