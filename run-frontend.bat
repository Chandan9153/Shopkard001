@echo off
title ShopKart - React Frontend (Port 3000)
echo ========================================================
echo   Starting ShopKart React Frontend (3000)...
echo ========================================================
cd /d "%~dp0frontend"
call npm.cmd run dev -- --host 0.0.0.0 --port 3000
pause

