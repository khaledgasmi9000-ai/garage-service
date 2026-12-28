@echo off
rem Work: runs one part from its source code, in this window. Ctrl+C to stop: dev-run.bat gateway
setlocal
cd /d "%~dp0.."
call "%~dp0lib\docker-check.bat" || goto end
call "%~dp0lib\pick-service.bat" %1 || goto end
if %SERVICE%==frontend (
  docker compose stop frontend
  cd frontend
  call npm start
  goto end
)
if not exist "backend\%SERVICE%\mvnw.cmd" (
  echo %SERVICE% has no source code here. Use start-service.bat.
  goto end
)
docker compose stop %SERVICE%
cd "backend\%SERVICE%"
call .\mvnw.cmd spring-boot:run
:end
pause
