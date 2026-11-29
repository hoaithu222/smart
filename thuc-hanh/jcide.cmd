@echo off
rem Cau hinh va chay lai tung bai thuc hanh tren JCIDE. Xem JCIDE-chay-tung-bai.md
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0cong-cu\jcide\jcide.ps1" %*
