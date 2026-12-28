@echo off
rem Demo: starts RabbitMQ again. The waiting events leave within a minute.
setlocal
cd /d "%~dp0.."
call "%~dp0lib\docker-check.bat" || goto end
docker compose up -d --wait rabbitmq
if errorlevel 1 (echo. & echo Something went wrong: read the messages above.) else (echo. & echo RabbitMQ is back. The waiting repairs move on within a minute.)
:end
pause
