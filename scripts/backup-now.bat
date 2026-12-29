@echo off
rem Makes a backup of the databases at once. A daily one is made automatically.
setlocal
cd /d "%~dp0.."
call "%~dp0lib\docker-check.bat" || goto end
docker compose exec -T backup bash /backup.sh now
if errorlevel 1 (echo. & echo Something went wrong: read the messages above.) else (echo. & echo Done. By default, the files are in the backups folder.)
:end
pause
