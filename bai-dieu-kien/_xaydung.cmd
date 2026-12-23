@echo off
rem Tim JDK 8 (uu tien ban di kem JavaCardKit) roi chay cong-cu\XayDung.java. File viet khong dau co y.
setlocal
chcp 65001 >nul
cd /d "%~dp0"
set "JH="
if exist "C:\JavaCardKit\JDK\bin\javac.exe" set "JH=C:\JavaCardKit\JDK"
if not defined JH if exist "C:\JavaCardKit\SDK\Tools\jdk\bin\javac.exe" set "JH=C:\JavaCardKit\SDK\Tools\jdk"
if not defined JH if exist "%JAVA_HOME%\bin\javac.exe" set "JH=%JAVA_HOME%"
if not defined JH (
  echo Khong thay JDK 8. Dat JAVA_HOME tro toi JDK 8 roi chay lai.
  exit /b 1
)
if not exist build\xaydung mkdir build\xaydung
"%JH%\bin\javac.exe" -nowarn -encoding UTF-8 -d build\xaydung cong-cu\XayDung.java ..\thuc-hanh\cong-cu\src\thuchanh\CauHinh.java ..\thuc-hanh\cong-cu\src\thuchanh\Hex.java
if errorlevel 1 exit /b 1
"%JH%\bin\java.exe" -Dfile.encoding=UTF-8 -cp build\xaydung XayDung %*
