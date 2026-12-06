@echo off
title MyLiberty Portal - Local Firebase Sandbox (Safe E2E Testing)
cd /d e:\myliberty-portal

echo ====================================================================
echo   MyLiberty Portal - Local Firebase Sandbox (100%% Safe / $0)
echo ====================================================================
echo.
echo   Your REAL live database (myliberty-portal-gtlo) is NOT touched!
echo   When you close this window, all fake sandbox test data disappears.
echo.
echo   Connecting from Android Virtual Phone?  Use IP:  10.0.2.2
echo   Connecting from your real Android phone on the same Wi-Fi?
echo   Use one of your PC's Wi-Fi IPv4 addresses below:
echo.
powershell -NoProfile -Command "Get-NetIPAddress -AddressFamily IPv4 | Where-Object { $_.IPAddress -notlike '127.*' -and $_.IPAddress -notlike '169.254.*' } | Select-Object -ExpandProperty IPAddress | ForEach-Object { '     -> ' + $_ }"
echo.
echo   Opening Emulator Dashboard at http://localhost:4000 ...
echo ====================================================================
echo.

start "" /b cmd /c "timeout /t 4 /nobreak >nul && node scripts\seed-local-sandbox.mjs && start http://localhost:4000"
npx -y firebase-tools@latest emulators:start --only auth,firestore --project myliberty-portal-gtlo
pause
