# PlacementCopilot

A production-oriented, multi-user, AI-powered placement preparation and career development platform built with a **Spring Boot Modular Monolith** backend, **React + TypeScript** frontend, **PostgreSQL (`pgvector`) + Flyway**, and **Docker Compose**.

> **Current Stage**: **Phase 1 Complete** — Project Foundation, Database & Flyway Foundation, Multi-User Authentication, RBAC, Student Profile Management, and Frontend Foundation.

---

## Project Structure

```text
guideplace/
├── backend/              # Java 21 + Spring Boot 3.5.16 modular monolith (with Maven Wrapper)
├── frontend/             # React 18 + TypeScript + Vite + Tailwind CSS SPA
├── infrastructure/       # PostgreSQL init script (pgvector) & Nginx config
├── docs/                 # Phase 0 architecture blueprints + Phase 1 implementation/test docs
├── docker-compose.yml    # Full-stack Docker Compose definition (PostgreSQL, Redis, Backend, Frontend)
├── .env.example          # Environment variable template (safe placeholders only)
└── .gitignore
```

---

## Technology Versions

- **Backend**: Java 21 LTS, Spring Boot `3.5.16`, Spring Security, Spring Data JPA / Hibernate, Flyway, `jjwt 0.12.7`, `springdoc-openapi 2.8.17`, JUnit 5, Mockito
- **Database**: PostgreSQL 16 (`pgvector/pgvector:pg16`), H2 (test scope only)
- **Frontend**: React `18.3.1`, TypeScript `5.7.x`, Vite `6.2.x`, Tailwind CSS `3.4.x`, React Router `7.3.x`, TanStack Query `5.67.x`, React Hook Form `7.54.x`, Zod `3.24.x`, Vitest `3.0.x`

---

## Running on Windows (PowerShell)

### Option A: Full Stack with Docker Compose (Recommended when Docker Daemon is Running)

1. Copy the environment template:
   ```powershell
   Copy-Item .env.example .env
   ```
2. Edit `.env` and set secure values for `POSTGRES_PASSWORD` and `JWT_SECRET` (at least 32 characters).
3. Start PostgreSQL, Redis, Backend, and Frontend:
   ```powershell
   docker compose up --build
   ```
4. Access the services:
   - Frontend: `http://localhost:3000`
   - Backend API / Swagger UI: `http://localhost:8080/swagger-ui.html`
   - Backend Health: `http://localhost:8080/actuator/health`

### Option B: Local Development (Backend + Frontend Separately)

1. **Start PostgreSQL** (via Docker or local PostgreSQL 16 with database `placementcopilot` and `infrastructure/postgres/init.sql` applied):
   ```powershell
   docker compose up -d postgres redis
   ```
2. **Start the Backend** (uses Java 21 and the bundled Maven Wrapper — no global `mvn` required):
   ```powershell
   $env:JAVA_HOME = "C:\Program Files\Java\jdk-21.0.10"
   cd backend
   .\mvnw.cmd spring-boot:run
   ```
3. **Start the Frontend** (in a second PowerShell terminal):
   ```powershell
   cd frontend
   Copy-Item ..\.env.example .env -ErrorAction SilentlyContinue
   npm install
   npm run dev
   ```
   Frontend dev server runs at `http://localhost:5173`.

---

## Running Automated Tests (Windows PowerShell)

### Backend Tests (JUnit 5 + Mockito + Flyway + MockMvc)
```powershell
$env:JAVA_HOME = "C:\Program Files\Java\jdk-21.0.10"
cd backend
.\mvnw.cmd test
```

### Frontend Typecheck, Tests & Production Build
```powershell
cd frontend
npm run typecheck
npm test
npm run build
```

---

## Environment Variables

See [`.env.example`](.env.example) for the complete list of configuration variables (`SPRING_DATASOURCE_*`, `JWT_SECRET`, `COOKIE_SECURE`, `CORS_ALLOWED_ORIGINS`, `APP_EMAIL_PROVIDER`, `APP_ADMIN_SEED_*`, and `VITE_API_BASE_URL`). Never commit `.env` or production secrets to Git.
