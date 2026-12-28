@echo off
rem Stops the whole platform. The data is kept, but the test inbox is emptied.
setlocal
cd /d "%~dp0.."
call "%~dp0lib\docker-check.bat" || goto end
docker compose stop
if errorlevel 1 (echo. & echo Something went wrong: read the messages above.) else (echo. & echo Stopped. Your data is kept.)
:end
pause
