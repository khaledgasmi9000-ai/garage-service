@echo off
rem Opens the pages used during the demo in the browser.
setlocal
cd /d "%~dp0.."
start "" http://localhost:4200
start "" http://localhost:4200/staff
start "" http://localhost:8025
start "" http://localhost:8080/api/docs
start "" http://localhost:8761
start "" http://localhost:15672
