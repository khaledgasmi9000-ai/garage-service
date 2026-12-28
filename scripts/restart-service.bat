@echo off
rem Restarts one service: restart-service.bat gateway
setlocal
cd /d "%~dp0.."
call "%~dp0lib\docker-check.bat" || goto end
call "%~dp0lib\pick-service.bat" %1 || goto end
docker compose stop %SERVICE% && docker compose up -d --wait %SERVICE%
if errorlevel 1 (echo. & echo Something went wrong: read the messages above.) else (echo. & echo %SERVICE% is running.)
:end
pause
