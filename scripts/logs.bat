@echo off
rem Follows the log of one service. Ctrl+C to stop: logs.bat workshop-service
setlocal
cd /d "%~dp0.."
call "%~dp0lib\docker-check.bat" || goto end
call "%~dp0lib\pick-service.bat" %1 || goto end
docker compose logs -f --tail 100 %SERVICE%
:end
pause
