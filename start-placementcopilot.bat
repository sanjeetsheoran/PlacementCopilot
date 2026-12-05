@echo off
setlocal EnableExtensions EnableDelayedExpansion

set "ROOT_DIR=%~dp0"
cd /d "%ROOT_DIR%"

echo ============================================================
echo  PlacementCopilot - Local Full-Stack Launcher
echo ============================================================

REM 1. Ensure .env exists (copy from .env.example if missing)
if not exist ".env" (
    if not exist ".env.example" (
        echo [ERROR] Neither .env nor .env.example was found in %ROOT_DIR%.
        exit /b 1
    )
    copy /Y ".env.example" ".env" >nul
    echo [INFO] Created .env from .env.example.
    echo [REMINDER] Please set your GEMINI_API_KEY inside .env for AI features.
)

REM Load key=value pairs from .env into current environment (ignore comments/empty lines)
for /f "usebackq eol=# tokens=1,* delims==" %%A in (".env") do (
    if not "%%~A"=="" (
        set "ENV_KEY=%%~A"
        set "ENV_VAL=%%~B"
        set "!ENV_KEY!=!ENV_VAL!"
    )
)

if "%GEMINI_API_KEY%"=="" (
    echo [REMINDER] GEMINI_API_KEY is currently empty in .env. AI generation endpoints will require a key.
)

if "%POSTGRES_USER%"=="" set "POSTGRES_USER=placementcopilot"
if "%POSTGRES_DB%"=="" set "POSTGRES_DB=placementcopilot"
if "%SERVER_PORT%"=="" set "SERVER_PORT=8080"

REM 2. Verify Docker daemon is running and start postgres + redis from docker-compose.yml
docker info >nul 2>&1
if errorlevel 1 (
    echo [ERROR] Docker daemon does not appear to be running. Start Docker Desktop and try again.
    exit /b 1
)

echo [INFO] Starting PostgreSQL (pgvector) and Redis containers...
docker compose up -d postgres redis
if errorlevel 1 (
    echo [ERROR] Failed to start Docker Compose services postgres and redis.
    exit /b 1
)

REM 3. Wait until PostgreSQL accepts connections via pg_isready
echo [INFO] Waiting for PostgreSQL (%POSTGRES_DB%) to become ready...
set /a PG_ATTEMPTS=0
:wait_postgres
docker compose exec -T postgres pg_isready -U "%POSTGRES_USER%" -d "%POSTGRES_DB%" >nul 2>&1
if not errorlevel 1 goto postgres_ready
set /a PG_ATTEMPTS+=1
if %PG_ATTEMPTS% GEQ 45 (
    echo [ERROR] Timed out waiting for PostgreSQL readiness.
    exit /b 1
)
timeout /t 1 /nobreak >nul
goto wait_postgres

:postgres_ready
echo [OK] PostgreSQL is ready.

REM 4. Configure Java 21
if exist "C:\Program Files\Java\jdk-21.0.10\bin\java.exe" (
    set "JAVA_HOME=C:\Program Files\Java\jdk-21.0.10"
)
if not "%JAVA_HOME%"=="" (
    set "PATH=%JAVA_HOME%\bin;%PATH%"
)
if not exist "%JAVA_HOME%\bin\java.exe" (
    where java >nul 2>&1
    if errorlevel 1 (
        echo [ERROR] Java 21 not found. Set JAVA_HOME or install JDK 21.
        exit /b 1
    )
)
echo [INFO] Using JAVA_HOME=%JAVA_HOME%

REM 5. Launch Spring Boot backend and Vite frontend in titled command windows
echo [INFO] Launching PlacementCopilot Backend on port %SERVER_PORT%...
pushd "%ROOT_DIR%backend"
start "PlacementCopilot Backend" cmd /k ".\mvnw.cmd spring-boot:run"
popd

echo [INFO] Launching PlacementCopilot Frontend on port 5173...
pushd "%ROOT_DIR%frontend"
start "PlacementCopilot Frontend" cmd /k "npm run dev"
popd

REM 6. Poll Actuator health endpoint until HTTP 200, then open frontend in browser
set "HEALTH_URL=http://localhost:%SERVER_PORT%/actuator/health"
echo [INFO] Waiting for backend healthcheck at %HEALTH_URL% ...
set /a API_ATTEMPTS=0
:wait_backend
powershell -NoProfile -Command "try { $r = Invoke-WebRequest -Uri '%HEALTH_URL%' -UseBasicParsing -TimeoutSec 2; if ($r.StatusCode -eq 200) { exit 0 } else { exit 1 } } catch { exit 1 }" >nul 2>&1
if not errorlevel 1 goto backend_ready
set /a API_ATTEMPTS+=1
if %API_ATTEMPTS% GEQ 90 (
    echo [ERROR] Backend did not return HTTP 200 from %HEALTH_URL% within timeout.
    echo [INFO] Check the "PlacementCopilot Backend" window for startup logs.
    exit /b 1
)
timeout /t 2 /nobreak >nul
goto wait_backend

:backend_ready
echo [OK] Backend is healthy (HTTP 200).
echo [INFO] Opening http://localhost:5173 in your default browser...
start "" "http://localhost:5173"

echo [DONE] PlacementCopilot is running. Use stop-placementcopilot.bat to stop all services.
endlocal
exit /b 0
