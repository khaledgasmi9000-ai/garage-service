@echo off
rem Work: runs only MySQL, RabbitMQ, Keycloak, Eureka and Mailpit in Docker. Start the rest with dev-run.bat.
setlocal
cd /d "%~dp0.."
call "%~dp0lib\docker-check.bat" || goto end
docker compose stop frontend gateway workshop-service inventory-service billing-service notification-service && docker compose up -d --wait mysql rabbitmq keycloak eureka-server mailpit
if errorlevel 1 (echo. & echo Something went wrong: read the messages above.) else (echo. & echo Ready. Start each part you need with dev-run.bat, and go back with start-all.bat.)
:end
pause
