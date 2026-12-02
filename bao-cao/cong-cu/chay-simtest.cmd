@echo off
rem Chay rieng bo SimTest (49 kich ban, the gia lap jCardSim + SQLite) ma KHONG ghi de gi trong code\ (bien dich vao thu muc tam).
rem Khac code\run-test.cmd: khong chay UiShots nen khong ghi de 14 anh trong code\test\anh-giao-dien.
rem Can: JDK 8 tro len trong PATH, da chay code\host\tai-thu-vien.cmd.
rem Dung: chay-simtest.cmd          in toan bo ket qua 49 kich ban
rem       chay-simtest.cmd eeprom   chi in cac dong soi EEPROM (da ma hoa AES, PIN chi con ban bam) va dong tong ket
rem File nay CO Y viet khong dau.
setlocal
chcp 65001 >nul
pushd "%~dp0..\..\code"
set "OUT=%TEMP%\simtest-build"
if exist "%OUT%" rmdir /s /q "%OUT%"
mkdir "%OUT%"
if not exist host\lib\jcardsim-2.2.2.jar (
  echo Chua co thu vien - chay code\host\tai-thu-vien.cmd truoc
  popd
  exit /b 1
)
javac -nowarn -encoding UTF-8 -cp "host\lib\*" -d "%OUT%" applet\src\sinhvien\StudentCard.java host\src\sinhvien\host\*.java host\src\sinhvien\ui\*.java test\src\SimTest.java || (popd & exit /b 1)
if "%~1"=="" (
  java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -cp "%OUT%;host\src;host\lib\*" SimTest
) else (
  rem tham so "eeprom": chi in cac dong soi bo nho EEPROM va dong tong ket
  java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -cp "%OUT%;host\src;host\lib\*" SimTest | findstr /c:"EEPROM" /c:"OwnerPIN" /c:"49 K"
)
popd
exit /b %ERRORLEVEL%