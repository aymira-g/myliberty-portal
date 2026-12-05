@echo off
title MyLiberty Portal - Virtual Android Phone
echo Starting your virtual Android phone (clean boot + compatible graphics)...
echo Please wait ~30-60 seconds for Android to start up.
echo.
start "" "%LOCALAPPDATA%\Android\Sdk\emulator\emulator.exe" -avd medium_phone -no-audio -no-snapshot-load -gpu swiftshader_indirect
"%LOCALAPPDATA%\Android\Sdk\platform-tools\adb.exe" wait-for-device
:waitboot
for /f "delims=" %%i in ('"%LOCALAPPDATA%\Android\Sdk\platform-tools\adb.exe" shell getprop sys.boot_completed 2^>nul') do set BOOT=%%i
if not "%BOOT%"=="1" (
    timeout /t 2 /nobreak >nul
    goto waitboot
)
echo Installing the latest MyLiberty Portal APK...
"%LOCALAPPDATA%\Android\Sdk\platform-tools\adb.exe" install -r "%~dp0app\build\outputs\apk\debug\app-debug.apk"
echo Launching MyLiberty Portal...
"%LOCALAPPDATA%\Android\Sdk\platform-tools\adb.exe" shell am start -n com.myliberty.portal/.MainActivity
echo Done! You can minimize this black window and use the phone.
pause
