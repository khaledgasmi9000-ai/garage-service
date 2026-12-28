@echo off
rem Used by the other scripts: stops them when Docker is not running.
docker info >nul 2>&1 && exit /b 0
echo Docker is not running. Start Docker Desktop, wait until it is ready, then try again.
exit /b 1
