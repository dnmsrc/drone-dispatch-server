@echo off
setlocal
set "PATH=D:\environment\docker\resources\bin;%PATH%"
cd /d "%~dp0"
docker-compose.exe -f docker-compose.yml down
