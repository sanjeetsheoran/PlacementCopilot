# PlacementCopilot

![Java 21](https://img.shields.io/badge/Java-21-ED8B00?logo=openjdk&logoColor=white)
![Spring Boot 3.5](https://img.shields.io/badge/Spring%20Boot-3.5.16-6DB33F?logo=springboot&logoColor=white)
![React 18](https://img.shields.io/badge/React-18.3-61DAFB?logo=react&logoColor=111827)
![TypeScript](https://img.shields.io/badge/TypeScript-5.7-3178C6?logo=typescript&logoColor=white)
![PostgreSQL 16 + pgvector](https://img.shields.io/badge/PostgreSQL%2016-pgvector%20%2B%20tsvector-4169E1?logo=postgresql&logoColor=white)
![Redis 7](https://img.shields.io/badge/Redis-7-DC382D?logo=redis&logoColor=white)
![Docker Compose](https://img.shields.io/badge/Docker-Compose-2496ED?logo=docker&logoColor=white)
![CI Build](https://img.shields.io/badge/CI-GitHub%20Actions-2088FF?logo=githubactions&logoColor=white)
![License: MIT](https://img.shields.io/badge/License-MIT-green.svg)

A production-oriented, multi-user **AI placement preparation and career readiness platform** engineered with a **Spring Boot 3.5 Modular Monolith** backend, **React + TypeScript** frontend, **PostgreSQL 16 (`pgvector` + `tsvector` GIN)** hybrid retrieval store, **Flyway (`V1`–`V12`)**, and **Docker Compose**.

---

## Executive Overview

Engineering students preparing for technical placements often juggle fragmented DSA sheets, scattered YouTube playlists, unverified resume feedback, and generic AI chat prompts without structured progression or accountability.

**PlacementCopilot** consolidates the entire placement workflow into one cohesive, audit-ready workspace:
- **Structured Career Tracks & DAG Readiness**: Mandatory **Common Foundation** paired with specialized tracks (Java Backend, AI/ML Engineering, Full Stack, Data Science, Data Analytics, Cybersecurity, Cloud/DevOps), strict 2-level `Main Topic -> Subtopic` hierarchies, prerequisite cycle rejection, and deduplicated readiness weighting across shared topics.
- **Grounded AI + Hybrid RAG Coaching**: Retrieval-Augmented Generation built natively inside PostgreSQL (`pgvector` + `tsvector` Reciprocal Rank Fusion) with server-side Gemini quota governance, strict JSON schemas, and hallucination-resistant source citation filtering.
- **Measurable Execution & Hiring Pipeline**: Daily 3-core goal commitments, live study timers, 90-day streak heatmaps, magic-byte validated Resume ATS & JD gap matching mapped straight to roadmap modules, multi-turn technical mock interviews with structured scorecards, and a 6-stage Kanban job application tracker.

---

## System Architecture

```mermaid
flowchart LR
    Client["React 18 + TypeScript + Vite SPA<br/>(TanStack Query, React Hook Form, Tailwind)"]
    Proxy["Nginx Reverse Proxy / Dev Server"]
    Api["Spring Boot 3.5.16 Modular Monolith<br/>(JWT + HttpOnly Refresh Rotation, RBAC)"]
    Modules["Domain Modules:<br/>Auth · Syllabus DAG · Productivity · AI Hub · Resumes · Tracker · Admin"]
    Postgres[("PostgreSQL 16 + Flyway V1-V12<br/>pgvector HNSW + tsvector GIN + JSONB")]
    Redis[("Redis 7<br/>Rate Limits & Caching")]
    Gemini["Google Gemini API<br/>(Structured JSON + 768-d Embeddings)"]

    Client -->|HTTPS / REST + Cookies| Proxy
    Proxy -->|/api/v1/**| Api
    Api --> Modules
    Modules --> Postgres
    Modules --> Redis
    Modules -->|Server-Side Calls + Quotas| Gemini
```

---

## Core Engineering Pillars

### 1. Hybrid RAG Pipeline (`pgvector` + `tsvector` RRF)
- Combines **dense vector cosine similarity** (`VECTOR(768)` indexed with `HNSW vector_cosine_ops` in [`V8`](backend/src/main/resources/db/migration/V8__rag_pgvector_tables.sql)) and **PostgreSQL full-text lexical search** (`search_tsv tsvector GENERATED ALWAYS` + GIN index in [`V12`](backend/src/main/resources/db/migration/V12__persisted_blueprints_and_hybrid_rag.sql)).
- Fuses semantic and keyword candidates using **Reciprocal Rank Fusion** (`score = sum(1 / (60 + rank))`) in `RagRetrievalService` with automatic topic-to-domain broadening and graceful H2 test fallback.
- Defends against fabricated references by assigning opaque `[SRC-k]` identifiers inside untrusted XML blocks and filtering model citations server-side against retrieved chunk IDs (`filterVerifiedCitations`).
- Includes `CuratedRagKnowledgeSeeder` to idempotently index curated placement study guides on startup via SHA-256 deduplication whenever `GEMINI_API_KEY` is configured.

### 2. Rich Curriculum & Persisted Study Blueprints (`V11`–`V12`)
- **27 canonical topics**, **201 sequential subtopics** (7–9 granular subtopics across core & specialized topics), and **77 curated learning resources** grouped by **Videos**, **Docs & Notes**, and **Practice & Labs**.
- Per-student **AI + RAG Topic Study Blueprints** (`POST /api/v1/ai/roadmap/topics/{topicId}/study-blueprint`) synthesize overview, step-by-step plans, must-know concepts, mini-projects, and interview Q&A hints.
- Persists each user's blueprint JSONB and editable personal revision notes cleanly in `user_topic_blueprints` (`GET` auto-load + `PUT .../notes` with strict `user_id` scoping).

### 3. Resume Intelligence & Multi-Turn Mock Interview Coach
- **Secure Resume Parsing & Gap-to-Roadmap Mapping**: Magic-byte validation (`%PDF-`, ZIP/DOCX XML check), Apache PDFBox / POI extraction, ATS scoring, JD matching, full per-user analysis history (`GET /api/v1/resumes/analyses`), and clickable **"Study in Roadmap ->"** links on skill gaps matched to canonical syllabus topics.
- **Stateful Multi-Turn Mock Interviews**: Carries `previousTurns` context across evaluation and adaptive follow-up generation, producing a structured **Final Interview Readiness Scorecard** (`Technical Depth`, `Clarity`, `Edge-Case Handling`, and deduplicated `Actionable Improvements`).

### 4. Security, Isolation & Admin Governance
- Stateless JWT bearer authentication paired with HttpOnly refresh-token rotation and strict `user_id` ownership scoping across all student resources (IDOR protection returning `404`/`403` cleanly).
- Role-based access control (`ROLE_STUDENT`, `ROLE_ADMIN`) guarding `/api/v1/admin/**` for syllabus versioning, prerequisite DAG management, student moderation, curated RAG document ingestion, dynamic AI model/limit configuration, and before/after JSON `audit_logs`.
- HTTP hardening headers (`X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`, `Referrer-Policy: strict-origin-when-cross-origin`) and server-side prompt-injection delimiter escaping.

---

## Project Structure

```text
guideplace/
├── .github/workflows/ci.yml   # GitHub Actions CI (Backend Maven + Frontend Typecheck/Vitest/Build)
├── backend/                   # Java 21 + Spring Boot 3.5.16 modular monolith (Flyway V1–V12)
├── frontend/                  # React 18 + TypeScript + Vite + Tailwind CSS + Vitest + Playwright E2E
│   └── e2e/                   # End-to-end Playwright specs
├── infrastructure/            # PostgreSQL init script (pgvector/pgcrypto) & Nginx config
├── docs/                      # Phase 0 architecture blueprints & Phase 1–8 reports
├── docker-compose.yml         # Full-stack Compose (pgvector/pgvector:pg16, Redis, Backend, Frontend)
├── start-placementcopilot.bat # Windows one-click dev launcher
├── stop-placementcopilot.bat  # Windows clean shutdown script
├── .env.example               # Safe environment variable template
└── LICENSE                    # MIT License
```

---

## Quick Start

### Option A: Full Stack with Docker Compose

1. Create your local environment file (never commit `.env`):
   ```powershell
   Copy-Item .env.example .env
   ```
2. Update `POSTGRES_PASSWORD`, `JWT_SECRET` (at least 32 characters), and `GEMINI_API_KEY` inside `.env`.
3. Validate configuration and launch PostgreSQL 16 (`pgvector`), Redis, Spring Boot Backend, and Frontend:
   ```powershell
   docker compose config -q
   docker compose up --build
   ```
4. Access the running stack:
   - **Frontend**: `http://localhost:3000`
   - **Swagger / OpenAPI UI**: `http://localhost:8080/swagger-ui.html`
   - **Health Endpoint**: `http://localhost:8080/actuator/health`

### Option B: Manual Local Development (Postgres/Redis in Docker + Local Backend/Frontend)

1. **Start Infrastructure (PostgreSQL `pgvector` + Redis)**:
   ```powershell
   docker compose up -d postgres redis
   ```
2. **Build & Run Backend JAR (or `mvnw spring-boot:run`)**:
   ```powershell
   $env:JAVA_HOME = "C:\Program Files\Java\jdk-21.0.10"
   cd backend
   .\mvnw.cmd package -DskipTests
   java -jar target\placementcopilot-backend-0.1.0-SNAPSHOT.jar
   ```
   *(Or on Windows, launch both backend and Vite dev server automatically with `.\start-placementcopilot.bat` and stop cleanly with `.\stop-placementcopilot.bat`.)*
3. **Start Frontend Dev Server**:
   ```powershell
   cd frontend
   npm install
   npm run dev
   ```
   Frontend runs at `http://localhost:5173`.

---

## Testing & Verification

### Backend Unit & Integration Suite
```powershell
$env:JAVA_HOME = "C:\Program Files\Java\jdk-21.0.10"
cd backend
.\mvnw.cmd test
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

## License

Licensed under the [MIT License](LICENSE).
