@echo off
rem Start ONLY the MySQL container used as the dev database.
rem The backend itself must run locally with the dev profile (see dev-server.bat).
setlocal
set "PATH=D:\environment\docker\resources\bin;%PATH%"
cd /d "%~dp0"
echo [INFO] starting mysql container ...
docker-compose.exe -f docker-compose.yml up -d mysql
if errorlevel 1 goto error
docker-compose.exe -f docker-compose.yml ps
exit /b 0
:error
echo [ERROR] mysql startup failed, see log above
pause
exit /b 1