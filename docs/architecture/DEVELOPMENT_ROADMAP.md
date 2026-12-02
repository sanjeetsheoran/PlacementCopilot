# PlacementCopilot — Development Roadmap (Phases 1–10)

> **Execution Rule**: Work strictly phase by phase. Before each phase, inspect existing code and prepare an implementation plan. After each phase, run tests, verify migrations/APIs/UI, update docs, and deliver the 10-point Completion Report.

---

## Overview Timeline

```mermaid
flowchart LR
    P1["Phase 1<br/>Infra & Scaffolds"] --> P2["Phase 2<br/>Auth & Profiles"]
    P2 --> P3["Phase 3<br/>Domains & Syllabus"]
    P3 --> P4["Phase 4<br/>Roadmap & Readiness"]
    P4 --> P5["Phase 5<br/>Productivity & Streaks"]
    P4 --> P6["Phase 6<br/>Gemini AI Core & Features"]
    P6 --> P7["Phase 7<br/>Resume & JD Matching"]
    P6 --> P8["Phase 8<br/>RAG & pgvector"]
    P5 --> P9["Phase 9<br/>Job Tracker, Alerts & Analytics"]
    P7 --> P9
    P8 --> P10["Phase 10<br/>Admin Panel, E2E QA & Hardening"]
    P9 --> P10
```

---

## Phase 1: Project Foundation, Infrastructure & Scaffolds
- **Objective**: Bootstrap Git repo, Docker Compose (`pgvector/pgvector:pg16`, `redis:7-alpine`), Spring Boot backend skeleton (Maven Wrapper targeting Java 21 LTS, Flyway `V1`, centralized exception handler, OpenAPI), and React/Vite/TypeScript/Tailwind/shadcn/ui frontend skeleton with theme toggle and health check.
- **Dependencies**: Phase 0 approved.
- **Files / Modules Affected**: `.gitignore`, `.env.example`, `docker-compose.yml`, `backend/pom.xml`, `backend/mvnw*`, `common/*`, `config/*`, `db/migration/V1__init_extensions_and_auth.sql`, `frontend/*`.
- **Expected Output**: Both backend (`/actuator/health`, `/swagger-ui.html`) and frontend dev/build run cleanly against containerized PostgreSQL (`pgvector` enabled) and Redis.
- **Acceptance Criteria**:
  - `V1` Flyway migration applies cleanly on fresh PostgreSQL.
  - Zero secrets committed; `.env.example` documents all required vars.
  - Frontend renders light/dark theme shell and verifies backend health endpoint.
- **Testing Requirements**: Backend context-load test (`JUnit 5`), frontend `npm run build` + `tsc --noEmit` + lint check.

---

## Phase 2: Multi-User Authentication, RBAC & Student Profiles
- **Objective**: Implement `auth` and `user` modules with BCrypt, JWT access tokens, stateful refresh token rotation + reuse detection, Redis logout blacklisting, IP rate limiting, and Student Profile + Onboarding flow.
- **Dependencies**: Phase 1.
- **Files / Modules Affected**: `auth/*`, `user/*`, `V2__user_profiles_and_refresh_tokens.sql`, frontend `features/auth/*`, `features/profile/*`, `features/onboarding/*`.
- **Expected Output**: Registration, Login (Student & Admin), Refresh, Logout, Change Password, Profile CRUD, and Onboarding UI.
- **Acceptance Criteria**:
  - Student registration auto-assigns `ROLE_STUDENT` and provisions `student_profiles` + `notification_preferences`.
  - Refresh token reuse revokes the token family.
  - Student cannot access `/api/v1/admin/**` (`403`); invalid tokens return `401`.
- **Testing Requirements**: Unit tests for JWT/refresh rotation (`Mockito`), integration tests for auth endpoints + isolation (`MockMvc`), frontend form validation & login flow verification.

---

## Phase 3: Domain System & Two-Level Syllabus Foundation
- **Objective**: Implement `domain` module with the 8 initial domains, mandatory `Common Foundation` auto-enrollment, canonical two-level syllabus (`topics` -> `subtopics`), `domain_topics` shared mapping, `syllabus_versions`, `learning_resources`, and seed data migration.
- **Dependencies**: Phase 2.
- **Files / Modules Affected**: `domain/*`, `V3__domains_syllabus_and_seed.sql`, `auth` registration hook to auto-enroll `Common Foundation`, frontend domain selection & syllabus browser.
- **Expected Output**: Seeded 8 domains, canonical shared topics with subtopics and learning resources, student domain enrollment management.
- **Acceptance Criteria**:
  - `Common Foundation` is automatically enrolled on registration and cannot be removed.
  - Shared topics appear once in `topics` and link to multiple domains via `domain_topics`.
  - Strict two-level hierarchy enforced (`Topic -> Subtopics` only).
- **Testing Requirements**: Migration verification, unit tests for domain selection rules, controller tests for syllabus endpoints, frontend domain enrollment UI verification.

---

## Phase 4: Prerequisite Roadmap, Progress Tracking & Readiness Engine
- **Objective**: Implement `roadmap` and `progress` modules: DAG prerequisite evaluation, per-track Study Queue, Completed Vault, bidirectional Topic <-> Subtopic completion cascading, equal subtopic weight distribution, Track Readiness, deduplicated Overall Readiness, and Redis readiness cache.
- **Dependencies**: Phase 3.
- **Files / Modules Affected**: `roadmap/*`, `progress/*`, `V4__prerequisites_and_progress.sql`, frontend `features/roadmap/*` (Study Queue, Subtopic Checklist Drawer, Completed Vault).
- **Expected Output**: Interactive roadmap workspace showing `LOCKED` / `UNLOCKED` / `IN_PROGRESS` / `COMPLETED` topics, real-time readiness rings/bars with progress-only disclaimer.
- **Acceptance Criteria**:
  - Completing all subtopics auto-completes the main topic; uncompleting one reverts it.
  - Manually completing a main topic atomically completes all its subtopics.
  - Prerequisite-locked topics reject completion (`409 TOPIC_LOCKED`).
  - Shared topics are never double-counted in Overall Readiness.
- **Testing Requirements**: Exhaustive JUnit 5 tests for weight distribution, DAG unlocking, deduplicated readiness math, and Redis cache invalidation; API integration tests; frontend interaction tests.

---

## Phase 5: Daily Productivity, Goals, Study Sessions & Streak Engine
- **Objective**: Implement `productivity` module: 3 daily goal slots + custom goals, study session logging (timer + manual), timezone-aware streak calculation (`streak_history`), activity heatmap, and weekly progress metrics.
- **Dependencies**: Phase 4.
- **Files / Modules Affected**: `productivity/*`, `V5__productivity_and_streaks.sql`, frontend `features/productivity/*` and dashboard goal/streak widgets.
- **Expected Output**: Daily goals UI, live study timer, 90-day activity heatmap, and weekly progress summary.
- **Acceptance Criteria**:
  - Exactly 3 core daily goal slots + unlimited custom goals per date.
  - Streak updates deterministically in the student's configured timezone.
  - Cross-user goal/session access returns `404`.
- **Testing Requirements**: Unit tests for streak boundary conditions (midnight, missed day, timezone rollover), integration tests for goal/session endpoints, UI verification.

---

## Phase 6: Gemini AI Core & Interactive AI Services
- **Objective**: Implement `ai` module core (`GeminiGatewayClient`, `AiConfigService`, `PromptTemplateRegistry`, `StructuredOutputValidator`, Redis rate limiting & quotas, `ai_usage_logs`) and 5 interactive AI services: Study Assistant, Mock Interview, Answer Evaluation, Practice Question Generator, and Personalized AI Mentor.
- **Dependencies**: Phase 5 (Mentor uses readiness + streak + progress).
- **Files / Modules Affected**: `ai/*`, `resources/prompts/*`, `V6__ai_tables_and_configs.sql`, frontend `features/ai/*`.
- **Expected Output**: Working AI Hub with multi-turn Study Assistant, adaptive Mock Interview + rubric evaluation, Practice Question Generator, and Personalized Mentor briefing.
- **Acceptance Criteria**:
  - Every Gemini response conforms to strict JSON schema + Bean Validation; invalid outputs trigger repair/fallback.
  - `GEMINI_API_KEY` stays strictly server-side.
  - Every AI call writes `ai_usage_logs` and enforces Redis rate/daily limits.
- **Testing Requirements**: Unit tests with mocked Gemini responses (valid JSON, malformed JSON repair, 429 retry/fallback), schema validation tests, controller integration tests, UI smoke check.

---

## Phase 7: Resume Storage, ATS Analyzer & Resume-JD Matching
- **Objective**: Implement `resume` module: secure PDF/DOCX upload with magic-byte verification, Apache PDFBox/POI text extraction, primary resume selection, Gemini-powered Resume Analyzer, and Resume-JD Matcher linking skill gaps to syllabus topics.
- **Dependencies**: Phase 6.
- **Files / Modules Affected**: `resume/*`, `common/storage/*`, `V7__resumes_and_analyses.sql`, frontend `features/resume/*`.
- **Expected Output**: Resume manager, structured ATS feedback view, and interactive JD match score + gap action plan.
- **Acceptance Criteria**:
  - Spoofed file types or >5MB uploads rejected (`400`); path traversal impossible.
  - Uploaded files isolated per `userId` and protected against IDOR (`404`).
- **Testing Requirements**: Unit tests for file signature validation & PDF/DOCX extraction, mocked Gemini analysis tests, multipart upload integration tests, UI verification.

---

## Phase 8: RAG Knowledge Pipeline with `pgvector`
- **Objective**: Implement full RAG pipeline in `ai` module: Admin syllabus/PDF document ingestion, Apache PDFBox/Markdown extraction, sliding-window chunking, Gemini embeddings (`768-d`), `pgvector` HNSW indexing, metadata-filtered cosine similarity search, and verified source attribution in Study Assistant & Question Generator.
- **Dependencies**: Phase 6 & Phase 3.
- **Files / Modules Affected**: `ai/rag/*`, `V8__rag_pgvector_tables.sql`, `admin` ingestion endpoint, frontend citation badges in Study Assistant.
- **Expected Output**: Curated placement knowledge base indexed in `pgvector` with clickable source citations in AI Study Assistant replies.
- **Acceptance Criteria**:
  - Duplicate documents skipped via SHA-256 checksum.
  - Similarity retrieval respects `domain_id`/`topic_id` filters and discards hallucinated citations.
- **Testing Requirements**: Chunking & citation-filtering unit tests, `pgvector` similarity query integration test (against real PostgreSQL `pgvector` container), UI citation display verification.

---

## Phase 9: Job Application Tracker, Notifications & Analytics
- **Objective**: Implement `application` (Kanban: `Wishlist -> Applied -> Online Assessment -> Interview -> Offer` + `Rejected` + `application_events`), `notification` (in-app alerts + preferences), and `analytics` (student dashboard & weekly trends).
- **Dependencies**: Phase 5 & Phase 7.
- **Files / Modules Affected**: `application/*`, `notification/*`, `analytics/*`, `V9__applications_notifications.sql`, frontend `features/applications/*`, `features/notifications/*`, `features/dashboard/*`.
- **Expected Output**: Complete Student Dashboard driven 100% by real DB analytics, Kanban Job Tracker with event history, and Notification Center.
- **Acceptance Criteria**:
  - Every Kanban stage change records an immutable `application_events` entry.
  - Zero hardcoded metrics or fake charts anywhere in the UI.
- **Testing Requirements**: Stage transition & analytics aggregation tests, isolation tests, frontend Kanban & dashboard verification.

---

## Phase 10: Admin Platform Management, Audit Logs, E2E Suite & Final Hardening
- **Objective**: Complete `admin` module (Student management, Domain/Topic/Subtopic/Weight CRUD, Prerequisite DAG editor with cycle detection, Syllabus versioning & publishing, Resource CRUD, AI Config editor, Platform Analytics, Audit Logs), plus full Playwright E2E test suite, security audit, and Docker production verification.
- **Dependencies**: Phases 1–9.
- **Files / Modules Affected**: `admin/*`, `V10__audit_logs_indexes.sql`, frontend `features/admin/*`, `frontend/e2e/*.spec.ts`, `README.md` & deployment docs.
- **Expected Output**: Production-ready, fully tested PlacementCopilot platform running end-to-end via Docker Compose.
- **Acceptance Criteria**:
  - Admin DAG editor rejects cycles (`400 PREREQUISITE_CYCLE`).
  - All admin mutations appear in `audit_logs` with before/after JSON snapshots.
  - Full backend JUnit suite + frontend build + Playwright E2E suite pass cleanly.
- **Testing Requirements**: Admin RBAC & DAG cycle integration tests, audit log assertions, Playwright E2E covering Registration -> Onboarding -> Subtopic Progress -> Daily Goal -> AI Assistant/Mock Interview -> Resume Upload -> Job Kanban -> Admin Syllabus Publish.
