@echo off
rem Used by the other scripts: puts the name of a service in SERVICE. Takes it from the command line, or asks.
set "SERVICE="
if not "%~1"=="" (
  for %%s in (frontend gateway workshop-service inventory-service billing-service notification-service eureka-server keycloak rabbitmq mysql mailpit backup) do if /i "%~1"=="%%s" set "SERVICE=%%s"
) else (
  echo   1  frontend
  echo   2  gateway
  echo   3  workshop-service
  echo   4  inventory-service
  echo   5  notification-service
  echo   6  keycloak
  echo   7  rabbitmq
  echo   8  mysql
  echo   9  mailpit
  echo   0  backup
  echo   B  billing-service
  echo   E  eureka-server
  echo.
  choice /c 1234567890be /n /m "Which service? "
  call :name
)
if defined SERVICE exit /b 0
echo Unknown service. Use one of: frontend, gateway, workshop-service, inventory-service, billing-service, notification-service, eureka-server, keycloak, rabbitmq, mysql, mailpit, backup
exit /b 1

:name
if %errorlevel%==1 set "SERVICE=frontend"
if %errorlevel%==2 set "SERVICE=gateway"
if %errorlevel%==3 set "SERVICE=workshop-service"
if %errorlevel%==4 set "SERVICE=inventory-service"
if %errorlevel%==5 set "SERVICE=notification-service"
if %errorlevel%==6 set "SERVICE=keycloak"
if %errorlevel%==7 set "SERVICE=rabbitmq"
if %errorlevel%==8 set "SERVICE=mysql"
if %errorlevel%==9 set "SERVICE=mailpit"
if %errorlevel%==10 set "SERVICE=backup"
if %errorlevel%==11 set "SERVICE=billing-service"
if %errorlevel%==12 set "SERVICE=eureka-server"
exit /b 0
