@echo off
setlocal
chcp 65001 >nul
cd /d "%~dp0"
if "%~1"=="" (
  call "%~dp0start-gui.cmd"
  exit /b
)
set "EBIKE_JAVA=java"
if defined JAVA_HOME set "EBIKE_JAVA=%JAVA_HOME%\bin\java.exe"
if not defined JAVA_HOME (
  for /d %%J in ("%ProgramFiles%\Java\jdk*") do if exist "%%~fJ\bin\java.exe" set "EBIKE_JAVA=%%~fJ\bin\java.exe"
)
if not exist velo-app.jar (
  powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0build.ps1"
  if errorlevel 1 exit /b 1
)
"%EBIKE_JAVA%" -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8 -cp "velo-app.jar;lib/*" com.ebike.Main %*
set "EBIKE_EXIT=%ERRORLEVEL%"
exit /b %EBIKE_EXIT%
