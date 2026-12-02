# PlacementCopilot — System Architecture

> **Phase**: 0 (Analysis & Architecture Planning)  
> **Status**: Blueprint Approved for Review (Pre-Implementation)  
> **Architecture Pattern**: Modular Monolith (Spring Boot) + SPA Frontend (React/TypeScript)  

---

## 1. Step 1: Workspace Inspection & Baseline Findings

### 1.1 Current Workspace State
Inspection of `c:\Users\Sanjeet Sheoran\Desktop\guideplace` confirms:
- **Existing Files/Folders**: None (completely empty workspace).
- **Existing Frontend/Backend Code**: None.
- **Existing Configurations**: None (no `pom.xml`, `package.json`, `docker-compose.yml`, `.env`, or `.git` repository).
- **Existing Dependencies**: None installed.

### 1.2 Local Toolchain & Environment Audit
| Tool | Detected State | Notes & Potential Risks |
| :--- | :--- | :--- |
| **Java (`java`)** | Java `25.0.2` LTS (HotSpot) | **Compatibility Risk**: Spring Boot 3.4.x/3.5.x officially targets Java 17–24; bytecode compiled for JDK 25 may trigger ASM/Spring class-scanning errors unless Maven compiles with `<release>21</release>` or Docker (`eclipse-temurin:21-jdk`) is used, or Spring Boot 3.5+/4.x compatibility is verified in Phase 1. |
| **Maven (`mvn`)** | Not installed on global `PATH` | **Action Required**: Include the Maven Wrapper (`mvnw` / `mvnw.cmd`) in `backend/` and support Dockerized builds so no global `mvn` installation is required. |
| **Node.js (`node`)** | `v24.19.0` | Compatible with Vite 6, React, TypeScript, and Playwright. |
| **npm (`npm`)** | `11.17.0` | Ready for frontend dependency management (`package-lock.json`). |
| **Docker (`docker`)** | `29.7.2` | Available for PostgreSQL (`pgvector`), Redis, and full-stack container orchestration. |
| **Git (`git`)** | Installed (`git status` reports no `.git` repo) | **Action Required**: Initialize Git in Phase 1 with a strict `.gitignore` excluding `.env`, secrets, uploads, and build artifacts. |

---

## 2. High-Level System Architecture

PlacementCopilot follows a **Modular Monolith** architecture on the backend paired with a **React Single-Page Application (SPA)** on the frontend, backed by **PostgreSQL** (with `pgvector`), **Redis**, **local/object-abstracted file storage**, and the **Google Gemini API**.

```mermaid
flowchart TB
    subgraph Client["Client Tier (Browser)"]
        UI["React 19 + TypeScript + Vite SPA<br/>(shadcn/ui, Tailwind CSS, TanStack Query, RHF + Zod)"]
    end

    subgraph Gateway["API & Security Layer (Spring Boot)"]
        Filter["Rate Limit Filter (Redis) -> CORS -> JWT Auth Filter -> RBAC"]
        Controllers["REST Controllers (/api/v1/*) + OpenAPI/Swagger"]
    end

    subgraph Backend["Modular Monolith Core (12 Independent Modules)"]
        direction LR
        auth["auth"]
        user["user"]
        domain["domain"]
        roadmap["roadmap"]
        progress["progress"]
        productivity["productivity"]
        ai["ai"]
        resume["resume"]
        application["application"]
        notification["notification"]
        analytics["analytics"]
        admin["admin"]
    end

    subgraph Data["Persistence & External Services"]
        PG["PostgreSQL 16 + pgvector<br/>(Flyway Migrations)"]
        RD["Redis 7<br/>(Cache, Rate Limits, Token Blacklist)"]
        FS["File Storage Abstraction<br/>(Local Volume / S3-ready for Resumes & Docs)"]
        Gemini["Google Gemini API<br/>(LLM + Structured JSON + Embeddings)"]
    end

    UI -->|HTTPS JSON + Bearer JWT| Filter
    Filter --> Controllers
    Controllers --> Backend
    Backend --> PG
    Backend --> RD
    resume --> FS
    ai --> Gemini
```

### 2.1 Why Modular Monolith?
1. **Strict Domain Boundaries**: Each of the 12 backend modules owns its controllers, services, DTOs, mappers, and repositories. Cross-module communication happens strictly via public `@Service` interfaces (never by injecting another module's `Repository`).
2. **Transactional Integrity**: Operations like completing a main topic (cascading to all subtopics, updating readiness cache, evaluating streak/daily goal completion, and unlocking downstream prerequisite topics) execute inside a single ACID database transaction.
3. **Operational Simplicity**: Single Spring Boot artifact, unified Flyway migration history, and deterministic local Docker Compose execution—while keeping clean seams if any module (e.g., `ai`) is later extracted.

---

## 3. Repository & Directory Structure

```text
guideplace/
├── docker-compose.yml              # PostgreSQL (pgvector), Redis, Backend, Frontend
├── .env.example                    # Template for required environment variables
├── .gitignore
├── docs/                           # Architecture, DB, API, Security, Roadmap docs
├── backend/                        # Spring Boot Maven project (with mvnw)
│   ├── pom.xml
│   ├── Dockerfile
│   └── src/
│       ├── main/
│       │   ├── java/com/placementcopilot/
│       │   │   ├── PlacementCopilotApplication.java
│       │   │   ├── common/         # BaseEntity, GlobalExceptionHandler, ApiResponse, SecurityUtils, StorageService
│       │   │   ├── config/         # Security, CORS, Redis, OpenAPI, Gemini, Jackson, Async
│       │   │   ├── auth/
│       │   │   ├── user/
│       │   │   ├── domain/
│       │   │   ├── roadmap/
│       │   │   ├── progress/
│       │   │   ├── productivity/
│       │   │   ├── ai/
│       │   │   ├── resume/
│       │   │   ├── application/
│       │   │   ├── notification/
│       │   │   ├── analytics/
│       │   │   └── admin/
│       │   └── resources/
│       │       ├── application.yml
│       │       ├── application-dev.yml
│       │       ├── application-prod.yml
│       │       ├── db/migration/   # Flyway V1__*.sql ...
│       │       └── prompts/        # Versioned Gemini prompt templates & JSON schemas
│       └── test/                   # Unit (JUnit 5 + Mockito) & Integration tests
└── frontend/                       # React + Vite + TypeScript project
    ├── package.json
    ├── Dockerfile
    ├── playwright.config.ts
    └── src/
        ├── app/                    # Router, Providers, QueryClient, ThemeProvider
        ├── components/             # Reusable UI primitives (shadcn/ui) & shared widgets
        ├── features/               # Feature modules aligned to backend APIs
        ├── layouts/                # AuthLayout, StudentLayout, AdminLayout
        ├── lib/                    # Axios/Fetch API client, Zod schemas, formatters
        ├── hooks/                  # Shared custom hooks (auth, theme, debounce)
        └── types/                  # Shared TypeScript API DTO contracts
```

---

## 4. Backend Module Responsibilities (12 Mandatory Modules)

Every module adheres strictly to `Controller -> Service -> Repository -> Database` using DTOs at API boundaries.

| Module | Package | Core Responsibilities | Primary Tables Owned |
| :--- | :--- | :--- | :--- |
| **`auth`** | `com.placementcopilot.auth` | Registration, student/admin login, BCrypt password verification, JWT access token generation/validation, stateful refresh token rotation & revocation, password change, logout blacklisting in Redis. | `users`, `roles`, `user_roles`, `refresh_tokens` |
| **`user`** | `com.placementcopilot.user` | Student profile management (college, graduation year, target role, bio, timezone, daily study target), user settings, strict current-user isolation. | `student_profiles` |
| **`domain`** | `com.placementcopilot.domain` | Domain catalog (8 initial domains), automatic enrollment of `Common Foundation` on registration, student domain selection/deselection, canonical two-level syllabus (`Topic -> Subtopics`) lookup, `domain_topics` mapping, learning resource retrieval, syllabus version awareness. | `domains`, `topics`, `subtopics`, `domain_topics`, `learning_resources`, `syllabus_versions` |
| **`roadmap`** | `com.placementcopilot.roadmap` | Prerequisite DAG evaluation, per-track study queue ordering, topic eligibility (`LOCKED`, `UNLOCKED`, `IN_PROGRESS`, `COMPLETED`), Completed Vault queries, recommended next-best topic. | `topic_prerequisites` (reads `domain`, `progress`) |
| **`progress`** | `com.placementcopilot.progress` | Independent subtopic completion/uncompletion, automatic main-topic completion when all subtopics complete, manual main-topic completion cascading to all subtopics, track readiness calculation, deduplicated overall readiness calculation, Redis caching & invalidation of readiness snapshots. | `user_topic_progress`, `user_subtopic_progress` |
| **`productivity`** | `com.placementcopilot.productivity` | Daily goals (3 structured daily goal slots + custom goals), goal completion, study session logging (timer/manual), streak calculation & `streak_history` updates, activity heatmap & weekly progress aggregation. | `daily_goals`, `study_sessions`, `streak_history` |
| **`ai`** | `com.placementcopilot.ai` | Gemini API client, prompt template registry, structured JSON schema validation, Study Assistant, Mock Interview, Answer Evaluation, Practice Question Generator, Personalized AI Mentor, AI rate limiting & usage logging, future RAG ingestion/retrieval pipeline. | `ai_sessions`, `ai_messages`, `ai_evaluations`, `ai_usage_logs`, `ai_configs`, `rag_documents`, `rag_chunks` |
| **`resume`** | `com.placementcopilot.resume` | Secure PDF/DOCX upload validation (MIME/magic-byte check, size cap), text extraction, resume versioning/default selection, Resume Analyzer & Resume-JD Matching orchestration (delegating LLM inference to `ai`). | `resumes`, `resume_analyses` |
| **`application`** | `com.placementcopilot.application` | Job Application Kanban tracker (`WISHLIST -> APPLIED -> ONLINE_ASSESSMENT -> INTERVIEW -> OFFER` + `REJECTED`), stage transition audit events, notes, deadlines, resume linkage. | `applications`, `application_events` |
| **`notification`** | `com.placementcopilot.notification` | In-app notifications (streak reminders, milestone completions, interview reminders, syllabus updates), mark read/unread, notification preference toggles. | `notifications`, `notification_preferences` |
| **`analytics`** | `com.placementcopilot.analytics` | Student dashboard summaries (readiness trends, weekly study minutes, topic velocity, application funnel) and platform-wide aggregations for Admin. | Read-only aggregations across modules |
| **`admin`** | `com.placementcopilot.admin` | Student lifecycle management (enable/disable, inspect summary), Domain/Topic/Subtopic CRUD, `domain_topics` assignment, prerequisite DAG editing with cycle prevention, weight management, syllabus versioning (`DRAFT -> PUBLISHED -> ARCHIVED`), learning resource management, AI config management, immutable audit logging. | `audit_logs` + admin services calling module domain services |

---

## 5. Cross-Cutting Infrastructure Components

### 5.1 PostgreSQL + Flyway + pgvector
- **Engine**: PostgreSQL 16 (`pgvector/pgvector:pg16`).
- **Migrations**: Versioned Flyway SQL scripts (`V1__init_extensions_and_auth.sql`, `V2__domains_and_syllabus.sql`, etc.). Zero Hibernate `ddl-auto: update` in production (`spring.jpa.hibernate.ddl-auto=validate`).
- **pgvector**: `CREATE EXTENSION IF NOT EXISTS vector;` initialized in `V1` so schema supports RAG vector indexes cleanly when the RAG phase is implemented.

### 5.2 Redis Caching & Rate Limiting
- **Caching**:
  - `readiness:{userId}` — Cached readiness breakdown (invalidated transactionally on any subtopic/topic toggle or domain enrollment change).
  - `syllabus:published:{domainId}` — Published syllabus graph cache (invalidated when Admin publishes a new syllabus version).
  - `ai:config:{feature}` — Active Gemini model & prompt parameters.
- **Rate Limiting**: Sliding-window / token-bucket counters in Redis keyed by IP (for `/auth/**`) and `userId` (for `/ai/**`, `/resumes/**`, and general API).
- **Security State**: Revoked JWT `jti` entries (until token expiry) stored in Redis for immediate logout/compromise invalidation.

### 5.3 Architectural Rules & Decisions Requiring Explicit Confirmation
To avoid silent architectural decisions (Master Rule #14), the following design choices are explicitly documented for review:
1. **Shared Topic Mapping (`domain_topics`)**: Because shared topics must not be duplicated and must not be double-counted in readiness, `topics` are canonical entities linked to `domains` via `domain_topics`.
2. **Overall Readiness Deduplication & Eligible Syllabus Definition**:
   - Each topic's weight is split equally across its active subtopics.
   - **Track Readiness** = `(sum of completed subtopic weights in domain / sum of total active topic weights in domain) * 100`. (Active/published syllabus topics of the track constitute the eligible syllabus for that track so readiness increases monotonically as prerequisites are unlocked and completed, rather than dropping artificially when new topics unlock.)
   - **Overall Readiness** = Deduplicated union of all active topics across `Common Foundation` + the student's selected domains (`user_domains`). Each topic is counted **once**, weighted by `(topic.weight * max_enrolled_domain_priority_weight)`, ensuring a true `[0, 100]%` weighted aggregation with zero double-counting.
3. **Java Target Bytecode**: Local environment runs JDK `25.0.2`. Backend Maven configuration will target **Java 21 LTS** bytecode (with Docker running `eclipse-temurin:21-jdk`) to guarantee 100% compatibility with Spring Boot 3.4/3.5, Hibernate 6.6, and Flyway.
4. **Gemini Integration Mechanism**: Use Spring `RestClient` directly against the Gemini `v1beta` REST API (`generateContent` and `embedContent`) rather than unstable third-party wrappers, giving first-class support for `responseMimeType: "application/json"`, `responseSchema`, `systemInstruction`, and exact token metadata extraction.
