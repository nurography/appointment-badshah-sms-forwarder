@echo off
setlocal enabledelayedexpansion
title Appointment Badshah - Auto Release
cd /d "%~dp0"

echo ====================================================
echo   Appointment Badshah SMS Forwarder - Auto Release
echo ====================================================
echo.

where git >nul 2>&1
if errorlevel 1 (
    echo [ERROR] Git is not installed or not in PATH.
    pause
    exit /b 1
)

echo [1/4] Changed files:
git status --short
echo.

set "COMMIT_MSG="
set /p "COMMIT_MSG=Update note (Enter = Update app): "
if "!COMMIT_MSG!"=="" set "COMMIT_MSG=Update app"

echo.
echo [2/4] Staging files...
git add .
if errorlevel 1 (
    echo [ERROR] git add failed!
    pause
    exit /b 1
)

git diff --cached --quiet
if errorlevel 1 (
    echo [3/4] Committing changes...
    git commit -m "!COMMIT_MSG!"
    if errorlevel 1 (
        echo [ERROR] git commit failed!
        pause
        exit /b 1
    )
) else (
    echo [3/4] No new file changes to commit. Checking push status...
)

echo [4/4] Pushing to GitHub (main)...
git push origin main
if errorlevel 1 (
    echo.
    echo [ERROR] git push failed! Check internet or GitHub login.
    pause
    exit /b 1
)

echo.
echo ====================================================
echo   DONE! GitHub Actions build has started.
echo   Wait ~4 min, then download APK from Releases:
echo   https://github.com/nurography/appointment-badshah-sms-forwarder/releases
echo ====================================================
echo.
set /p "OPEN_WEB=Open Releases page in browser? (y/n): "
if /i "!OPEN_WEB!"=="y" (
    start "" "https://github.com/nurography/appointment-badshah-sms-forwarder/releases"
)
pause
