@echo off
rem ================================================================
rem Kiem thu cap the hang loat, them sinh vien, file CSV va canh bao the khoa (BatchLockTest.java).
rem Chay tren the gia lap jCardSim + SQLite trong thu muc tam: khong can JCIDE, khong dung SQL Server.
rem   run-batch-test.cmd              chi kiem tra
rem   run-batch-test.cmd <thu muc>    kem anh giao dien (ve ngoai man hinh, khong mo cua so)
rem KHONG ghi de gi trong code\ (bien dich vao thu muc tam).
rem Can: JDK 8+ trong PATH, da chay host\tai-thu-vien.cmd.
rem File nay CO Y viet khong dau (cmd sau chcp 65001 doc sai dong co chu Viet).
rem ================================================================
setlocal
chcp 65001 >nul
set "SHOTS="
if not "%~1"=="" set "SHOTS=%~f1"
cd /d "%~dp0"
if not exist host\lib\jcardsim-2.2.2.jar (
  echo Chua co thu vien - chay host\tai-thu-vien.cmd truoc
  exit /b 1
)
set "OUT=%TEMP%\batchtest-build"
if exist "%OUT%" rmdir /s /q "%OUT%"
mkdir "%OUT%"
javac -nowarn -encoding UTF-8 -cp "host\lib\*" -d "%OUT%" applet\src\sinhvien\StudentCard.java host\src\sinhvien\host\*.java host\src\sinhvien\ui\*.java test\src\sinhvien\ui\UiShots.java test\src\sinhvien\ui\BatchLockTest.java || exit /b 1
java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -cp "%OUT%;host\src;host\lib\*" sinhvien.ui.BatchLockTest %SHOTS%
exit /b %ERRORLEVEL%
