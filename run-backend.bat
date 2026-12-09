@echo off
title Shopkart - Java Backend (Port 8080)
echo ========================================================
echo   Starting Shopkart Spring Boot Backend (8080)...
echo ========================================================
cd /d "%~dp0backend"
java -jar target\ecommerce-app-1.0.0.jar
pause

