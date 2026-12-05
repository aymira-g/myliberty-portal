@echo off
title MyLiberty Portal - Automated Health & Drift Audit
powershell -ExecutionPolicy Bypass -File "%~dp0scripts\run-audit.ps1"
echo.
pause
