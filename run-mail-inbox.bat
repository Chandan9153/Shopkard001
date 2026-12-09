@echo off
title Shopkart - Dev Mail Inbox (SMTP 1025 / Web 8025)
echo ========================================================
echo   Starting Shopkart Local Test Mail Inbox (8025)...
echo ========================================================
cd /d "%~dp0"
node tools\dev-mail-inbox.mjs
pause
