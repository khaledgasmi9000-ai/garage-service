@echo off
rem Shows the RabbitMQ queues. A message in a .dlq queue is an event that failed three times.
setlocal
cd /d "%~dp0.."
call "%~dp0lib\docker-check.bat" || goto end
docker compose exec -T rabbitmq rabbitmqctl list_queues -q name messages consumers
:end
pause
