@echo off
setlocal EnableExtensions

set "ROOT_DIR=%~dp0"
cd /d "%ROOT_DIR%"

echo ============================================================
echo  PlacementCopilot - Local Stack Shutdown
echo ============================================================

echo [INFO] Closing PlacementCopilot Backend and Frontend windows...
taskkill /FI "WINDOWTITLE eq PlacementCopilot Backend*" /T /F >nul 2>&1
taskkill /FI "WINDOWTITLE eq PlacementCopilot Frontend*" /T /F >nul 2>&1

echo [INFO] Ensuring ports 8080 and 5173 are released...
powershell -NoProfile -Command "Get-NetTCPConnection -LocalPort 8080,5173 -State Listen -ErrorAction SilentlyContinue | Where-Object { $_.OwningProcess -gt 4 } | Select-Object -ExpandProperty OwningProcess -Unique | ForEach-Object { Stop-Process -Id $_ -Force -ErrorAction SilentlyContinue }" >nul 2>&1

echo [INFO] Stopping Docker Compose containers...
docker compose stop
if errorlevel 1 (
    echo [WARN] docker compose stop returned a non-zero exit code ^(Docker may already be stopped^).
)

echo [DONE] PlacementCopilot services stopped cleanly.
endlocal
exit /b 0
