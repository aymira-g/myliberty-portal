@echo off
title MyLiberty Portal - Automated End-to-End (E2E) Sandbox Test
cd /d e:\myliberty-portal

echo ====================================================================
echo   MyLiberty Portal - Automated End-to-End (E2E) Sandbox Test
echo   Runs ALL 5 Role Flows against Local Auth + Firestore Emulators
echo   (Your REAL live database myliberty-portal-gtlo is NEVER touched!)
echo ====================================================================
echo.

npx -y firebase-tools@latest emulators:exec --only auth,firestore --project myliberty-portal-gtlo "node --test rules-tests/e2e.sandbox.test.mjs"
echo.
if %ERRORLEVEL% EQU 0 (
    echo [SUCCESS] ALL 5 END-TO-END FLOWS PASSED!
) else (
    echo [FAILED] One or more E2E flows failed. Review the output above.
)
echo.
pause
