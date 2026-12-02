@echo off
setlocal
cd /d "%~dp0"
set "EBIKE_JAVA=javaw"
if defined JAVA_HOME set "EBIKE_JAVA=%JAVA_HOME%\bin\javaw.exe"
if not defined JAVA_HOME (
  for /d %%J in ("%ProgramFiles%\Java\jdk*") do if exist "%%~fJ\bin\javaw.exe" set "EBIKE_JAVA=%%~fJ\bin\javaw.exe"
)
if not exist velo-app.jar (
  powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0build.ps1"
  if errorlevel 1 (
    pause
    exit /b 1
  )
)
start "" "%EBIKE_JAVA%" -Dfile.encoding=UTF-8 -cp "velo-app.jar;lib/*" com.ebike.Main --gui
