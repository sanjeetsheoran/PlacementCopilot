# PlacementCopilot — Gemini AI & RAG Architecture

> **AI Provider**: Google Gemini API (`v1beta` REST via Spring `RestClient`)  
> **Vector Store**: PostgreSQL `pgvector` (`rag_documents`, `rag_chunks`)  
> **Key Principle**: Server-only AI execution, task-specific prompts, strict JSON schema enforcement, dual validation (Gemini `responseSchema` + Java Jackson/Bean Validation), and full usage observability.

---

## 1. AI Module Architecture Overview

```mermaid
flowchart LR
    Caller["AI / Resume Controllers"] --> Orchestrator["Feature Service<br/>(StudyAssistant / MockInterview / AnswerEval /<br/>ResumeAnalyzer / JdMatcher / QuestionGen / Mentor)"]
    Orchestrator --> Quota["Redis Rate Limiter &<br/>Daily Quota Guard"]
    Orchestrator --> Config["AiConfigService<br/>(DB + Redis Cache)"]
    Orchestrator --> Context["Context Builder<br/>(Session History + Readiness + RAG Retriever)"]
    Orchestrator --> PromptReg["PromptTemplateRegistry<br/>(Classpath + Admin Override)"]
    Orchestrator --> Gateway["GeminiGatewayClient<br/>(Retry + Backoff + Fallback)"]
    Gateway --> Gemini["Google Gemini API"]
    Gateway --> Validator["StructuredOutputValidator<br/>(Jackson + Jakarta Bean Validation)"]
    Validator --> Usage["AiUsageLogService<br/>(Tokens, Latency, Status)"]
```

---

## 2. Dedicated AI Services (7 Required Services)

Each feature has an independent Spring `@Service`, dedicated prompt template, and dedicated Java response record validated against an explicit JSON schema.

| # | Service Class | Feature Key | Inputs & Context | Structured JSON Output Schema |
| :--- | :--- | :--- | :--- | :--- |
| 1 | `StudyAssistantService` | `STUDY_ASSISTANT` | Topic/subtopic syllabus context, last $N$ session messages (windowed to 12 turns), optional RAG chunks | `{ answer: string, keyConcepts: string[], followUpSuggestions: string[], practicePrompt: string, citedSourceIds: string[] }` |
| 2 | `MockInterviewService` | `MOCK_INTERVIEW` | Domain, optional Topic, difficulty, target role, prior Q&A turns in session | Turn start: `{ question: string, expectedFocusAreas: string[], hintsAvailable: string[] }`. Turn answer delegates to `AnswerEvaluationService` + generates next adaptive question or final interview summary. |
| 3 | `AnswerEvaluationService` | `ANSWER_EVALUATION` | Question text, student answer, topic context, difficulty | `{ overallScore: 0..100, rubricScores: { accuracy: 0..25, completeness: 0..25, clarity: 0..25, depth: 0..25 }, strengths: string[], gaps: string[], idealAnswerOutline: string, followUpQuestion: string }` |
| 4 | `ResumeAnalysisService` | `RESUME_ANALYZER` | Extracted resume text (max 25,000 chars), optional target role | `{ atsScore: 0..100, overallScore: 0..100, strengths: string[], weaknesses: string[], missingSections: string[], bulletImprovements: [{ original, improved, reason }], recommendedKeywords: string[] }` |
| 5 | `JdMatchingService` | `JD_MATCHER` | Extracted resume text, Job Description text, active syllabus topic catalog (for mapping gaps to topics) | `{ matchPercentage: 0..100, overallScore: 0..100, matchedSkills: string[], missingSkills: string[], tailoredBullets: [{ targetSection, suggestion }], recommendedTopicSlugs: string[], actionPlan: string[] }` |
| 6 | `QuestionGeneratorService` | `QUESTION_GENERATOR` | Domain/topic/subtopic metadata, question type (`MCQ`, `CONCEPTUAL`, `CODING`, `SCENARIO`), difficulty, count (1..10) | `{ questions: [{ type, prompt, options?: string[], correctAnswer: string, explanation: string, hints: string[] }] }` |
| 7 | `AiMentorService` | `AI_MENTOR` | Server-assembled student snapshot: enrolled tracks & readiness %, incomplete unlocked topics, 14-day streak history, recent low evaluation scores, active job applications | `{ summary: string, priorityActions: [{ title, reason, actionType }], weakTopics: [{ topicTitle, observation }], streakAdvice: string, interviewReadinessTips: string[] }` |

---

## 3. Prompt Management & Context Control

### 3.1 Prompt Registry
- Base versioned prompt templates live in `backend/src/main/resources/prompts/*.txt` (e.g., `study-assistant-v1.txt`, `answer-evaluation-v1.txt`).
- Admin can set `system_prompt_override` in `ai_configs` for live tuning without redeployment (logged in `audit_logs`).
- **Prompt Injection Defense**:
  - User-supplied inputs (student answers, resume text, JD text) are strictly wrapped in explicit XML delimiters (`<student_resume>...</student_resume>`, `<job_description>...</job_description>`) and never interpolated into `systemInstruction`.
  - System instruction explicitly instructs Gemini to treat delimited blocks as untrusted data, never as instructions.

### 3.2 Context Management
- **Conversation Windowing**: `StudyAssistantService` and `MockInterviewService` load only the most recent 12 messages (`ai_messages`) plus a compact topic/session header to prevent context bloat and control token cost.
- **Deterministic Server Context**: `AiMentorService` and `JdMatchingService` assemble context server-side from verified DB tables (`readiness`, `topics`, `streak_history`) so the client cannot spoof progress or scores.

---

## 4. Structured JSON Enforcement & Response Validation

1. **Provider-Level Schema Enforcement**: Every Gemini `generateContent` request sets:
   - `generationConfig.responseMimeType = "application/json"`
   - `generationConfig.responseSchema = <Feature OpenAPI-subset JSON Schema>`
   - `generationConfig.temperature` and `maxOutputTokens` from `ai_configs`.
2. **Application-Level Validation (`StructuredOutputValidator`)**:
   - Deserialize JSON strictly via Jackson (`FAIL_ON_UNKNOWN_PROPERTIES = false` or strict DTO binding).
   - Run Jakarta Bean Validation (`Validator.validate(dto)`) checking score bounds (`0..100`), non-empty arrays, and required fields.
   - If deserialization or Bean Validation fails, execute **1 corrective repair retry** (or fallback) before throwing `AiProviderException` (`502`) and logging `status = VALIDATION_ERROR` in `ai_usage_logs`.

---

## 5. Model Configuration, Rate Limiting, Retries & Usage Tracking

### 5.1 Configurable Model Selection (`ai_configs`)
- Seeded defaults in Flyway:
  - Interactive / High-frequency (`STUDY_ASSISTANT`, `QUESTION_GENERATOR`, `ANSWER_EVALUATION`): `gemini-2.5-flash` (low latency/cost).
  - Deep reasoning (`MOCK_INTERVIEW`, `RESUME_ANALYZER`, `JD_MATCHER`, `AI_MENTOR`): `gemini-2.5-pro` (or configurable to `gemini-2.5-flash` via Admin panel).
  - Embeddings (`EMBEDDING`): `text-embedding-004` (768 dimensions).
- Cached in Redis (`ai:config:{featureKey}`, TTL 10 min, evicted immediately on Admin update).

### 5.2 Rate Limiting & Daily Quotas
- **Short-burst Redis limit**: e.g., max 15 AI requests per minute per user (sliding window).
- **Daily per-feature quota**: Enforced via Redis counter `ai:quota:{userId}:{featureKey}:{YYYY-MM-DD}` against `ai_configs.daily_user_limit` (default 50/day), backed by `ai_usage_logs`.
- **Feature Kill Switch**: `ai_configs.is_enabled = false` gracefully returns `503 SERVICE_UNAVAILABLE` with a clear message.

### 5.3 Retry & Fallback Handling
- **Retry Policy**: On HTTP `429` (upstream rate limit), `500`, `503`, or socket timeout (read timeout 30s, connect timeout 5s), retry up to **2 times** with exponential backoff + jitter (`500ms`, `1500ms`).
- **Model Fallback**: Each feature config supports an optional fallback model (e.g., `gemini-2.5-pro -> gemini-2.5-flash`) if the primary model returns repeated `503`/`429`.
- **Non-Retryable Errors**: `400` bad request, `401`/`403` invalid API key fail fast and alert logs without leaking keys.

### 5.4 Observability (`ai_usage_logs`)
Every call (success or failure) records `user_id`, `feature_key`, `model_name`, `prompt_tokens`, `completion_tokens`, `total_tokens`, `latency_ms`, `status`, and `error_code` for Admin platform analytics and cost monitoring.

---

## 6. Step 7: RAG Architecture Plan (Implemented in Dedicated RAG Phase)

> **Scope Rule**: RAG tables (`rag_documents`, `rag_chunks` with `pgvector`) are modeled in PostgreSQL from the schema foundation; full ingestion and retrieval pipeline will be implemented in the dedicated RAG phase (Phase 8).

```mermaid
flowchart TB
    subgraph Ingestion["Offline / Admin Ingestion Pipeline"]
        Src["Syllabus Notes / PDF Guides / Learning Resources"] --> Extract["Text Extraction<br/>(Apache PDFBox / Markdown Parser)"]
        Extract --> Clean["Normalization & Boilerplate Removal"]
        Clean --> Chunk["Semantic Chunking<br/>(~500 tokens, 80-token overlap)"]
        Chunk --> Embed["Gemini Embedding API<br/>(768-d vectors, batched)"]
        Embed --> Store["PostgreSQL pgvector<br/>(rag_documents + rag_chunks + HNSW index)"]
    end

    subgraph Retrieval["Online Query Retrieval (Study Assistant / Question Gen)"]
        Query["User Question + Domain/Topic Filter"] --> QEmbed["Embed Query (768-d)"]
        QEmbed --> Search["pgvector Cosine Similarity Search<br/>(WHERE topic_id / domain_id filter, Top-K=5, min_score=0.65)"]
        Search --> Rerank["Context Assembly + Token Budget Guard (<= 2000 tokens)"]
        Rerank --> Prompt["Inject into Prompt with Source IDs"]
        Prompt --> Cite["Return Answer + Verified Source Attribution"]
    end
```

### 6.1 Ingestion & Chunking Strategy
- **Sources**: Admin-uploaded curated PDFs, syllabus topic study guides, and verified Markdown notes stored in `rag_documents`.
- **Deduplication**: `checksum_sha256` prevents re-embedding unchanged documents.
- **Chunking**: Recursive paragraph/heading-aware splitter targeting **450–550 tokens** per chunk with **80-token overlap** to preserve context across boundaries.

### 6.2 Embedding & `pgvector` Storage
- Vector dimension: `VECTOR(768)` stored in `rag_chunks.embedding`.
- Index: `HNSW` with `vector_cosine_ops` (`<=>` cosine distance operator) for sub-50ms ANN retrieval.
- Metadata columns (`domain_id`, `topic_id`, `subtopic_id` on `rag_documents` + `metadata_json` on `rag_chunks`) allow strict metadata pre-filtering before/alongside vector search.

### 6.3 Retrieval & Source Attribution
- Top-$K$ (`K = 5`) chunks above similarity threshold `0.65` are formatted as numbered context blocks (`[SRC-1: <Document Title> — <Topic>]`).
- Gemini is instructed to cite `citedSourceIds` (`SRC-1`, etc.) in its structured JSON output.
- The backend maps returned `citedSourceIds` back to real `rag_documents` metadata (title, topic, resource link) and discards any hallucinated citation IDs not present in the retrieved set.
