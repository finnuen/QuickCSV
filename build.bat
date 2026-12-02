@echo off
rem Builds QuickCSV. One command, from a clean clone, ending with the APK path.
rem
rem   build.bat                 bump the version, run the tests, build the release APK
rem   build.bat --keep-version  build the version already in version.txt
rem   build.bat --version 1.4   build as 1.4 and remember that
rem
rem The version lives in version.txt and is written here, never by hand. It is bumped
rem before the build (so the APK, versionName and versionCode all agree) and put back
rem if the build fails.

setlocal enabledelayedexpansion
cd /d "%~dp0"

if not defined JAVA_HOME set "JAVA_HOME=%LOCALAPPDATA%\Programs\jdk21"
if not defined ANDROID_HOME set "ANDROID_HOME=E:\Android\Sdk"
if not defined ANDROID_SDK_ROOT set "ANDROID_SDK_ROOT=%ANDROID_HOME%"

if not exist "%JAVA_HOME%\bin\java.exe" (
  echo [build] Java not found at "%JAVA_HOME%". Set JAVA_HOME and run again.
  exit /b 1
)
if not exist "%ANDROID_HOME%\platform-tools\adb.exe" (
  echo [build] Android SDK not found at "%ANDROID_HOME%". Set ANDROID_HOME and run again.
  exit /b 1
)
if not exist "keystore.properties" (
  echo [build] keystore.properties is missing.
  echo [build] A release APK must be signed with this project's key: without it Gradle would
  echo [build] fall back to the debug key, and that APK could never be updated over.
  echo [build] For a test build run: gradlew.bat assembleDebug
  exit /b 1
)

set "KEEP="
set "WANTED="

:parse
if "%~1"=="" goto parsed
if /i "%~1"=="--keep-version" set "KEEP=1"
if /i "%~1"=="--version" (
  set "WANTED=%~2"
  shift
)
shift
goto parse
:parsed

set /p CURRENT=<version.txt
set "CURRENT=%CURRENT: =%"
set "ORIGINAL=%CURRENT%"

if defined WANTED (
  set "NEW=%WANTED%"
) else if defined KEEP (
  set "NEW=%CURRENT%"
) else (
  for /f "tokens=1,2 delims=." %%a in ("%CURRENT%") do (
    set /a NEXT=%%b+1
    set "NEW=%%a.!NEXT!"
  )
)

echo [build] QuickCSV %NEW% ^(was %CURRENT%^)
> version.txt echo %NEW%

call gradlew.bat --no-daemon test assembleRelease
if errorlevel 1 (
  > version.txt echo %ORIGINAL%
  echo [build] Build failed. version.txt is back at %ORIGINAL%.
  exit /b 1
)

set "APK=app\build\outputs\apk\release\app-release.apk"
if not exist "%APK%" (
  > version.txt echo %ORIGINAL%
  echo [build] Gradle finished but produced no APK.
  exit /b 1
)

if not exist "build" mkdir "build"
copy /y "%APK%" "build\QuickCSV_v%NEW%.apk" >nul
if errorlevel 1 (
  echo [build] Could not copy the APK into build\.
  exit /b 1
)

echo.
echo [build] %CD%\build\QuickCSV_v%NEW%.apk
endlocal
