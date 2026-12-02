@echo off
rem ================================================================
rem Kiem thu hoi quy R-06: bo dem giao dich la cua tung the (phat hanh lai cho cung ma SV van ghi so duoc)
rem va nang cap CSDL cu (UNIQUE (ma_sv, bo_dem), chua co the_id).
rem   run-ledger-test.cmd             SQLite trong thu muc tam (khong can SQL Server)
rem   run-ledger-test.cmd sqlserver   SQL Server THAT, database RIENG the_so_gd_test: tu tao, chay xong tu xoa.
rem                                   KHONG dung toi the_sinh_vien; bai test tu choi database khong ket thuc bang _test.
rem                                   Doc host\app.local.properties (co mat khau sa, khong len git); khong co thi host\app.properties.
rem KHONG ghi de gi trong code\ (bien dich vao thu muc tam).
rem Can: JDK 8+ trong PATH, da chay host\tai-thu-vien.cmd.
rem File nay CO Y viet khong dau (cmd doc sai dong co chu tieng Viet sau chcp 65001).
rem ================================================================
setlocal
chcp 65001 >nul
cd /d "%~dp0"
set "OUT=%TEMP%\ledgertest-build"
if exist "%OUT%" rmdir /s /q "%OUT%"
mkdir "%OUT%"
if not exist host\lib\sqlite-jdbc-3.41.2.2.jar (
  echo Chua co thu vien - chay host\tai-thu-vien.cmd truoc
  exit /b 1
)
set "OPT="
set "TMPCFG=%TEMP%\sinhvien-ledger-sqlserver.properties"
set "SRC=host\app.properties"
if exist host\app.local.properties set "SRC=host\app.local.properties"
if /i "%~1"=="sqlserver" (
  powershell -NoProfile -Command "(Get-Content -Raw -Encoding UTF8 '%SRC%') -replace '(?i)databaseName=[A-Za-z0-9_]+','databaseName=the_so_gd_test' | Set-Content -Encoding UTF8 '%TMPCFG%'" || exit /b 1
  set "OPT=-Dtest.config=%TMPCFG%"
)
javac -nowarn -encoding UTF-8 -cp "host\lib\*" -d "%OUT%" applet\src\sinhvien\StudentCard.java host\src\sinhvien\host\*.java host\src\sinhvien\ui\*.java test\src\LedgerTest.java || exit /b 1
java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 %OPT% -cp "%OUT%;host\src;host\lib\*" LedgerTest
set RC=%ERRORLEVEL%
del "%TMPCFG%" >nul 2>&1
exit /b %RC%