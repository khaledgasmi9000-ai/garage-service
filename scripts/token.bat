@echo off
rem Copies an access token to the clipboard, for the API page: token.bat leila
setlocal
cd /d "%~dp0.."
set "NAME=%~1"
if not defined NAME (
  echo   1  sami   mechanic
  echo   2  nour   mechanic
  echo   3  leila  manager
  echo   4  karim  admin
  echo.
  choice /c 1234 /n /m "Token for which user? "
  call :name
)
set "TOKEN="
for /f "delims=" %%t in ('node infra\token.mjs %NAME%') do set "TOKEN=%%t"
if not defined TOKEN (
  echo No token. Is the platform running, and is the user one of sami, nour, leila, karim?
  goto end
)
<nul set /p "=%TOKEN%" | clip
echo Token of %NAME% copied. It lasts 5 minutes.
echo Paste it in the Authorize window of http://localhost:8080/api/docs
goto end

:name
if %errorlevel%==1 set "NAME=sami"
if %errorlevel%==2 set "NAME=nour"
if %errorlevel%==3 set "NAME=leila"
if %errorlevel%==4 set "NAME=karim"
exit /b 0

:end
pause
