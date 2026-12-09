@echo off
title Shopkart - React Frontend (Port 3000)
echo ========================================================
echo   Starting Shopkart React Frontend (3000)...
echo ========================================================
cd /d "%~dp0frontend"
call npm.cmd run dev -- --host 0.0.0.0 --port 3000
pause

