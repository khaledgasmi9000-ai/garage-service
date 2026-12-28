@echo off
rem Stops everything, then starts it again in the right order. The data is kept, but the test inbox is emptied.
setlocal
cd /d "%~dp0.."
call "%~dp0lib\docker-check.bat" || goto end
docker compose stop && docker compose up -d --wait
if errorlevel 1 (echo. & echo Something went wrong: read the messages above.) else (echo. & echo Ready: http://localhost:4200)
:end
pause
