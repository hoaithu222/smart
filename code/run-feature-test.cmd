@echo off
rem ================================================================
rem Kiem thu cac tinh nang theo yeu cau cua co (buoi 16/12/2026) - FeatureTest.java:
rem   PIN mac dinh + bat doi PIN lan dau (SW 6986), khoa PIN sau 3 lan sai, PBKDF2,
rem   escrow (admin cap lai PIN, du lieu cu van giai ma duoc), so the co quy tac,
rem   kiem du lieu (ngay sinh, SDT, email, CCCD, anh), truong chi luu CSDL, anh ma hoa trong CSDL,
rem   ma tran phan quyen.
rem Chay tren the gia lap jCardSim + SQLite trong thu muc tam: khong can JCIDE, khong dung SQL Server.
rem KHONG ghi de gi trong code\ (bien dich vao thu muc tam).
rem Can: JDK 8+ trong PATH, da chay host\tai-thu-vien.cmd.
rem File nay CO Y viet khong dau (cmd sau chcp 65001 doc sai dong co chu Viet).
rem ================================================================
setlocal
chcp 65001 >nul
cd /d "%~dp0"
if not exist host\lib\jcardsim-2.2.2.jar (
  echo Chua co thu vien - chay host\tai-thu-vien.cmd truoc
  exit /b 1
)
set "OUT=%TEMP%\featuretest-build"
if exist "%OUT%" rmdir /s /q "%OUT%"
mkdir "%OUT%"
javac -nowarn -encoding UTF-8 -cp "host\lib\*" -d "%OUT%" applet\src\sinhvien\StudentCard.java host\src\sinhvien\host\*.java test\src\SimTest.java test\src\FeatureTest.java || exit /b 1
java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -cp "%OUT%;host\src;host\lib\*" FeatureTest
exit /b %ERRORLEVEL%
