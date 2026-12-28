@echo off
rem Builds one service again after a change in its code, then starts it: rebuild-service.bat frontend
setlocal
cd /d "%~dp0.."
call "%~dp0lib\docker-check.bat" || goto end
call "%~dp0lib\pick-service.bat" %1 || goto end
docker compose up -d --build --wait %SERVICE%
if errorlevel 1 (echo. & echo Something went wrong: read the messages above.) else (echo. & echo %SERVICE% runs the new version.)
:end
pause
