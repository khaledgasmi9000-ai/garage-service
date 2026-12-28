@echo off
rem Shows which containers run.
setlocal
cd /d "%~dp0.."
call "%~dp0lib\docker-check.bat" || goto end
docker compose ps -a --format "table {{.Service}}\t{{.Status}}"
:end
pause
