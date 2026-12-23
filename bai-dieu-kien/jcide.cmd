@echo off
rem Tao, mo va kiem du an JCIDE cho 5 bai (JCKit 7.x). Xem README.md
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0cong-cu\jcide.ps1" %*
