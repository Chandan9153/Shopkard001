@echo off
title ShopKart E-Commerce Launcher
echo ========================================================
echo   Starting ShopKart Full-Stack Platform...
echo ========================================================
echo 1. Launching Dev Test Mail Inbox (SMTP 1025 / Web http://localhost:8025)
start "ShopKart Dev Mail Inbox" cmd /k "%~dp0run-mail-inbox.bat"

timeout /t 2 /nobreak >nul

echo 2. Launching Backend on http://localhost:8080
start "ShopKart Backend" cmd /k "%~dp0run-backend.bat"

timeout /t 3 /nobreak >nul

echo 3. Launching Frontend on http://localhost:3000
start "ShopKart Frontend" cmd /k "%~dp0run-frontend.bat"

timeout /t 3 /nobreak >nul
echo.
echo ========================================================
echo   Both servers launched!
echo   Opening http://localhost:3000 in your browser...
echo ========================================================
start http://localhost:3000

