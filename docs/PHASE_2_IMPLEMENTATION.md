# PlacementCopilot — Phase 2 Implementation Documentation

> **Phase**: 2 (Domain Management, Canonical Two-Level Syllabus Engine & Smart Roadmap)  
> **Date**: 2026-12-01  
> **Base Blueprint**: Phase 0 Architecture Documents (`docs/architecture/*`, `docs/database/*`, `docs/api/*`) & Approved Phase 1 Foundation

---

## 1. Pre-Implementation Audit & Preserved Phase 1 Boundaries

- **Preserved Phase 1 Functionality**: All Phase 1 authentication, JWT access tokens, HttpOnly refresh token rotation/reuse detection, `CookieCsrfOriginFilter`, `SecurityConfig`, `UserAccountService`, `StudentProfileService`, and Phase 1 frontend auth/profile flows remain intact and verified.
- **Pre-Existing Phase 2 Artifacts Audited**:
  - `V2__domains_syllabus_roadmap_progress.sql`, `V3__seed_initial_domains_and_syllabus.sql`, and `domain/` entities, repositories, DTOs, `DomainCatalogService`, and `DomainEnrollmentService` were present in the workspace.
  - **Audit Defect Fixed**: `V3__seed_initial_domains_and_syllabus.sql` contained a foreign-key typo on subtopic `50000000-0000-0000-0000-000000001703` (`30000000-0000-0000-0000-000000001703` instead of `30000000-0000-0000-0000-000000000017`), which caused Flyway `V3` to fail. Fixed in `V3`.
  - **Schema Addition (`V4__audit_logs.sql`)**: Added immutable `audit_logs` table via a new Flyway migration without modifying `V1`.

---

## 2. Database Schema & Migrations

- `V2__domains_syllabus_roadmap_progress.sql`:
  - `syllabus_versions` (`DRAFT`, `PUBLISHED`, `ARCHIVED`, `snapshot_json`)
  - `domains` (`is_mandatory`, `default_readiness_weight`, `display_order`, `is_active`)
  - `topics` (canonical Level-1 topics; **no** `domain_id` column)
  - `domain_topics` (joins `domains`, `topics`, `syllabus_versions` with `UNIQUE (domain_id, topic_id, syllabus_version_id)` and `display_order`)
  - `subtopics` (strict Level-2 leaf nodes under `topic_id`, `UNIQUE (topic_id, title)`)
  - `topic_prerequisites` (main-topic DAG edges with `UNIQUE (topic_id, prerequisite_topic_id)` and `CHECK (topic_id <> prerequisite_topic_id)`)
  - `learning_resources` (topic/subtopic curated links)
  - `user_domains` (`UNIQUE (user_id, domain_id)`, `priority_weight > 0`)
  - `user_topic_progress` (`UNIQUE (user_id, topic_id)`, `status`, `completion_source`, `notes`)
  - `user_subtopic_progress` (`UNIQUE (user_id, subtopic_id)`, `is_completed`, `completed_at`)
- `V3__seed_initial_domains_and_syllabus.sql`:
  - Seeds published syllabus version `v1.0.0`, 8 domains (`Common Foundation` as mandatory + 7 career domains: `Java Backend Development`, `AI/ML Engineering`, `Full Stack Development`, `Data Science`, `Data Analytics`, `Cybersecurity`, `Cloud & DevOps`), 26 canonical topics, 80 Level-2 subtopics, 25 acyclic prerequisite edges, and sample curated learning resources.
- `V4__audit_logs.sql`:
  - `audit_logs` (`actor_user_id`, `actor_email`, `action`, `entity_type`, `entity_id`, `before_state`, `after_state`, `ip_address`, timestamps).

---

## 3. Domain Priority Weights & Readiness Formula

- **Domain Priority Weights** (from `DATABASE_DESIGN.md` §2.4 & `V3` seed):
  - `Common Foundation` has `default_readiness_weight = 1.00`.
  - Each career specialization domain has `default_readiness_weight = 1.25`.
  - When a student enrolls in a domain, `user_domains.priority_weight` is initialized to that domain's `default_readiness_weight` (unless overridden with a positive `priorityWeight` via `PUT /api/v1/domains/me` or `POST /api/v1/domains/me/{domainId}`).
- **Subtopic Weight**: For any active topic $t$ with $N_t > 0$ active subtopics, each subtopic receives equal weight $w_s = \frac{w_t}{N_t}$.
- **Track Readiness ($d$)**:
  - Denominator includes **all** active published topics $T_d$ mapped to track $d$, including locked topics.
  - $\text{Readiness}_d = \frac{\sum_{t \in T_d} \left( w_t \cdot \frac{\text{completed\_subtopics}(u, t)}{N_t} \right)}{\sum_{t \in T_d} w_t} \times 100$
- **Overall Deduplicated Readiness**:
  - Let $T_{\text{union}} = \bigcup_{d \in D_u} T_d$ so each canonical shared topic $t$ appears **once**.
  - Let $\alpha_t = \max_{d \in D_u : t \in T_d} \text{user\_domains.priority\_weight}(u, d)$.
  - $\text{OverallReadiness}_u = \frac{\sum_{t \in T_{\text{union}}} \left( \alpha_t \cdot w_t \cdot \frac{\text{completed\_subtopics}(u, t)}{N_t} \right)}{\sum_{t \in T_{\text{union}}} \left( \alpha_t \cdot w_t \right)} \times 100$
  - Includes disclaimer: `"Represents learning progress, not actual placement probability"`.

---

## 4. Implemented Backend Modules & Endpoints

### `auth` & `user` Additions
- `AuthService.register(...)` now automatically enrolls `Common Foundation` via `DomainEnrollmentService.ensureMandatoryDomainsEnrolled(userId)` in the registration transaction.
- `PATCH /api/v1/users/me/onboarding`: Persists `targetRole`, `dailyStudyMinutesTarget`, `onboardingCompleted = true`, and selected career domains while retaining `Common Foundation`.

### `domain` (`com.placementcopilot.domain`)
- `GET /api/v1/domains` — Active domains with topic count & total weight from the active published syllabus.
- `GET /api/v1/domains/me` — Enrolled domains (always includes `Common Foundation`) with per-track `readinessPercent`.
- `PUT /api/v1/domains/me` — Replaces optional domain selection (auto-retains `Common Foundation`).
- `POST /api/v1/domains/me/{domainId}` — Enrolls an additional domain (`409 DUPLICATE_DOMAIN_ENROLLMENT` on duplicates).
- `DELETE /api/v1/domains/me/{domainId}` — Removes an optional domain (`400 MANDATORY_DOMAIN_LOCKED` for `Common Foundation`) while preserving canonical `user_topic_progress` & `user_subtopic_progress`.
- `GET /api/v1/domains/{domainId}/syllabus` — Active published 2-level syllabus for the domain.

### `progress` (`com.placementcopilot.progress`)
- `PATCH /api/v1/progress/subtopics/{subtopicId}` — Toggles subtopic completion (`409 TOPIC_LOCKED` if prerequisites incomplete; `403 DOMAIN_NOT_ENROLLED` if not enrolled). Auto-completes parent topic (`AUTO_SUBTOPICS`) when all active subtopics are completed, and reverts to `IN_PROGRESS` / `NOT_STARTED` on reopen.
- `PATCH /api/v1/progress/topics/{topicId}` — Atomically marks main topic and all active subtopics complete (`MANUAL_TOPIC`) or incomplete (`NOT_STARTED`).
- `PATCH /api/v1/progress/topics/{topicId}/notes` — Updates revision notes (max 10,000 chars).
- `GET /api/v1/progress/readiness` — Returns cached/computed track and deduplicated overall readiness (`ReadinessCacheService` / `InMemoryReadinessCacheService`, invalidated on progress, enrollment, or syllabus mutations).

### `roadmap` (`com.placementcopilot.roadmap`)
- `GET /api/v1/roadmap/tracks/{domainId}/queue?status=ALL|UNLOCKED|IN_PROGRESS|LOCKED|COMPLETED` — Evaluates DAG prerequisites (including cross-track prerequisites), determines `COMPLETED` / `UNLOCKED` / `LOCKED`, highlights one `currentFocusTopicId` per track, returns `blockingPrerequisites` and `lockExplanation`.
- `GET /api/v1/roadmap/topics/{topicId}` — Canonical main-topic detail view with shared domain badges, prerequisite statuses, subtopics, resources, and notes.
- `GET /api/v1/roadmap/vault?domainId=&search=&page=0&size=20` — Paginated, deduplicated Completed Vault of finished canonical topics.
- `GET /api/v1/roadmap/next-recommended` — Top unlocked/in-progress deduplicated topics across enrolled tracks.

### `admin` (`com.placementcopilot.admin`, `@PreAuthorize("hasRole('ADMIN')")`)
- Domain CRUD & activation/deactivation: `GET/POST /api/v1/admin/domains`, `PUT /api/v1/admin/domains/{domainId}`.
- Canonical Topic & Weight CRUD: `GET/POST /api/v1/admin/topics`, `PUT /api/v1/admin/topics/{topicId}`.
- Domain-Topic Mapping & Ordering: `GET/PUT /api/v1/admin/domains/{domainId}/topics`.
- Strict Level-2 Subtopic CRUD: `POST /api/v1/admin/topics/{topicId}/subtopics`, `PUT/DELETE /api/v1/admin/subtopics/{subtopicId}` (with parent completion recalculation).
- Prerequisite DAG Management: `GET/POST /api/v1/admin/prerequisites`, `DELETE /api/v1/admin/prerequisites/{edgeId}` (rejects self-loops and multi-hop cycles with `400 PREREQUISITE_CYCLE`).
- Learning Resources: `GET/POST /api/v1/admin/resources`, `PUT/DELETE /api/v1/admin/resources/{resourceId}`.
- Syllabus Versioning, Validation & Lifecycle: `GET/POST /api/v1/admin/syllabus-versions`, `GET /api/v1/admin/syllabus-versions/{versionId}/validate`, `POST .../publish`, `POST .../deactivate`.
- Audit Trail: `GET /api/v1/admin/audit-logs`.

---

## 5. Implemented Frontend Routes & Components

### Student Pages (`/app/*`, wrapped in `ProtectedRoute` + `AppShell`)
- `/app/domains` (`DomainSelectionPage`): Mandatory `Common Foundation` card, multi-select career tracks, add/remove individual tracks with progress-preservation safeguard notice.
- `/app/roadmap` & `/app/roadmap/tracks/:domainId` (`RoadmapsPage`): Overall deduplicated readiness bar (with disclaimer), Recommended Next Focus strip, separate `Common Foundation` banner + career track tabs, status filter pills, vertical roadmap/stepper with highlighted Current Focus, expandable subtopic checklists, and muted Locked cards with prerequisite explanations.
- `/app/roadmap/topics/:topicId` (`TopicDetailPage`): Full canonical topic detail, Locked Topic prerequisite breakdown, independent subtopic checklist, manual complete/reopen toggle, resources, and persistent revision notes.
- `/app/vault` (`CompletedVaultPage`): Searchable, track-filterable Completed Vault with inline revision note editing.

### Admin Pages (`/admin/*`, wrapped in `AdminRoute` + `AppShell`)
- `/admin/domains` (`AdminDomainsPage`): Create, edit, reorder, activate/deactivate domains.
- `/admin/syllabus` (`AdminSyllabusPage`): Canonical topic editor, Level-2 subtopic editor, and domain-topic mapping & ordering builder.
- `/admin/prerequisites` (`AdminPrerequisitesPage`): Prerequisite edge manager with cycle rejection error alerts.
- `/admin/versions` (`AdminVersionsPage`): Draft creation/cloning, pre-publication validation report, publish & deactivate actions.
- `/admin/audit-logs` (`AdminAuditLogsPage`): Paginated admin mutation audit trail.

---

## 6. Strict Phase 2 Exclusions Confirmed

The following features were intentionally excluded from Phase 2:
- Daily goals and streaks
- Gemini AI Coach / Study Assistant / Question Generator
- Mock Interview & Answer Evaluation
- Resume Analyzer & JD Matching
- RAG & `pgvector` ingestion/retrieval
- Job Application Tracker
- Notification automation & full analytics dashboard
