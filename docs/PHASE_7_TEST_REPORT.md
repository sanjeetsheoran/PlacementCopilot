# PlacementCopilot — Phase 7 Test & Verification Report

**Execution Phase:** Phase 7 (Job Application Tracker, Notifications & Student Analytics — Migration `V9`)  
**Verification Date:** 2026-12-02

---

## 1. Backend Verification

### 1.1 H2 In-Memory Full Build (`.\mvnw.cmd package`)
- **Command:** `$env:JAVA_HOME = "C:\Program Files\Java\jdk-21.0.10"; cd backend; .\mvnw.cmd package`
- **Outcome:** Exit code `0` (`BUILD SUCCESS`)
- **Test Summary:** `Tests run: 34, Failures: 0, Errors: 0, Skipped: 0`
  - Prior Phases 1–6 suite (`31` tests): all passed without regression.
  - Phase 7 Unit Tests (`ApplicationAndNotificationUnitTest`, `2` tests):
    1. `notificationRespectsDisabledApplicationPreferences`: verified suppressed notification persistence when `applicationRemindersEnabled=false`.
    2. `analyticsOverviewHandlesEmptyRecordsCleanlyWithoutHardcodedValues`: verified zeroed baseline on clean state without fabricated data.
  - Phase 7 Integration Test (`Phase7ApplicationsNotificationsAnalyticsIntegrationTest`, `1` end-to-end flow test):
    - Verified `401` on unauthenticated calls to `/api/v1/applications`, `/api/v1/notifications`, `/api/v1/analytics/student/overview`.
    - Verified `400 VALIDATION_ERROR` on invalid stage and `400 INVALID_URL` on unsafe `javascript:` `jobUrl`.
    - Verified full Kanban lifecycle (`WISHLIST` → `APPLIED` → `INTERVIEW` → `OFFER`) produces 4 chronological immutable `application_events`.
    - Verified automatic creation of 2 unread `APPLICATION_MILESTONE` notifications on `INTERVIEW` and `OFFER` transitions.
    - Verified cross-user IDOR protection (`404` for Student B accessing/modifying/deleting Student A's application or marking Student A's notification read).
    - Verified mark-read, mark-all-read (`204`), and notification preference toggle (`PATCH /api/v1/notifications/preferences`).
    - Verified live DB aggregation in `/api/v1/analytics/student/overview` and `/api/v1/analytics/student/trend?days=7` after logging a 45-minute study session alongside 2 job applications.

### 1.2 Live PostgreSQL 16 Verification (`pgvector/pgvector:pg16`, v16.15)
- **Setup:** Ephemeral `pgvector/pgvector:pg16` container started with `infrastructure/postgres/init.sql`, tested over JDBC on port `5433`, and removed cleanly afterward (`docker rm -f`).
- **Command:** `.\mvnw.cmd test` against `jdbc:postgresql://localhost:5433/placementcopilot` with `spring.jpa.hibernate.ddl-auto=validate`
- **Flyway History (`flyway_schema_history`):**
  - `V1` (`init auth users roles profiles`) — `t`
  - `V2` (`domains syllabus roadmap progress`) — `t`
  - `V3` (`seed initial domains and syllabus`) — `t`
  - `V4` (`audit logs`) — `t`
  - `V5` (`productivity and streaks`) — `t`
  - `V6` (`ai tables and configs`) — `t`
  - `V7` (`resumes and analyses`) — `t`
  - `V8` (`rag pgvector tables`) — `t`
  - `V9` (`applications notifications`) — `t`
- **Hibernate Validation (`ddl-auto=validate`):** Passed across all entities (Phases 1–7).
- **Test Summary:** `Tests run: 34, Failures: 0, Errors: 0, Skipped: 0` (`BUILD SUCCESS`).

---

## 2. Frontend Verification

- **Working Directory:** `frontend/`
- **Commands & Results:**
  1. `npm run typecheck` (`tsc --noEmit`): Exit code `0` (0 TypeScript errors).
  2. `npm test -- --run` (`vitest run --run`): Exit code `0`
     - **7 test files passed (`18 / 18` tests passed)**:
       - `src/test/authFlows.test.tsx` (5 tests)
       - `src/test/phase2Flows.test.tsx` (4 tests)
       - `src/test/phase3Productivity.test.tsx` (2 tests)
       - `src/test/phase4Ai.test.tsx` (1 test)
       - `src/test/phase5Resumes.test.tsx` (1 test)
       - `src/test/phase6Rag.test.tsx` (2 tests)
       - `src/test/phase7Flows.test.tsx` (3 tests):
         1. Live DB analytics overview, 6-stage funnel, 30-day trend chart & header notification unread badge on `WorkspaceHomePage`.
         2. Stage movement (`PATCH /applications/{id}/stage`) and **Application Event History** timeline drawer on `ApplicationsPage`.
         3. Notification single mark-read (`PATCH /notifications/{id}/read`) and live preference toggle (`PATCH /notifications/preferences`) on `NotificationsPage`.
  3. `npm run build` (`tsc -b && vite build`): Exit code `0` (`dist/assets/index-BLSY9uie.js` — 611.78 kB, built cleanly).
