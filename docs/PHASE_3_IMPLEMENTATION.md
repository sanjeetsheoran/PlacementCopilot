# PlacementCopilot — Phase 3 Implementation Documentation

> **Execution Phase**: Phase 3 (Original Roadmap Phase 5 — Daily Productivity, Goals, Study Sessions & Streak Engine)  
> **Date**: 2026-12-02  
> **Migration**: `V5__productivity_and_streaks.sql`  
> **Base Blueprint**: `docs/architecture/DEVELOPMENT_ROADMAP.md`, `docs/database/DATABASE_DESIGN.md`, `docs/api/API_SPECIFICATION.md`, `docs/architecture/FRONTEND_ARCHITECTURE.md`

---

## 1. Preserved Phase 1 & Phase 2 Boundaries

- **Zero Modification of Phase 1 / Phase 2 Code**:
  - `auth`, `user`, `domain`, `roadmap`, `progress`, and `admin` Java packages, plus Flyway migrations `V1` through `V4`, remain untouched.
  - Cross-module integration uses existing service beans (`StudentProfileService`, `DomainCatalogService`, `RoadmapService`) without breaking encapsulation or modifying Phase 1/2 contracts.
- **Deterministic Clock Injection**:
  - Added `com.placementcopilot.config.TimeConfig` exposing `Clock.systemUTC()` (`systemClock`) so `ProductivityService` resolves UTC instants and converts dates using the user's configured `ZoneId` cleanly in both production and deterministic unit tests.

---

## 2. Database Schema & Migration (`V5__productivity_and_streaks.sql`)

Created `backend/src/main/resources/db/migration/V5__productivity_and_streaks.sql` compatible with both PostgreSQL 16 and H2 (`MODE=PostgreSQL`):

1. **`daily_goals`** (`com.placementcopilot.productivity.entity.DailyGoal`):
   - Columns: `id` (`UUID`), `user_id` (`UUID`, FK -> `users(id) ON DELETE CASCADE`), `goal_date` (`DATE`), `slot_type` (`CORE` | `CUSTOM`), `slot_number` (`1..3` for `CORE`, `NULL` for `CUSTOM`), `title`, optional `domain_id` (`ON DELETE SET NULL`), optional `topic_id` (`ON DELETE SET NULL`), optional `target_minutes`, `is_completed`, `completed_at`, `created_at`, `updated_at`.
   - Constraints & Indexes:
     - `uq_daily_goals_user_date_slot UNIQUE (user_id, goal_date, slot_number)` enforces uniqueness of `(user_id, goal_date, slot_number)` for `CORE` slots while permitting unlimited `CUSTOM` rows with `slot_number IS NULL` in both PostgreSQL and H2.
     - `ck_daily_goals_slot_type`, `ck_daily_goals_slot_number`, `ck_daily_goals_target_minutes`.
     - Composite index `idx_daily_goals_user_date (user_id, goal_date, slot_type, slot_number)`.

2. **`study_sessions`** (`com.placementcopilot.productivity.entity.StudySession`):
   - Columns: `id` (`UUID`), `user_id` (`UUID`, FK -> `users(id) ON DELETE CASCADE`), optional `domain_id` / `topic_id` / `subtopic_id` (`ON DELETE SET NULL`), `session_date` (`DATE` in user's local timezone), `mode` (`TIMER` | `MANUAL`), `status` (`ACTIVE` | `COMPLETED`), `started_at`, `ended_at`, `duration_minutes`, `notes`, `created_at`, `updated_at`.
   - Constraints & Indexes:
     - `ck_study_sessions_mode`, `ck_study_sessions_status`, `ck_study_sessions_duration` (`0..1440`), `ck_study_sessions_completed_bounds` (`status = 'ACTIVE' OR (ended_at IS NOT NULL AND duration_minutes BETWEEN 1 AND 1440)`).
     - Composite indexes `idx_study_sessions_user_date (user_id, session_date DESC, started_at DESC)` and `idx_study_sessions_user_status (user_id, status)`.

3. **`streak_history`** (`com.placementcopilot.productivity.entity.StreakHistory`):
   - Columns: `id` (`UUID`), `user_id` (`UUID`, FK -> `users(id) ON DELETE CASCADE`), `activity_date` (`DATE`), `minutes_studied`, `goals_completed`, `streak_count`, `streak_qualified`, `created_at`, `updated_at`.
   - Constraints & Indexes:
     - `uq_streak_history_user_date UNIQUE (user_id, activity_date)`, non-negative check constraints, and `idx_streak_history_user_date (user_id, activity_date DESC)`.

Hibernate schema validation (`spring.jpa.hibernate.ddl-auto=validate`) passes cleanly on both PostgreSQL 16.15 and H2 2.3.

---

## 3. Backend Module (`com.placementcopilot.productivity`)

### Repositories
- `DailyGoalRepository`: Loads user goals by local `goalDate` ordered by `slotType` (`CORE` then `CUSTOM`), `slotNumber`, `createdAt` with `LEFT JOIN FETCH` on `domain` and `topic`; enforces user ownership on single-record queries; counts completed goals per date.
- `StudySessionRepository`: Finds `ACTIVE` timer sessions for a user, paginates date-bounded sessions (`LEFT JOIN FETCH` on `domain`, `topic`, `subtopic` with explicit `countQuery`), and aggregates `SUM(durationMinutes)` for `COMPLETED` sessions per `(userId, sessionDate)`.
- `StreakHistoryRepository`: Queries chronological user activity rows and bounded `[startDate, endDate]` ranges for heatmaps.

### Service Rules (`ProductivityService`)
- **Timezone Resolution**: Reads `studentProfileService.getCurrentProfile(userId).timezone()` and defaults cleanly to `Asia/Kolkata` when absent (e.g., admin accounts) or invalid.
- **Daily Goals**:
  - `getGoalsForDate(userId, date)` resolves the target local date and idempotently initializes missing `CORE` slots `1..3` (pre-populating titles/domain/topic links from `RoadmapService.getNextRecommended(userId)` or default study goals when no recommendations remain).
  - `createCustomGoal(userId, request)` creates `CUSTOM` goals (`slotNumber = null`).
  - `updateGoal(userId, goalId, request)` updates title, domain/topic link, `targetMinutes`, and completion (`completedAt` timestamp + streak recalculation). Enforces owner isolation (`404` when owned by another user).
  - `deleteCustomGoal(userId, goalId)` deletes `CUSTOM` goals and recalculates streak if completed; rejects deleting `CORE` slots with `400 CORE_GOAL_CANNOT_BE_DELETED`.
- **Live Study Timer & Manual Sessions**:
  - `startTimer` rejects concurrent running timers with `409 ACTIVE_TIMER_EXISTS`, stores `mode = TIMER`, `status = ACTIVE`, and derives `sessionDate` from `Instant.now(clock)` in the user's `ZoneId`.
  - `getActiveTimer` returns the active timer or empty (`HTTP 204 No Content`).
  - `stopActiveTimer` / `stopTimerById` throw `409 NO_ACTIVE_TIMER` or `409 TIMER_ALREADY_STOPPED` when invalid, compute elapsed minutes (`max(1, min(1440, ceil(elapsedSeconds / 60)))`), finalize `COMPLETED`, and recalculate streak history.
  - `logManualSession` validates `durationMinutes` (`1..1440`), rejects future local dates with `400 FUTURE_SESSION_DATE`, stores `mode = MANUAL`, `status = COMPLETED`, and recalculates streak history.
  - `listSessions` enforces `from <= to` (`400 INVALID_DATE_RANGE`) using non-null date bounds compatible with PostgreSQL JPQL parameter typing.
- **Streak, Heatmap & Weekly Summary**:
  - Qualifying day rule: `minutesStudied > 0 || goalsCompleted > 0`.
  - `recalculateStreakForDate` updates `minutesStudied`, `goalsCompleted`, and `streakQualified` for `activityDate`, then recomputes consecutive day chains (`prevDate.plusDays(1)` increments; gaps reset to `1`, non-qualifying days `0`).
  - `getStreakSummary` returns `currentStreak` (from today if qualified, else carried from yesterday if qualified, else `0`), `longestStreak`, `studiedToday`, `todayMinutes`, `todayGoalsCompleted`, `currentDate`, and `timezone`.
  - `getHeatmap(days)` validates `7 <= days <= 365` and returns every consecutive date `[today - (days - 1), today]` zero-filled with intensity level `0..4`.
  - `getWeeklySummary` summarizes the trailing 7 local days (`totalMinutes`, `totalGoalsCompleted`, `dailyAverageMinutes`, `activeDaysCount`, and daily `days`).

### REST Endpoints (`ProductivityController` — `/api/v1/productivity`, `@PreAuthorize("hasAnyRole('STUDENT', 'ADMIN')")`)
- `GET /api/v1/productivity/goals?date=YYYY-MM-DD`
- `POST /api/v1/productivity/goals` (`201 Created`)
- `PATCH /api/v1/productivity/goals/{goalId}`
- `DELETE /api/v1/productivity/goals/{goalId}` (`204 No Content`)
- `POST /api/v1/productivity/sessions/timer/start` (`201 Created`)
- `GET /api/v1/productivity/sessions/timer/active` (`200 OK` or `204 No Content`)
- `POST /api/v1/productivity/sessions/timer/stop`
- `POST /api/v1/productivity/sessions/timer/{sessionId}/stop`
- `POST /api/v1/productivity/sessions/manual` (`201 Created`)
- `GET /api/v1/productivity/sessions?from=&to=&page=&size=`
- `GET /api/v1/productivity/streak`
- `GET /api/v1/productivity/heatmap?days=90`
- `GET /api/v1/productivity/weekly-summary`

---

## 4. Frontend Implementation (`frontend/src/`)

- **Types & API Client**:
  - `frontend/src/types/api.ts`: Added `DailyGoalDto`, `DailyGoalsResponse`, `StudySessionDto`, `StreakSummaryDto`, `HeatmapDayDto`, and `WeeklySummaryDto`.
  - `frontend/src/features/productivity/productivityApi.ts`: Typed `apiRequest` wrappers for all 13 backend productivity endpoints.
  - `frontend/src/features/productivity/productivitySchemas.ts`: Zod validation (`customGoalSchema`, `manualSessionSchema`).
- **UI Components**:
  - `frontend/src/features/productivity/DailyGoalsPanel.tsx`: Local date selector (Prev/Next/Today + date picker), distinct **Core Goals (Slots 1–3)** and **Custom Goals** sections, topic linking from enrolled published syllabi, inline goal completion toggles, custom goal creation form, and delete action restricted strictly to custom goals.
  - `frontend/src/features/productivity/StudyTimerCard.tsx`: Mounts `/sessions/timer/active` to resume active timers across refreshes with a live `HH:MM:SS` ticking clock, topic/notes selection, Start/Stop actions, Recent Study Sessions list, and an accessible **Log Manual Study Session** modal dialog.
  - `frontend/src/features/productivity/StreakHeatmapWidget.tsx`: Displays Current Streak, Longest Streak, Studied Today badge, Weekly Summary KPIs + 7-day bar breakdown, and a 90-day 5-level intensity grid with hover/focus date inspection.
- **Pages, Routing & Navigation**:
  - `frontend/src/pages/ProductivityPage.tsx`: Fetches enrolled domain syllabi via TanStack Query (`domainsApi.getMyDomains` + `domainsApi.getPublishedSyllabus`) and mounts `StreakHeatmapWidget`, `DailyGoalsPanel`, and `StudyTimerCard`.
  - `frontend/src/app/router.tsx`: Protected route `/app/productivity`.
  - `frontend/src/layouts/AppShell.tsx`: Added `Productivity & Streaks` sidebar/mobile nav link (`/app/productivity`).
  - `frontend/src/pages/WorkspaceHomePage.tsx`: Displays live **Daily Consistency & Study Streak** summary card and quick action link to `/app/productivity`.
