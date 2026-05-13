@echo off
setlocal

cd /d "%~dp0"

where docker >nul 2>nul
if errorlevel 1 (
    echo Docker is not installed or is not available on PATH.
    echo Install Docker Desktop, or run run-demo.bat with Java 17+ installed.
    exit /b 1
)

if "%DEMO_PORT%"=="" set "DEMO_PORT=8080"

echo Starting fitness-sync demo in Docker on http://localhost:%DEMO_PORT%
echo Use set DEMO_PORT=8081 before running this script if port 8080 is already busy.

docker compose version >nul 2>nul
if errorlevel 1 (
    docker build -f sync-demo-app/Dockerfile -t fitness-sync-demo .
    docker run --rm -p %DEMO_PORT%:8080 fitness-sync-demo
) else (
    docker compose up --build sync-demo-app
)
