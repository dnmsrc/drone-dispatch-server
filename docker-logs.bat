@echo off
rem Tail container logs. Default: mysql. Pass a service name to switch:
rem   docker-logs.bat server
setlocal
set "PATH=D:\environment\docker\resources\bin;%PATH%"
cd /d "%~dp0"
set "SVC=%*"
if "%SVC%"=="" set "SVC=mysql"
docker-compose.exe -f docker-compose.yml --profile container logs -f %SVC%