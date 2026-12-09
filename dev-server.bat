@echo off
rem Daily dev entry: ensure the MySQL container is up, then run the backend
rem locally with the dev profile (pom sets dev as the default profile).
rem Stop with Ctrl+C. Never builds or runs the backend inside Docker.
setlocal
set "PATH=D:\environment\maven\bin;D:\environment\jdk21\bin;D:\environment\docker\resources\bin;%PATH%"
cd /d "%~dp0"
echo [INFO] ensuring mysql container is up ...
docker-compose.exe -f docker-compose.yml up -d mysql
if errorlevel 1 goto error
echo [INFO] starting backend, profile=dev, port=8080, Ctrl+C to stop ...
call mvn spring-boot:run
exit /b %errorlevel%
:error
echo [ERROR] mysql failed to start, see log above
pause
exit /b 1