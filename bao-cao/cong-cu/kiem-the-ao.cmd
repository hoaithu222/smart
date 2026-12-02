@echo off
rem Kiem tra duong truyen PC/SC toi the ao JCIDE (JCIDE phai dang Run, da danh dau Enable PCSC Interface).
rem Dung dung cach phan mem bao cao ket noi: connect("T=0"), SELECT applet, GET_STATUS.
rem Can javac/java (JDK 8 tro len) trong PATH hoac JAVA_HOME.
rem Dung: kiem-the-ao.cmd [phan-ten-dau-doc] [AID-hex]
rem File nay CO Y viet khong dau.
setlocal
set "JAVAC=javac"
set "JAVA=java"
if defined JAVA_HOME if exist "%JAVA_HOME%\bin\javac.exe" set "JAVAC=%JAVA_HOME%\bin\javac.exe" & set "JAVA=%JAVA_HOME%\bin\java.exe"
set "OUT=%TEMP%\kiem-the-ao"
if not exist "%OUT%" mkdir "%OUT%"
"%JAVAC%" -nowarn -encoding UTF-8 -d "%OUT%" "%~dp0KiemTheAo.java" || exit /b 2
"%JAVA%" -cp "%OUT%" KiemTheAo %*
exit /b %ERRORLEVEL%
