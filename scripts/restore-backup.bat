@echo off
rem Puts the databases back as they were in a backup. Asks first: restore-backup.bat garage_2026-12-28_020000.sql.gz
setlocal
cd /d "%~dp0.."
call "%~dp0lib\docker-check.bat" || goto end
set "FILE=%~1"
if not defined FILE (
  echo Backups, oldest first:
  echo.
  docker compose exec -T backup ls /backups
  echo.
  set /p "FILE=Name of the backup to restore: "
)
if not defined FILE goto end
echo.
echo This replaces ALL the present data with the content of %FILE%.
echo What was done since that backup disappears. The present state is saved first, as one more backup.
echo.
set "ANSWER="
set /p "ANSWER=Type RESTORE to continue: "
if not "%ANSWER%"=="RESTORE" (
  echo Nothing was changed.
  goto end
)
rem Nobody may write during the restore.
docker compose stop frontend gateway workshop-service inventory-service billing-service notification-service keycloak
docker compose exec -T backup bash /backup.sh restore "%FILE%"
set "RESULT=%errorlevel%"
if "%RESULT%"=="3" (
  rem Older than the Billing service: starts the platform too.
  node infra\move-invoices.mjs
  goto done
)
docker compose up -d --wait
if not "%RESULT%"=="0" (
  echo.
  echo The restore did not succeed: read the messages above.
  goto end
)
rem A comment line keeps the result of the last command.
:done
if errorlevel 1 (echo. & echo Something went wrong: read the messages above.) else (echo. & echo Restored, and the platform is running again.)
:end
pause
