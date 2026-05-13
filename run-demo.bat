@echo off
setlocal

cd /d "%~dp0"

where java >nul 2>nul
if errorlevel 1 (
    echo Java is not installed or is not available on PATH.
    echo Use run-demo-docker.bat to run the demo without local Java/Gradle.
    exit /b 1
)

if "%DEMO_PORT%"=="" set "DEMO_PORT=8080"

echo Starting fitness-sync demo on http://localhost:%DEMO_PORT%
echo Use set DEMO_PORT=8081 before running this script if port 8080 is already busy.

call gradlew.bat --no-daemon --console=plain :sync-demo-app:run -PdemoPort=%DEMO_PORT%
