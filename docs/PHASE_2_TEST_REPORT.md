# PlacementCopilot — Phase 2 Verification & Test Report

> **Date**: 2026-12-01  
> **Java Version**: `21.0.10` (`<release>21</release>`)  
> **Node / npm**: `v24.19.0` / `11.17.0`  
> **Docker Engine**: `29.7.2` (`desktop-linux`, running)

---

## 1. Executed Automated Tests Summary

| Suite / Check | Command Executed | Scope & Environment | Result |
| :--- | :--- | :--- | :--- |
| **Backend Integration & Unit Suite on Live PostgreSQL 16** | `$env:JAVA_HOME="C:\Program Files\Java\jdk-21.0.10"; cd backend; .\mvnw.cmd test "-Dspring.datasource.url=jdbc:postgresql://localhost:5433/placementcopilot" "-Dspring.datasource.username=placementcopilot" "-Dspring.datasource.password=placementcopilot_dev_pw" "-Dspring.datasource.driver-class-name=org.postgresql.Driver"` | JUnit 5 + Mockito + Spring Boot 3.5.16 + MockMvc + Flyway `V1`–`V4` + `init.sql` + Hibernate `validate` on live `pgvector/pgvector:pg16` (PostgreSQL 16.15) | **PASSED** (`15/15` tests passed, `0` failures, `0` errors, `0` skipped) |
| **Backend Unit, Integration & JAR Packaging on H2** | `$env:JAVA_HOME="C:\Program Files\Java\jdk-21.0.10"; cd backend; .\mvnw.cmd package` | JUnit 5 + Mockito + Spring Boot 3.5.16 + MockMvc + Flyway `V1`–`V4` + Hibernate `validate` on H2 2.3 (`MODE=PostgreSQL`, `test` profile) + executable JAR repackaging | **PASSED** (`15/15` tests passed, `0` failures, `0` errors, `0` skipped) |
| **Frontend TypeScript Check** | `cd frontend; npm run typecheck` | Strict `tsc --noEmit` across `frontend/src` | **PASSED** (`0` errors) |
| **Frontend Component & Flow Tests** | `cd frontend; npm test` | Vitest + React Testing Library + jsdom (fetch mocked at network boundary for Phase 1 auth/routing + Phase 2 domain/roadmap/subtopic/vault/admin guard flows) | **PASSED** (`9/9` tests passed across 2 test files) |
| **Frontend Production Build** | `cd frontend; npm run build` | `tsc -b && vite build` | **PASSED** (`dist/` built in 4.70s) |
| **Docker Compose Static Validation** | `docker compose config -q` | YAML & service definition schema check | **PASSED** (`exit code 0`) |

---

## 2. Live PostgreSQL 16 Verification Results

- **Status**: **VERIFIED**
- **Setup**: Launched an ephemeral `pgvector/pgvector:pg16` container (`pc-pg16-verify`) mounted with `infrastructure/postgres/init.sql` on port `5433` (avoiding collision with an unrelated container already bound to `5432`) and removed the ephemeral container after verification.
- **Verified**:
  - `infrastructure/postgres/init.sql` (`vector`, `pgcrypto`) initialized cleanly.
  - Flyway migrations `V1`–`V4` executed cleanly on PostgreSQL `16.15`.
  - Hibernate `ddl-auto: validate` passed against all Phase 1 and Phase 2 JPA entities.
  - All 15 backend unit and MockMvc integration tests passed against PostgreSQL 16.15.
  - Caught and fixed a PostgreSQL-specific JPA parameter type issue in `AuditLogRepository` (`LOWER(:nullParam)` replaced with type-safe `JpaSpecificationExecutor`).
  - Independent final audit additionally verified and fixed: null-element Bean Validation in `OnboardingRequest` and `UpdateEnrolledDomainsRequest`, `MISSING_PREREQUISITE_IN_VERSION` detection in `AdminSyllabusService.validateSyllabusVersion`, cache eviction in `ProgressService.recalculateTopicCompletionForTopic`, and stale track-selection reset in `RoadmapsPage.tsx`.
- **Remaining Unverified Runtime Scope**:
  - Full `docker compose up --build` multi-container networking (backend + frontend Nginx + Redis + Postgres together) was **not executed** because host port `5432` and `6379` are currently bound by an existing external container stack on this machine.

---

## 3. Phase 2 Requirement-by-Requirement Verification Checklist

| Requirement | Implementation & Test Evidence | Status |
| :--- | :--- | :--- |
| **1. Pre-implementation audit** | Audited Phase 0 docs, Phase 1 docs/code, `V2`/`V3` migrations; caught & fixed FK typo in `V3` line 182. | **DONE** |
| **2. Domain management (8 domains + Common Foundation)** | 8 seeded domains in `V3`; auto-enrollment of `Common Foundation` in `AuthService.register` & `DomainEnrollmentService`; multi-select, add, remove with progress preservation, duplicate rejection (`409`), admin CRUD + activate/deactivate. Verified in `Phase2DomainSyllabusRoadmapIntegrationTest` and `DomainSelectionPage`. | **DONE** |
| **3. Canonical syllabus architecture** | Canonical `topics` (no `domain_id`), `domain_topics` join table, canonical `user_topic_progress` & `user_subtopic_progress`. Verified in `Phase2DomainSyllabusRoadmapIntegrationTest` and `ProgressReadinessMathUnitTest`. | **DONE** |
| **4. Two-level Main Topic & Subtopic hierarchy** | Strict 2 levels (`topics` -> `subtopics`), subtopic completion, auto-completion (`AUTO_SUBTOPICS`), manual main-topic cascade (`MANUAL_TOPIC`), reopen reverts main topic & updates dependent locks, duplicate progress prevented by unique constraints. | **DONE** |
| **5. Main-topic prerequisite DAG & unlocking engine** | `topic_prerequisites` DAG; multi-prereq locking (`409 TOPIC_LOCKED`), human-readable `lockExplanation` & `blockingPrerequisites`, DFS cycle rejection (`400 PREREQUISITE_CYCLE`), dynamic recalculation on progress change. | **DONE** |
| **6. Smart roadmap generation** | DB-driven `/api/v1/roadmap/tracks/{domainId}/queue`, deduplicated shared topics, per-track `currentFocusTopicId`, `LOCKED`/`UNLOCKED`/`COMPLETED` states, `/api/v1/roadmap/vault`, `/api/v1/roadmap/next-recommended`. | **DONE** |
| **7. Progress & readiness foundations** | Equal subtopic weights (`w_t / N_t`), track denominator includes locked topics, deduplicated overall readiness (`max(priority_weight)` across enrolled tracks), progress-only disclaimer. Verified in `ProgressReadinessMathUnitTest` & integration tests. | **DONE** |
| **8. Admin syllabus management** | Domains, canonical topics, weights, subtopics, domain-topic mappings/order, prerequisites, resources, draft/clone/validate/publish/deactivate syllabus versions, immutable `audit_logs`, `ROLE_ADMIN` enforcement. | **DONE** |
| **9. Student & Admin Frontend** | Student pages (`/app/domains`, `/app/roadmap`, `/app/roadmap/tracks/:domainId`, `/app/roadmap/topics/:topicId`, `/app/vault`) + Admin pages (`/admin/domains`, `/admin/syllabus`, `/admin/prerequisites`, `/admin/versions`, `/admin/audit-logs`) guarded by `AdminRoute`. Verified in `phase2Flows.test.tsx`. | **DONE** |
| **10. Strict Phase 2 exclusions** | Daily goals/streaks, Gemini AI Coach, Mock Interview, Resume Analyzer, JD Matching, RAG, Job Tracker, notifications, and full analytics dashboard omitted. | **DONE** |

---

## 4. Exact Windows PowerShell Commands

```powershell
# 1. Run backend tests and package executable JAR (H2 MODE=PostgreSQL)
$env:JAVA_HOME = "C:\Program Files\Java\jdk-21.0.10"
cd backend
.\mvnw.cmd package

# 2. Optional: Run backend tests against a live PostgreSQL 16 container on port 5433
cd ..
docker run -d --name pc-pg16-verify -e POSTGRES_DB=placementcopilot -e POSTGRES_USER=placementcopilot -e POSTGRES_PASSWORD=placementcopilot_dev_pw -p 5433:5432 -v "${PWD}\infrastructure\postgres\init.sql:/docker-entrypoint-initdb.d/01-init.sql:ro" pgvector/pgvector:pg16
cd backend
$env:JAVA_HOME = "C:\Program Files\Java\jdk-21.0.10"
.\mvnw.cmd test "-Dspring.datasource.url=jdbc:postgresql://localhost:5433/placementcopilot" "-Dspring.datasource.username=placementcopilot" "-Dspring.datasource.password=placementcopilot_dev_pw" "-Dspring.datasource.driver-class-name=org.postgresql.Driver"
docker rm -f pc-pg16-verify

# 3. Run frontend typecheck, tests, and production build
cd ..\frontend
npm run typecheck
npm test
npm run build

# 4. Validate Docker Compose configuration
cd ..
docker compose config -q
```
