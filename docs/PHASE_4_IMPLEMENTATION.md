# PlacementCopilot — Phase 4 Implementation Documentation

> **Execution Phase**: Phase 4 (Original Roadmap Phase 6 — Gemini AI Core & Interactive AI Services)  
> **Date**: 2026-12-02  
> **Migration**: `V6__ai_tables_and_configs.sql`  
> **Base Blueprint**: `docs/architecture/AI_ARCHITECTURE.md`, `docs/architecture/DEVELOPMENT_ROADMAP.md`, `docs/database/DATABASE_DESIGN.md`, `docs/api/API_SPECIFICATION.md`, `docs/architecture/SECURITY_DESIGN.md`

---

## 1. Preserved Phase 1, Phase 2 & Phase 3 Boundaries

- Zero existing Java files or migrations (`V1`–`V5`) from Phase 1 (`auth`, `user`), Phase 2 (`domain`, `roadmap`, `progress`, `admin`), or Phase 3 (`productivity`) were modified.
- All cross-module integrations invoke existing public service beans (`DomainCatalogService`, `ProgressService`, `RoadmapService`, `ProductivityService`).
- `GEMINI_API_KEY`, `GEMINI_API_BASE_URL`, timeouts, and burst limits live exclusively server-side via `AiProperties` (`app.ai.*`) configured in `application.yml` and documented in `.env.example`.

---

## 2. Database Schema & Migration (`V6__ai_tables_and_configs.sql`)

Created `backend/src/main/resources/db/migration/V6__ai_tables_and_configs.sql` compatible with both PostgreSQL 16 and H2 (`MODE=PostgreSQL`), passing Hibernate `ddl-auto=validate`:

1. **`ai_configs`** (`com.placementcopilot.ai.entity.AiConfig`):
   - Columns: `id` (`UUID`), `feature_key` (`UNIQUE`), `model_name`, `fallback_model_name`, `temperature` (`0.00..2.00`), `max_output_tokens` (`128..16384`), `daily_user_limit` (`> 0`), `system_prompt_override`, `is_enabled`, `updated_by` (FK → `users(id) ON DELETE SET NULL`), audit timestamps.
   - Seeded default configs for `STUDY_ASSISTANT`, `MOCK_INTERVIEW`, `ANSWER_EVALUATION`, `QUESTION_GENERATOR`, `AI_MENTOR`, `RESUME_ANALYZER`, `JD_MATCHER`, and `EMBEDDING`.
2. **`ai_sessions`** (`com.placementcopilot.ai.entity.AiSession`):
   - Stores per-user interactive AI sessions (`STUDY_ASSISTANT`, `MOCK_INTERVIEW`, `QUESTION_GENERATOR`, `AI_MENTOR`) with `ON DELETE CASCADE` on `users(id)`, nullable `domain_id` / `topic_id` FKs (`ON DELETE SET NULL`), `status` (`ACTIVE`, `COMPLETED`, `ARCHIVED`), `metadata_json`, and index `idx_ai_sessions_user_type`.
3. **`ai_messages`** (`com.placementcopilot.ai.entity.AiMessage`):
   - Turn-by-turn transcript rows (`USER`, `ASSISTANT`, `SYSTEM`) cascading from `ai_sessions(id)`, unique `(session_id, sequence_number)`, `structured_payload`, and `citations_json`.
4. **`ai_evaluations`** (`com.placementcopilot.ai.entity.AiEvaluation`):
   - Stores structured answer evaluations (`MOCK_INTERVIEW_ANSWER`, `PRACTICE_ANSWER`, `OVERALL_INTERVIEW`) with `overall_score` (`0..100`), `rubric_scores_json`, `feedback_json`, and `model_used`.
5. **`ai_usage_logs`** (`com.placementcopilot.ai.entity.AiUsageLog`):
   - Immutable observability log per invocation (`SUCCESS`, `FAILED`, `RATE_LIMITED`, `VALIDATION_ERROR`) tracking token counts, latency (`ms`), model name, and safe error code.

---

## 3. Backend AI Core Infrastructure (`com.placementcopilot.ai`)

- **`AiProperties`**: Spring `@ConfigurationProperties(prefix = "app.ai")` binding `GEMINI_API_KEY`, base URL, connect/read timeouts, burst RPM (`15`), max retries (`2`), and retry backoff delay.
- **`AiConfigService`**: Enforces `is_enabled` kill switch (`503 AI_FEATURE_DISABLED`), per-user sliding-window burst limit via `RateLimitService` (`rl:ai:burst:{userId}`), and daily per-feature user quota against `ai_usage_logs` (`429 RATE_LIMIT_EXCEEDED` while auditing `RATE_LIMITED` rows). Also exposes read-only `getQuotaStatuses(userId)`.
- **`AiUsageLogService`**: Uses `Propagation.REQUIRES_NEW` so `FAILED`, `RATE_LIMITED`, and `VALIDATION_ERROR` logs persist even when a caller transaction rolls back.
- **`PromptTemplateRegistry`**: Loads versioned prompts from `classpath:prompts/*.txt` (`study-assistant-v1.txt`, `mock-interview-v1.txt`, `answer-evaluation-v1.txt`, `question-generator-v1.txt`, `ai-mentor-v1.txt`), honors admin `system_prompt_override`, and escapes XML tags via `wrapUntrustedBlock` to isolate untrusted user inputs (`<user_message>`, `<student_answer>`, etc.).
- **`GeminiGatewayClient`**: Calls Gemini `v1beta` `models/{model}:generateContent` via Spring `RestClient` with `x-goog-api-key` header, `responseMimeType = "application/json"`, and OpenAPI-subset `responseSchema` (`GeminiResponseSchemas`). Retries transient `429`, `5xx`, and `ResourceAccessException` timeouts up to `maxRetries` and escalates to `fallbackModelName` when configured. Never leaks API keys or headers in exceptions (`AiProviderException`).
- **`StructuredOutputValidator` & `AiExecutionService`**: Strips code fences, parses Jackson DTOs, enforces Jakarta Bean Validation constraints (`@NotBlank`, `@NotEmpty`, `@Min`, `@Max`, `@Valid`), and executes 1 corrective repair retry on invalid/malformed JSON before failing with `502 AI_INVALID_RESPONSE` and recording `VALIDATION_ERROR`.

---

## 4. Five Interactive AI Services & Endpoints (`/api/v1/ai`)

Exposed via `AiController` under `@PreAuthorize("hasAnyRole('STUDENT', 'ADMIN')")` with `TransactionTemplate` separating DB reads/writes from Gemini network calls (preventing open DB write locks during external HTTP I/O):

1. **`StudyAssistantService`**: Multi-turn tutoring grounded in linked domain/topic/subtopics metadata and the last 12 chronological messages (`POST /study-assistant/sessions`, `POST /study-assistant/sessions/{sessionId}/messages`).
2. **`MockInterviewService`**: Adaptive interview flow tracking `totalQuestions`, `difficulty`, and `targetRole`, delegating turn evaluation to `AnswerEvaluationService`, generating adaptive follow-up questions until `answeredCount >= totalQuestions`, and emitting `summaryReport` (`POST /mock-interviews`, `POST /mock-interviews/{sessionId}/answer`).
3. **`AnswerEvaluationService`**: Standalone & interview rubric grader scoring `accuracy`, `completeness`, `clarity`, and `depth` (`0..25` each) + `overallScore` (`0..100`) and persisting `ai_evaluations` (`POST /evaluate-answer`).
4. **`QuestionGeneratorService`**: Generates `MCQ`, `CONCEPTUAL`, `CODING`, and `SCENARIO` drills with options, reference answers, explanations, and progressive hints (`POST /questions/generate`).
5. **`AiMentorService`**: Assembles real server-side context from `ProgressService.getReadinessSummary`, `RoadmapService.getNextRecommended`, `ProductivityService` (`getStreakSummary`, `getWeeklySummary`, `getGoalsForDate`), and recent `AiEvaluationRepository` scores (`POST /mentor/briefing`).
- **Observability & Strict User Isolation**: `GET /sessions`, `GET /sessions/{sessionId}` (`404` on cross-user access), `GET /evaluations`, and `GET /quota`.

---

## 5. Frontend AI Career Coach Hub (`frontend/src/`)

- **Types, Validation & API Client**:
  - `frontend/src/types/api.ts`: Phase 4 DTO interfaces.
  - `frontend/src/features/ai/aiApi.ts`: Typed `apiRequest` client for all `/ai/**` endpoints.
  - `frontend/src/features/ai/aiSchemas.ts`: Zod form validation matching backend rules.
- **Interactive AI Hub (`/app/ai`)**:
  - `frontend/src/pages/AiHubPage.tsx`: Tabbed workspace showing real daily remaining quotas per feature (`GET /ai/quota`) and loading enrolled syllabus topics via TanStack Query.
  - `StudyAssistantView.tsx`: Session list, domain/topic context creation, chat history, key concept badges, practice prompt cards, and clickable follow-up chips.
  - `MockInterviewView.tsx`: Setup runner, step-by-step question display with hints/focus areas, live `AiEvaluationCard` rubric breakdown, interview completion summary, standalone evaluator, and recent evaluation history.
  - `PracticeGeneratorView.tsx`: Topic/type/difficulty/count controls, interactive MCQ selection, toggleable hints, and answer/explanation reveal.
  - `AiMentorView.tsx`: Optional focus area briefing generator rendering executive summary, priority action cards, weak topics, streak advice, and interview readiness tips.
- **Routing & Navigation**: Wired `/app/ai` in `router.tsx`, `AppShell.tsx` (`AI Career Coach`), and quick-launch card in `WorkspaceHomePage.tsx`.
