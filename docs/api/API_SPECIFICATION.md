# PlacementCopilot — REST API Specification

> **Base URL**: `/api/v1`  
> **Content-Type**: `application/json` (except `multipart/form-data` for resume/document upload)  
> **OpenAPI / Swagger UI**: `/swagger-ui.html` (backed by `/v3/api-docs`)  

---

## 1. Global Conventions & Error Envelope

### 1.1 Standard Success Envelope
All single-resource and action responses return JSON directly or wrapped cleanly in consistent DTOs; paginated endpoints return:
```json
{
  "content": [],
  "page": 0,
  "size": 20,
  "totalElements": 100,
  "totalPages": 5,
  "last": false
}
```

### 1.2 Standard Error Response (`ErrorResponse`)
Handled centrally via `@RestControllerAdvice` (`GlobalExceptionHandler`):
```json
{
  "timestamp": "2026-12-01T10:15:30Z",
  "status": 400,
  "error": "VALIDATION_ERROR",
  "message": "Request validation failed",
  "path": "/api/v1/auth/register",
  "traceId": "c1f8a2b9e410",
  "fieldErrors": [
    { "field": "email", "message": "must be a well-formed email address" }
  ]
}
```

### 1.3 Standard HTTP Error Codes
| Status | Error Code | Trigger |
| :--- | :--- | :--- |
| `400` | `VALIDATION_ERROR`, `BAD_REQUEST`, `PREREQUISITE_CYCLE`, `INVALID_STAGE_TRANSITION` | Bean validation failure, invalid domain rules, DAG cycle, invalid file type |
| `401` | `UNAUTHORIZED`, `TOKEN_EXPIRED`, `TOKEN_REVOKED` | Missing/invalid/expired JWT or revoked refresh token |
| `403` | `FORBIDDEN`, `MANDATORY_DOMAIN_LOCKED` | Insufficient role (`ROLE_ADMIN` required) or cross-user access attempt |
| `404` | `RESOURCE_NOT_FOUND` | Non-existent entity (or entity not owned by current user, preventing existence leakage) |
| `409` | `CONFLICT`, `DUPLICATE_EMAIL`, `TOPIC_LOCKED` | Duplicate unique key, attempting to complete a prerequisite-locked topic |
| `429` | `RATE_LIMIT_EXCEEDED` | Redis rate limit or AI daily quota exceeded (includes `Retry-After` header) |
| `502` | `AI_PROVIDER_ERROR` | Gemini upstream failure / invalid structured JSON after retries |

---

## 2. Module: `auth` (`/api/v1/auth`)

| Method | Endpoint | Auth | Request Body | Response Body | Validation & Errors |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `POST` | `/auth/register` | Public | `{ fullName, email, password }` | `201`: `{ accessToken, refreshToken, tokenType, expiresIn, user: { id, email, fullName, roles } }` | `fullName` 2..150, valid `email`, `password` min 8 chars (upper/lower/digit). Auto-assigns `ROLE_STUDENT` + `Common Foundation`. `409` duplicate email. |
| `POST` | `/auth/login` | Public | `{ email, password }` | `200`: `{ accessToken, refreshToken, tokenType, expiresIn, user }` | Non-blank email/password. `401` invalid creds, `403` disabled account, `429` brute-force limit. |
| `POST` | `/auth/refresh` | Public | `{ refreshToken }` | `200`: `{ accessToken, refreshToken, tokenType, expiresIn }` | Rotates refresh token; reuse of revoked token revokes entire token family (`401`). |
| `POST` | `/auth/logout` | Bearer | `{ refreshToken }` | `204 No Content` | Blacklists access `jti` in Redis until expiry and revokes refresh token. |
| `POST` | `/auth/change-password` | Bearer | `{ currentPassword, newPassword }` | `204 No Content` | Validates `currentPassword`, updates BCrypt hash, revokes active refresh tokens. `400` mismatch. |
| `GET` | `/auth/me` | Bearer | — | `200`: `{ id, email, fullName, roles, isActive, lastLoginAt }` | `401` if unauthenticated. |

---

## 3. Module: `user` (`/api/v1/users`)

| Method | Endpoint | Auth | Request Body | Response Body | Validation & Errors |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `GET` | `/users/me/profile` | Student/Admin | — | `200`: `StudentProfileDto` (`collegeName`, `degree`, `graduationYear`, `targetRole`, `experienceLevel`, `dailyStudyMinutesTarget`, `timezone`, `githubUrl`, `linkedinUrl`, `bio`, `onboardingCompleted`) | `401` |
| `PUT` | `/users/me/profile` | Student/Admin | `UpdateStudentProfileRequest` | `200`: `StudentProfileDto` | `graduationYear` 2000..2100, `dailyStudyMinutesTarget` 15..720, valid URLs & IANA `timezone`. `400` |
| `PATCH` | `/users/me/onboarding` | Student | `{ selectedDomainIds: UUID[], targetRole, dailyStudyMinutesTarget }` | `200`: `{ profile, enrolledDomains }` | Validates domains exist & active; always retains `Common Foundation`. `400`/`404` |

---

## 4. Module: `domain` (`/api/v1/domains`)

| Method | Endpoint | Auth | Request Body | Response Body | Validation & Errors |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `GET` | `/domains` | Bearer | — | `200`: `List<DomainSummaryDto>` (`id, slug, name, description, isMandatory, topicCount, totalWeight`) | Only active domains. |
| `GET` | `/domains/me` | Student | — | `200`: `List<EnrolledDomainDto>` (`domainId, name, slug, isMandatory, priorityWeight, readinessPercent, enrolledAt`) | Includes `Common Foundation`. |
| `PUT` | `/domains/me` | Student | `{ domains: [{ domainId, priorityWeight }] }` | `200`: `List<EnrolledDomainDto>` | `Common Foundation` cannot be removed (`400` if attempted or auto-retained). `priorityWeight` > 0. Invalidates `readiness:{userId}`. |
| `GET` | `/domains/{domainId}/syllabus` | Bearer | — | `200`: `DomainSyllabusDto` (`domain, syllabusVersion, topics: [{ id, title, weight, difficulty, estimatedHours, displayOrder, prerequisiteTopicIds, subtopics: [{ id, title, displayOrder, estimatedMinutes }], resources }]`) | Strict 2-level hierarchy only. `404` if inactive/missing. |

---

## 5. Module: `roadmap` (`/api/v1/roadmap`)

| Method | Endpoint | Auth | Request Body | Response Body | Validation & Errors |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `GET` | `/roadmap/tracks/{domainId}/queue` | Student | Query: `?status=ALL|UNLOCKED|IN_PROGRESS|LOCKED` | `200`: `TrackStudyQueueDto` (`domain, trackReadinessPercent, queueItems: [{ topicId, title, weight, eligibilityStatus, progressStatus, completedSubtopics, totalSubtopics, blockingPrerequisites: [{ topicId, title }], subtopics: [{ id, title, isCompleted }], resources }]`) | `403` if student not enrolled in `domainId` (unless mandatory). |
| `GET` | `/roadmap/vault` | Student | Query: `?domainId=&search=&page=0&size=20` | `200`: `Page<CompletedVaultTopicDto>` (completed topics + subtopics + notes + resources + `completedAt`) | Completed topics remain accessible for review. |
| `GET` | `/roadmap/next-recommended` | Student | — | `200`: `List<RecommendedTopicDto>` (top unlocked/in-progress topics ordered by track queue & readiness impact) | `401` |

---

## 6. Module: `progress` (`/api/v1/progress`)

| Method | Endpoint | Auth | Request Body | Response Body | Validation & Errors |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `PATCH` | `/progress/subtopics/{subtopicId}` | Student | `{ completed: boolean }` | `200`: `SubtopicToggleResponse` (`subtopicId, isCompleted, topicId, topicStatus, completedSubtopicsCount, totalSubtopicsCount, readinessSnapshot`) | Rejects `409 TOPIC_LOCKED` if parent topic prerequisites are incomplete. Auto-completes parent topic if all subtopics become `true`; reverts parent topic to `IN_PROGRESS` if toggled `false`. |
| `PATCH` | `/progress/topics/{topicId}` | Student | `{ completed: boolean, notes?: string }` | `200`: `TopicToggleResponse` (`topicId, status, affectedSubtopicIds, readinessSnapshot`) | Rejects `409 TOPIC_LOCKED` if prerequisites unmet. If `completed=true`, atomically marks all active subtopics complete (`MANUAL_TOPIC`). If `completed=false`, marks all active subtopics incomplete. |
| `PATCH` | `/progress/topics/{topicId}/notes` | Student | `{ notes: string }` | `200`: `{ topicId, notes, updatedAt }` | Max 10,000 chars. |
| `GET` | `/progress/readiness` | Student | — | `200`: `ReadinessSummaryDto` (`overallReadinessPercent, totalUniqueWeight, completedUniqueWeight, disclaimer: "Represents learning progress, not actual placement probability", tracks: [{ domainId, domainName, readinessPercent, completedWeight, totalWeight, completedTopics, totalTopics }]`) | Uses Redis cache `readiness:{userId}`; deduplicates shared topics. |

---

## 7. Module: `productivity` (`/api/v1/productivity`)

| Method | Endpoint | Auth | Request Body | Response Body | Validation & Errors |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `GET` | `/productivity/daily-goals` | Student | Query: `?date=YYYY-MM-DD` (default today in user TZ) | `200`: `{ date, coreGoals: DailyGoalDto[0..3], customGoals: DailyGoalDto[] }` | Auto-provisions 3 default/recommended core slots if none exist for today. |
| `POST` | `/productivity/daily-goals` | Student | `{ goalDate, slotNumber?: 1..3, goalType: "CORE_DAILY"|"CUSTOM", title, linkedTopicId?, targetMinutes? }` | `201`: `DailyGoalDto` | `title` 2..255; `slotNumber` 1..3 required for `CORE_DAILY`, null for `CUSTOM`. `409` if slot occupied. |
| `PATCH` | `/productivity/daily-goals/{goalId}` | Student | `{ title?, isCompleted?, targetMinutes?, linkedTopicId? }` | `200`: `DailyGoalDto` | Ownership enforced (`user_id = currentUser`). Updates `streak_history` on completion toggle. |
| `DELETE` | `/productivity/daily-goals/{goalId}` | Student | — | `204 No Content` | Ownership enforced. |
| `POST` | `/productivity/study-sessions` | Student | `{ topicId?, subtopicId?, durationMinutes, source, notes?, startedAt, endedAt }` | `201`: `StudySessionDto` | `durationMinutes` 1..720; `endedAt >= startedAt`. Updates `streak_history`. |
| `GET` | `/productivity/study-sessions` | Student | Query: `?from=YYYY-MM-DD&to=YYYY-MM-DD&page=0&size=20` | `200`: `Page<StudySessionDto>` | User-scoped. |
| `GET` | `/productivity/streaks` | Student | Query: `?days=90` | `200`: `StreakSummaryDto` (`currentStreak, longestStreak, todayQualified, weeklyMinutes, weeklyGoalCompletionRate, history: [{ date, studyMinutes, goalsCompleted, subtopicsCompleted, qualified }]`) | `days` 7..365. |

---

## 8. Module: `ai` (`/api/v1/ai`)

| Method | Endpoint | Auth | Request Body | Response Body | Validation & Errors |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `GET` | `/ai/sessions` | Student | Query: `?type=&page=0&size=20` | `200`: `Page<AiSessionSummaryDto>` | User-scoped. |
| `POST` | `/ai/study-assistant/sessions` | Student | `{ domainId?, topicId?, title? }` | `201`: `AiSessionDto` | Validates topic/domain exists. |
| `POST` | `/ai/study-assistant/sessions/{sessionId}/messages` | Student | `{ message, includeRagContext?: boolean }` | `200`: `StudyAssistantReplyDto` (`answer, keyConcepts[], followUpSuggestions[], practicePrompt, citations[]`) | `message` 1..4000 chars. `403`/`404` if session not owned. `429` quota/rate limit. |
| `POST` | `/ai/mock-interviews` | Student | `{ domainId, topicId?, difficulty: "BEGINNER"|"INTERMEDIATE"|"ADVANCED", targetRole?, questionCount: 3..10 }` | `201`: `MockInterviewSessionDto` (session + first structured interview question) | `429` / `502` |
| `POST` | `/ai/mock-interviews/{sessionId}/answer` | Student | `{ questionText, userAnswer }` | `200`: `MockInterviewTurnDto` (`evaluation: AnswerEvaluationDto, nextQuestion?: string, sessionCompleted: boolean, summaryReport?`) | `userAnswer` 10..8000 chars. Persists `ai_evaluations`. |
| `POST` | `/ai/evaluate-answer` | Student | `{ topicId?, questionText, userAnswer, difficulty? }` | `200`: `AnswerEvaluationDto` (`overallScore, rubricScores: { accuracy, completeness, clarity, depth }, strengths[], gaps[], idealAnswerOutline, followUpQuestion`) | Persists `ai_evaluations`. |
| `POST` | `/ai/questions/generate` | Student | `{ domainId?, topicId, subtopicId?, questionType: "MCQ"|"CONCEPTUAL"|"CODING"|"SCENARIO", difficulty, count: 1..10 }` | `200`: `GeneratedQuestionsDto` (`questions: [{ id, type, prompt, options?, correctAnswer, explanation, hints[] }]`) | `count` 1..10. |
| `POST` | `/ai/mentor/briefing` | Student | `{ focusArea?: string }` | `200`: `AiMentorBriefingDto` (`summary, priorityActions[], weakTopics[], streakAdvice, interviewReadinessTips[]`) | Aggregates student's readiness, streak, recent evaluations & applications as server-side context. |
| `GET` | `/ai/sessions/{sessionId}` | Student | — | `200`: `AiSessionDetailDto` (session + messages + evaluations) | Strict ownership check. |
| `GET` | `/ai/evaluations` | Student | Query: `?page=0&size=20` | `200`: `Page<AiEvaluationDto>` | Strict ownership check. |

---

## 9. Module: `resume` (`/api/v1/resumes`)

| Method | Endpoint | Auth | Request Body | Response Body | Validation & Errors |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `POST` | `/resumes` | Student | `multipart/form-data`: `file` (PDF/DOCX, max 5MB), `isPrimary?: boolean` | `201`: `ResumeSummaryDto` | Magic-byte + MIME check (`application/pdf`, `.docx`), extracts text via PDFBox/POI. `400` invalid/empty file. |
| `GET` | `/resumes` | Student | — | `200`: `List<ResumeSummaryDto>` | User-scoped. |
| `GET` | `/resumes/{resumeId}` | Student | — | `200`: `ResumeDetailDto` (metadata + extractedText preview + analyses) | Ownership enforced. |
| `PATCH` | `/resumes/{resumeId}/primary` | Student | — | `200`: `ResumeSummaryDto` | Sets `is_primary=true` and clears others for user. |
| `DELETE` | `/resumes/{resumeId}` | Student | — | `204 No Content` | Deletes DB record & stored file. |
| `POST` | `/resumes/{resumeId}/analyze` | Student | `{ targetRole? }` | `201`: `ResumeAnalysisDto` (`atsScore, overallScore, strengths[], weaknesses[], missingSections[], bulletImprovements[], recommendedKeywords[]`) | Calls Gemini `RESUME_ANALYZER` schema; `429`/`502`. |
| `POST` | `/resumes/{resumeId}/match-jd` | Student | `{ targetRole?, jobDescriptionText }` | `201`: `ResumeJdMatchDto` (`matchPercentage, overallScore, matchedSkills[], missingSkills[], tailoredBullets[], recommendedTopicIds[], actionPlan[]`) | `jobDescriptionText` 50..15000 chars. Calls `JD_MATCHER`. |

---

## 10. Module: `application` (`/api/v1/applications`)

| Method | Endpoint | Auth | Request Body | Response Body | Validation & Errors |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `GET` | `/applications` | Student | Query: `?stage=&search=` | `200`: `List<ApplicationDto>` | User-scoped, ordered by `stage, displayOrder`. |
| `POST` | `/applications` | Student | `{ companyName, roleTitle, location?, jobUrl?, stage, resumeId?, appliedDate?, nextActionDate?, compensationText?, notes? }` | `201`: `ApplicationDto` | `stage` in `{WISHLIST, APPLIED, ONLINE_ASSESSMENT, INTERVIEW, OFFER, REJECTED}`. Creates initial `application_events` entry. |
| `GET` | `/applications/{applicationId}` | Student | — | `200`: `ApplicationDetailDto` (includes `events[]`) | Ownership enforced. |
| `PUT` | `/applications/{applicationId}` | Student | `UpdateApplicationRequest` | `200`: `ApplicationDto` | Ownership enforced; logs event if stage changed. |
| `PATCH` | `/applications/{applicationId}/stage` | Student | `{ stage, displayOrder?, eventNote? }` | `200`: `ApplicationDto` | Appends immutable `application_events` transition row. |
| `DELETE` | `/applications/{applicationId}` | Student | — | `204 No Content` | Ownership enforced. |

---

## 11. Module: `notification` (`/api/v1/notifications`)

| Method | Endpoint | Auth | Request Body | Response Body | Validation & Errors |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `GET` | `/notifications` | Bearer | Query: `?unreadOnly=false&page=0&size=20` | `200`: `{ unreadCount, page: Page<NotificationDto> }` | User-scoped. |
| `PATCH` | `/notifications/{notificationId}/read` | Bearer | — | `200`: `NotificationDto` | Ownership enforced. |
| `POST` | `/notifications/read-all` | Bearer | — | `204 No Content` | Marks all user notifications read. |
| `GET` | `/notifications/preferences` | Bearer | — | `200`: `NotificationPreferencesDto` | User-scoped. |
| `PUT` | `/notifications/preferences` | Bearer | `UpdateNotificationPreferencesRequest` | `200`: `NotificationPreferencesDto` | Booleans validated. |

---

## 12. Module: `analytics` (`/api/v1/analytics`)

| Method | Endpoint | Auth | Request Body | Response Body | Validation & Errors |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `GET` | `/analytics/student/overview` | Student | — | `200`: `StudentDashboardOverviewDto` (`readinessSummary, currentStreak, todayGoalsSummary, weeklyStudyMinutes, nextRecommendedTopics[], applicationStageCounts, recentEvaluations[]`) | Aggregated real-time DB + Redis data. |
| `GET` | `/analytics/student/weekly` | Student | Query: `?weeks=4` | `200`: `StudentWeeklyAnalyticsDto` (weekly study minutes, subtopics completed per week, daily activity series) | `weeks` 1..26. |

---

## 13. Module: `admin` (`/api/v1/admin`)

> **Authorization**: Every endpoint under `/api/v1/admin/**` requires `ROLE_ADMIN`. Every mutating admin action writes an immutable entry to `audit_logs`.

| Method | Endpoint | Request Body | Response Body | Notes & Validation |
| :--- | :--- | :--- | :--- | :--- |
| `GET` | `/admin/students` | Query: `?search=&active=&page=0&size=20` | `200`: `Page<AdminStudentSummaryDto>` | Excludes private resume texts / AI chats; returns profile + readiness + lastLogin. |
| `PATCH` | `/admin/students/{userId}/status` | `{ isActive: boolean, reason: string }` | `200`: `AdminStudentSummaryDto` | Cannot deactivate self (`400`). Audited. |
| `POST` | `/admin/domains` | `{ slug, name, description, isMandatory, defaultReadinessWeight, displayOrder }` | `201`: `DomainDto` | Unique slug/name (`409`). Audited. |
| `PUT` | `/admin/domains/{domainId}` | `UpdateDomainRequest` | `200`: `DomainDto` | Audited. |
| `POST` | `/admin/topics` | `{ slug, title, description, weight, estimatedHours, difficulty, domainAssignments: [{ domainId, syllabusVersionId, displayOrder, isCore }] }` | `201`: `TopicAdminDto` | Canonical topic creation (shared across domains via `domain_topics`). Audited. |
| `PUT` | `/admin/topics/{topicId}` | `UpdateTopicRequest` (including `weight`) | `200`: `TopicAdminDto` | Evicts syllabus & readiness caches. Audited. |
| `PUT` | `/admin/domains/{domainId}/topics` | `{ syllabusVersionId, items: [{ topicId, displayOrder, isCore }] }` | `200`: `List<DomainTopicDto>` | Updates domain-topic mapping & order. Audited. |
| `POST` | `/admin/topics/{topicId}/subtopics` | `{ title, description?, displayOrder, estimatedMinutes }` | `201`: `SubtopicDto` | Strict 2-level limit; recalculates topic completion if needed. Audited. |
| `PUT` | `/admin/subtopics/{subtopicId}` | `UpdateSubtopicRequest` | `200`: `SubtopicDto` | Audited. |
| `DELETE` | `/admin/subtopics/{subtopicId}` | — | `204 No Content` | Soft/active deactivation if user progress exists, or cascade-safe delete. Audited. |
| `POST` | `/admin/prerequisites` | `{ topicId, prerequisiteTopicId }` | `201`: `PrerequisiteEdgeDto` | Runs DAG cycle detection; returns `400 PREREQUISITE_CYCLE` if cycle detected. Audited. |
| `DELETE` | `/admin/prerequisites/{edgeId}` | — | `204 No Content` | Audited. |
| `GET` | `/admin/syllabus-versions` | — | `200`: `List<SyllabusVersionDto>` | Lists `DRAFT`, `PUBLISHED`, `ARCHIVED`. |
| `POST` | `/admin/syllabus-versions` | `{ versionCode, title, description?, cloneFromVersionId? }` | `201`: `SyllabusVersionDto` | Creates `DRAFT` version. Audited. |
| `POST` | `/admin/syllabus-versions/{versionId}/publish` | — | `200`: `SyllabusVersionDto` | Validates every topic has >= 1 active subtopic & DAG is acyclic; snapshots JSON; archives previous published version. Audited. |
| `POST` | `/admin/resources` | `{ topicId, subtopicId?, title, resourceType, url, difficulty, displayOrder }` | `201`: `LearningResourceDto` | URL validation. Audited. |
| `PUT` | `/admin/resources/{resourceId}` | `UpdateResourceRequest` | `200`: `LearningResourceDto` | Audited. |
| `DELETE` | `/admin/resources/{resourceId}` | — | `204 No Content` | Audited. |
| `GET` | `/admin/ai-configs` | — | `200`: `List<AiConfigDto>` | Returns per-feature Gemini configs. |
| `PUT` | `/admin/ai-configs/{featureKey}` | `{ modelName, temperature, maxOutputTokens, dailyUserLimit, systemPromptOverride?, isEnabled }` | `200`: `AiConfigDto` | Evicts Redis `ai:config:{feature}`. Audited. |
| `GET` | `/admin/analytics/platform` | — | `200`: `PlatformAnalyticsDto` | Student counts, domain enrollments, avg readiness, AI token usage & error rate, application stage funnel. |
| `GET` | `/admin/audit-logs` | Query: `?actorId=&action=&entityType=&page=0&size=20` | `200`: `Page<AuditLogDto>` | Immutable audit trail. |
