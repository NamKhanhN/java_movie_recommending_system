@echo off
setlocal
cd /d "%~dp0"

where javac >nul 2>nul
if errorlevel 1 (
    echo Java JDK 21 or newer is needed. Get it from https://adoptium.net
    pause
    exit /b 1
)

javac -encoding UTF-8 -d out src\movierec\*.java
if errorlevel 1 (
    pause
    exit /b 1
)

start "" javaw -cp "out;resources" movierec.App
