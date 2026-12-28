@echo off
rem Starts the whole platform and waits until it answers.
setlocal
cd /d "%~dp0.."
call "%~dp0lib\docker-check.bat" || goto end
docker compose up -d --wait
if errorlevel 1 (echo. & echo Something went wrong: read the messages above.) else (echo. & echo Ready: http://localhost:4200)
:end
pause
