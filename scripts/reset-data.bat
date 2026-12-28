@echo off
rem ERASES all the data, then starts again with the demo data. Asks first.
setlocal
cd /d "%~dp0.."
call "%~dp0lib\docker-check.bat" || goto end
echo This ERASES all the data of the platform: visits, repairs, invoices, stock and emails.
echo It then loads the demo data again. It takes a few minutes.
echo.
set "ANSWER="
set /p "ANSWER=Type ERASE to continue: "
if not "%ANSWER%"=="ERASE" (
  echo Nothing was changed.
  goto end
)
docker compose down -v && docker compose up -d --wait && node infra\demo-data.mjs
if errorlevel 1 (echo. & echo Something went wrong: read the messages above.) else (echo. & echo Ready, with clean demo data: http://localhost:4200)
:end
pause
