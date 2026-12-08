@echo off
title MyLiberty Portal — Visual Maker-Checker Workflow Designer
cd /d "%~dp0"

where node >nul 2>nul
if %errorlevel% neq 0 (
  echo.
  echo [ERROR] Node.js was not found on this PC.
  echo Please install Node.js ^(free^) or ask your assistant for help.
  pause
  exit /b 1
)

echo.
echo Starting MyLiberty Visual Maker-Checker Workflow Designer...
echo Opening your browser at http://localhost:4173 ...
echo.

start "" cmd /c "timeout /t 1 /nobreak >nul && start http://localhost:4173"
node "scripts\workflow-designer\server.mjs"

if %errorlevel% neq 0 (
  echo.
  echo The designer exited unexpectedly.
  pause
)
