# PlacementCopilot — Phase 7 Implementation Report

**Execution Phase:** Phase 7 (corresponding to **Original Roadmap Phase 9**: Job Application Tracker, Notifications & Student Analytics)  
**Primary Migration:** `backend/src/main/resources/db/migration/V9__applications_notifications.sql`

---

## 1. Architecture & Scope Summary

Phase 7 delivers three tightly integrated placement tracking and visibility systems powered strictly by live PostgreSQL queries—without hardcoded metrics or mock charts:

1. **Job Application Tracker (`com.placementcopilot.application`)**: 6-stage Kanban pipeline (`WISHLIST`, `APPLIED`, `ONLINE_ASSESSMENT`, `INTERVIEW`, `OFFER`, `REJECTED`), domain/resume linking, URL validation (`http://` / `https://` only), chronological immutable `application_events` timeline, and full IDOR isolation (`404` for unauthorized access).
2. **In-App Notifications & Preferences (`com.placementcopilot.notification`)**: Event-driven in-app alerts, unread counter polling (`GET /api/v1/notifications/unread-count`), paginated feed (`GET /api/v1/notifications`), read/read-all actions, preference toggles (`notification_preferences`), and automatic `APPLICATION_MILESTONE` alerts triggered on stage transitions to `INTERVIEW` or `OFFER`.
3. **Student Overview & 30-Day Activity Analytics (`com.placementcopilot.analytics`)**: Real-time aggregation combining curriculum readiness, study streaks, 7-day study velocity, core goal progress, latest ATS/AI mock scores, 6-stage job application funnel counts, unread notifications, and a chronological daily activity trend series.

---

## 2. Database Schema (`V9__applications_notifications.sql`)

| Table | Key Columns | Integrity Constraints & Indexes |
| --- | --- | --- |
| `job_applications` | `id`, `user_id`, `company_name`, `role_title`, `stage`, `domain_id`, `resume_id`, `job_url`, `location`, `ctc_or_stipend`, `applied_date`, `next_action_date`, `notes`, `display_order` | FKs to `users(id)` (`ON DELETE CASCADE`), `domains(id)` (`ON DELETE SET NULL`), `resumes(id)` (`ON DELETE SET NULL`); `CHECK` constraint on 6 stages; indexes `idx_job_apps_user_stage`, `idx_job_apps_user_created` |
| `application_events` | `id`, `application_id`, `from_stage`, `to_stage`, `note`, `created_at` | FK to `job_applications(id)` (`ON DELETE CASCADE`); `CHECK` on `to_stage`; chronological index `idx_app_events_app_created` |
| `notifications` | `id`, `user_id`, `type`, `title`, `message`, `action_url`, `is_read`, `read_at` | FK to `users(id)` (`ON DELETE CASCADE`); `CHECK` on 6 notification types (`STREAK_RISK`, `TOPIC_UNLOCKED`, `MILESTONE`, `INTERVIEW_REMINDER`, `SYLLABUS_UPDATE`, `APPLICATION_MILESTONE`); index `idx_notifications_user_unread` |
| `notification_preferences` | `id`, `user_id`, `in_app_enabled`, `streak_reminders_enabled`, `milestone_alerts_enabled`, `application_reminders_enabled`, `syllabus_updates_enabled` | FK to `users(id)` (`ON DELETE CASCADE`); `UNIQUE (user_id)` constraint `uq_notif_prefs_user` |

*Test Compatibility Note:* `backend/src/test/java/com/placementcopilot/config/TestFlywayConfig.java` executes `V9__applications_notifications.sql` cleanly on H2 in-memory tests after creating H2-compatible Phase 6 tables, while live PostgreSQL 16 executes `V1`–`V9` natively via Flyway.

---

## 3. Backend Implementation Inventory

### 3.1 Job Application Module (`com.placementcopilot.application`)
- **Entities**: `JobApplication`, `ApplicationEvent`
- **Repositories**: `JobApplicationRepository`, `ApplicationEventRepository`
- **DTOs**: `CreateApplicationRequest`, `UpdateApplicationRequest`, `MoveApplicationStageRequest`, `ApplicationSummaryDto`, `ApplicationEventDto`, `ApplicationDetailDto`
- **Service**: `ApplicationService` (enforces ownership checks, validates `http(s)` `jobUrl`, verifies linked `domainId`/`resumeId` ownership, records `CREATED` and stage-transition events in `application_events`, and emits milestone notifications on `INTERVIEW` / `OFFER`).
- **Controller (`ApplicationController` — `/api/v1/applications`)**:
  - `GET /api/v1/applications?stage=&search=` — Filter/list student applications
  - `POST /api/v1/applications` — Create application + initial `CREATED` event
  - `GET /api/v1/applications/{applicationId}` — Application detail + ordered `application_events` timeline
  - `PATCH|PUT /api/v1/applications/{applicationId}` — Update metadata and domain/resume linkage
  - `PATCH /api/v1/applications/{applicationId}/stage` — Move stage and append immutable timeline event
  - `DELETE /api/v1/applications/{applicationId}` — Delete application

### 3.2 Notification Module (`com.placementcopilot.notification`)
- **Entities**: `Notification`, `NotificationPreference`
- **Repositories**: `NotificationRepository`, `NotificationPreferenceRepository`
- **DTOs**: `NotificationDto`, `NotificationFeedResponse`, `UnreadCountDto`, `NotificationPreferencesDto`, `UpdateNotificationPreferencesRequest`
- **Service**: `NotificationService` (evaluates user opt-in/opt-out flags before persisting notifications; isolates reads/updates by `userId` returning `404` across users).
- **Controller (`NotificationController` — `/api/v1/notifications`)**:
  - `GET /api/v1/notifications?unreadOnly=&page=&size=`
  - `GET /api/v1/notifications/unread-count`
  - `PATCH /api/v1/notifications/{notificationId}/read`
  - `PATCH|POST /api/v1/notifications/read-all`
  - `GET /api/v1/notifications/preferences`
  - `PATCH|PUT /api/v1/notifications/preferences`

### 3.3 Analytics Module (`com.placementcopilot.analytics`)
- **DTOs**: `StudentDashboardOverviewDto`, `StudentActivityTrendDto`
- **Service**: `StudentAnalyticsService` (aggregates live metrics from `ProgressService`, `RoadmapService`, `ProductivityService`, `ResumeRepository`, `ResumeAnalysisRepository`, `AiEvaluationRepository`, `JobApplicationRepository`, and `NotificationService`).
- **Controller (`AnalyticsController` — `/api/v1/analytics`)**:
  - `GET /api/v1/analytics/student/overview`
  - `GET /api/v1/analytics/student/trend?days=30`

---

## 4. Frontend Implementation Inventory

- **Types & API Clients**:
  - `frontend/src/types/api.ts`: Phase 7 interfaces (`ApplicationStage`, `ApplicationSummaryDto`, `ApplicationEventDto`, `ApplicationDetailDto`, `NotificationDto`, `NotificationFeedResponse`, `NotificationPreferencesDto`, `StudentDashboardOverviewDto`, `StudentActivityTrendDto`).
  - `frontend/src/features/applications/applicationsApi.ts` & `applicationSchemas.ts` (Zod validation + `APPLICATION_STAGES` / `APPLICATION_STAGE_LABELS`).
  - `frontend/src/features/notifications/notificationsApi.ts` & `NotificationBellPopover.tsx`.
  - `frontend/src/features/dashboard/analyticsApi.ts`.
- **Pages & Shell Integration**:
  - `frontend/src/pages/ApplicationsPage.tsx` (`/app/applications`): 6-column Kanban board, stage move selector, search filter, create/edit modal, and **Application Event History** drawer with stage transition notes.
  - `frontend/src/pages/NotificationsPage.tsx` (`/app/notifications`): Full notification center with unread-only filter, single/bulk mark-read actions, and live preference toggles.
  - `frontend/src/pages/WorkspaceHomePage.tsx` (`/app`): Upgraded student dashboard consuming `/analytics/student/overview` and `/analytics/student/trend?days=30` (readiness, streak, 7-day study velocity, ATS/AI eval summary, 6-stage pipeline funnel, 30-day study minutes trend chart, next recommended topics, and quick workspace links).
  - `frontend/src/layouts/AppShell.tsx` & `frontend/src/app/router.tsx`: Integrated header `NotificationBellPopover`, sidebar navigation links (`Job Tracker`, `Notifications`), and student routes.
