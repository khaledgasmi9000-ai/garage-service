@echo off
rem Runs every automatic test. Docker must run. The data of the platform is not touched.
setlocal
cd /d "%~dp0.."
call "%~dp0lib\docker-check.bat" || goto end
set "FAILED="
for %%s in (workshop-service inventory-service billing-service notification-service gateway eureka-server) do (
  echo.
  echo === %%s
  pushd "backend\%%s"
  call .\mvnw.cmd -q -B test || call set "FAILED=%%FAILED%% %%s"
  popd
)
echo.
echo === frontend
pushd frontend
call npm test -- --watch=false || call set "FAILED=%%FAILED%% frontend"
popd
echo.
if defined FAILED (echo FAILED:%FAILED%) else (echo All tests pass.)
:end
pause
