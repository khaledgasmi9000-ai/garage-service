@echo off
rem Checks a running platform: sign-in, roles and refused tokens. Changes nothing.
setlocal
cd /d "%~dp0.."
node infra\smoke-test.mjs
pause
