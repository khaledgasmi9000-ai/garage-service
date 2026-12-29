@echo off
rem Demo: plays the end of a month for the company Medina Taxi. Its monthly invoice arrives about three minutes later.
setlocal
cd /d "%~dp0.."
call "%~dp0lib\docker-check.bat" || goto end
node infra\demo-month-end.mjs
:end
pause
