@echo off
rem Demo: stops RabbitMQ. The site keeps working, and the events wait in the database.
setlocal
cd /d "%~dp0.."
call "%~dp0lib\docker-check.bat" || goto end
docker compose stop rabbitmq
if errorlevel 1 (echo. & echo Something went wrong: read the messages above.) else (echo. & echo RabbitMQ is stopped. New repairs stay at "Checking stock".)
:end
pause
