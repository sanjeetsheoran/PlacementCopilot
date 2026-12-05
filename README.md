# PlacementCopilot

A production-oriented, multi-user, AI-powered placement preparation and career development platform built with a **Spring Boot Modular Monolith** backend, **React + TypeScript** frontend, **PostgreSQL 16 (`pgvector`) + Flyway (`V1`–`V10`)**, and **Docker Compose**.

> **Current Stage**: **All 8 Execution Phases Complete (Original Roadmap Phases 1–10)** — Auth & Profiles, Domains & Two-Level Smart Roadmap Engine, Productivity & Streaks, Gemini AI Hub, Resume & JD Matcher, `pgvector` RAG Knowledge Pipeline, Job Application Kanban Tracker & Analytics, Admin Platform Console, Audit Logs & Playwright E2E Suite.

---

## Project Structure

```text
guideplace/
├── backend/              # Java 21 + Spring Boot 3.5.16 modular monolith (Flyway V1–V10 + Maven Wrapper)
├── frontend/             # React 18 + TypeScript + Vite + Tailwind CSS SPA + Vitest + Playwright E2E
│   └── e2e/              # End-to-end Playwright browser specs
├── infrastructure/       # PostgreSQL init script (pgvector) & Nginx config
├── docs/                 # Phase 0 blueprints + PHASE_1 through PHASE_8 implementation & test reports
├── docker-compose.yml    # Full-stack Docker Compose definition (PostgreSQL pgvector:pg16, Redis, Backend, Frontend)
├── .env.example          # Environment variable template (safe placeholders only)
└── .gitignore
```

---

## Core Modules & Database Migrations (`V1`–`V10`)

- **Phase 1 (`V1`)**: JWT + HttpOnly refresh token rotation auth, RBAC (`ROLE_STUDENT`, `ROLE_ADMIN`), student profiles.
- **Phase 2 (`V2`–`V4`)**: Career domains (including mandatory `Common Foundation`), canonical 2-level syllabus (`topics` -> `subtopics`), prerequisite DAG with cycle rejection (`PREREQUISITE_CYCLE`), weighted readiness engine, syllabus versioning, and immutable `audit_logs`.
- **Phase 3 (`V5`)**: 3 core daily goals + custom goals, live/manual study timer, 90-day streak & heatmap tracking.
- **Phase 4 (`V6`)**: Gemini AI Hub (`Study Assistant`, `Mock Interview`, `Answer Evaluation`, `Practice Question Generator`, `AI Mentor`), server-side quotas & rate limits.
- **Phase 5 (`V7`)**: Magic-byte validated PDF/DOCX resume storage, ATS analyzer, and Resume-JD syllabus skill-gap matcher.
- **Phase 6 (`V8`)**: PostgreSQL 16 `pgvector` (`VECTOR(768)` + HNSW cosine index) RAG knowledge base ingestion and grounded citations.
- **Phase 7 (`V9`)**: 6-stage Kanban Job Application Tracker with chronological `application_events`, preference-gated notifications, and DB-driven student dashboard analytics & 30-day trend.
- **Phase 8 (`V10`)**: Admin Student Directory, AI Config Manager, Platform-Wide Analytics, Learning Resource CRUD, Audit Log Diff Explorer, and HTTP Security Headers (`nosniff`, `DENY`, `strict-origin-when-cross-origin`).

---

## Running on Windows (PowerShell)

### Option A: Full Stack with Docker Compose

1. Copy the environment template:
   ```powershell
   Copy-Item .env.example .env
   ```
2. Set `POSTGRES_PASSWORD`, `JWT_SECRET` (at least 32 characters), and optional `GEMINI_API_KEY` / `APP_ADMIN_SEED_*` inside `.env`.
3. Validate Compose & start PostgreSQL (`pgvector/pgvector:pg16`), Redis, Backend, and Frontend:
   ```powershell
   docker compose config -q
   docker compose up --build
   ```
4. Access the services:
   - Frontend: `http://localhost:3000`
   - Backend API / Swagger UI: `http://localhost:8080/swagger-ui.html`
   - Backend Health: `http://localhost:8080/actuator/health`

### Option B: One-Click Local Launchers (Windows)

Run from the repository root to boot PostgreSQL (`pgvector`), Redis, Spring Boot Backend (`http://localhost:8080`), and Vite Frontend (`http://localhost:5173`):
```powershell
.\start-placementcopilot.bat
```
To shut down both console windows, free ports `8080`/`5173`, and stop Docker Compose containers cleanly:
```powershell
.\stop-placementcopilot.bat
```

### Option C: Manual Local Development (Backend + Frontend Separately)

1. **Start PostgreSQL 16 (`pgvector/pgvector:pg16`) & Redis**:
   ```powershell
   docker compose up -d postgres redis
   ```
2. **Start the Backend**:
   ```powershell
   $env:JAVA_HOME = "C:\Program Files\Java\jdk-21.0.10"
   cd backend
   .\mvnw.cmd spring-boot:run
   ```
3. **Start the Frontend**:
   ```powershell
   cd frontend
   Copy-Item ..\.env.example .env -ErrorAction SilentlyContinue
   npm install
   npm run dev
   ```
   Frontend dev server runs at `http://localhost:5173`.

---

## Automated Verification Commands (Windows PowerShell)

### Backend Unit, Integration & Package (`.\mvnw.cmd package`)
```powershell
$env:JAVA_HOME = "C:\Program Files\Java\jdk-21.0.10"
cd backend
.\mvnw.cmd package
```

### Frontend Typecheck, Vitest Suite & Production Build
```powershell
cd frontend
npm run typecheck
npm test
npm run build
```

### Playwright End-to-End Suite
With backend (`http://localhost:8080`) and frontend (`http://localhost:5173`) running:
```powershell
cd frontend
npx playwright test
```

---

## Security & Environment Hygiene

See [`.env.example`](.env.example) for supported configuration variables (`SPRING_DATASOURCE_*`, `JWT_SECRET`, `COOKIE_SECURE`, `CORS_ALLOWED_ORIGINS`, `APP_EMAIL_PROVIDER`, `APP_ADMIN_SEED_*`, `GEMINI_API_KEY`, `FILE_STORAGE_ROOT`, and `VITE_API_BASE_URL`). Never commit `.env`, API keys, or uploaded test artifacts.
