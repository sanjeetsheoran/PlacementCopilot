# PlacementCopilot — Relational Database Design

> **Database Engine**: PostgreSQL 16 with `pgvector` extension  
> **Migration Tool**: Flyway (`spring.jpa.hibernate.ddl-auto=validate`)  
> **Primary Key Strategy**: `UUID` (`gen_random_uuid()`) for all core entities to prevent ID enumeration attacks  
> **Timestamps**: `TIMESTAMPTZ NOT NULL DEFAULT NOW()` (`created_at`, `updated_at`) on every mutable table  

---

## 1. Entity-Relationship Overview

```mermaid
erDiagram
    users ||--o{ user_roles : has
    roles ||--o{ user_roles : assigned_to
    users ||--|| student_profiles : owns
    users ||--o{ refresh_tokens : holds

    domains ||--o{ domain_topics : maps
    topics ||--o{ domain_topics : included_in
    topics ||--o{ subtopics : contains
    topics ||--o{ topic_prerequisites : requires
    syllabus_versions ||--o{ domain_topics : snapshots

    users ||--o{ user_domains : enrolls
    domains ||--o{ user_domains : selected_by
    users ||--o{ user_topic_progress : tracks
    topics ||--o{ user_topic_progress : tracked_in
    users ||--o{ user_subtopic_progress : completes
    subtopics ||--o{ user_subtopic_progress : completed_in

    users ||--o{ daily_goals : sets
    users ||--o{ study_sessions : logs
    users ||--o{ streak_history : builds

    users ||--o{ ai_sessions : starts
    ai_sessions ||--o{ ai_messages : contains
    ai_sessions ||--o{ ai_evaluations : produces
    users ||--o{ ai_usage_logs : incurs

    users ||--o{ resumes : uploads
    resumes ||--o{ resume_analyses : analyzed_by

    users ||--o{ applications : tracks
    applications ||--o{ application_events : logs

    users ||--o{ notifications : receives
    users ||--|| notification_preferences : configures
    users ||--o{ audit_logs : performs
```

---

## 2. Core Syllabus & Readiness Design Rules

1. **Strict Two-Level Hierarchy**: Only `topics` (Level 1) and `subtopics` (Level 2) exist. There is no sub-subtopic table or self-referencing `parent_subtopic_id`.
2. **Shared Topics Without Duplication**:
   - A canonical topic (e.g., `SQL & Relational Databases`, `Docker & Containers`, `Git & Version Control`) lives **once** in `topics`.
   - `domain_topics` links `domains` and `topics` (many-to-many) with domain-specific `display_order` and `syllabus_version_id`.
   - `user_topic_progress` and `user_subtopic_progress` reference `topic_id` and `subtopic_id` directly (never `domain_id`). Completing a shared topic once marks it complete in all tracks that share it.
3. **Prerequisite Graph (DAG)**:
   - `topic_prerequisites(topic_id, prerequisite_topic_id)` encodes directed prerequisite edges (`topic_id` depends on `prerequisite_topic_id`).
   - `CHECK (topic_id <> prerequisite_topic_id)` prevents self-loops; service-layer DFS/Kahn's validation prevents multi-node cycles on every insert/update.
   - A topic is `UNLOCKED` (eligible for study) when **all** of its prerequisites have `status = 'COMPLETED'` in `user_topic_progress` for that user.
4. **Weight Distribution & Readiness Calculation**:
   - Every `topic` has `weight NUMERIC(8,2) NOT NULL CHECK (weight > 0)`.
   - Each active subtopic of topic $t$ receives equal effective weight: $w_s = \frac{w_t}{N_t}$ where $N_t = \text{count(active subtopics of } t\text{)}$.
   - **Track Readiness ($d$)**:
     $$\text{Readiness}_d = \frac{\sum_{t \in T_d} \left( w_t \cdot \frac{\text{completed\_subtopics}(u, t)}{N_t} \right)}{\sum_{t \in T_d} w_t} \times 100$$
   - **Overall Readiness (Deduplicated Across Enrolled Tracks)**:
     Let $T_{\text{union}} = \bigcup_{d \in D_u} T_d$ (each shared topic $t$ appears **once**), and let $\alpha_t = \max_{d \in D_u : t \in T_d} \text{effective\_track\_weight}(u, d)$ (default `1.00`):
     $$\text{OverallReadiness}_u = \frac{\sum_{t \in T_{\text{union}}} \left( \alpha_t \cdot w_t \cdot \frac{\text{completed\_subtopics}(u, t)}{N_t} \right)}{\sum_{t \in T_{\text{union}}} \left( \alpha_t \cdot w_t \right)} \times 100$$
     This guarantees zero double-counting of shared topics while honoring track-level weighting.

---

## 3. Complete Table Specifications

### 3.1 Auth & User Module Tables

#### 1. `users`
| Column | Data Type | Constraints / Notes |
| :--- | :--- | :--- |
| `id` | `UUID` | `PRIMARY KEY DEFAULT gen_random_uuid()` |
| `email` | `VARCHAR(255)` | `NOT NULL UNIQUE` (stored lowercase) |
| `password_hash` | `VARCHAR(255)` | `NOT NULL` (BCrypt cost 12) |
| `full_name` | `VARCHAR(150)` | `NOT NULL` |
| `is_active` | `BOOLEAN` | `NOT NULL DEFAULT TRUE` |
| `is_email_verified` | `BOOLEAN` | `NOT NULL DEFAULT FALSE` |
| `last_login_at` | `TIMESTAMPTZ` | Nullable |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` |
- **Indexes**: `UNIQUE INDEX idx_users_email ON users (LOWER(email))`, `INDEX idx_users_is_active ON users (is_active)`.

#### 2. `roles`
| Column | Data Type | Constraints / Notes |
| :--- | :--- | :--- |
| `id` | `UUID` | `PRIMARY KEY DEFAULT gen_random_uuid()` |
| `name` | `VARCHAR(50)` | `NOT NULL UNIQUE` (`ROLE_STUDENT`, `ROLE_ADMIN`) |
| `description` | `VARCHAR(255)` | Nullable |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` |

#### 3. `user_roles`
| Column | Data Type | Constraints / Notes |
| :--- | :--- | :--- |
| `id` | `UUID` | `PRIMARY KEY DEFAULT gen_random_uuid()` |
| `user_id` | `UUID` | `NOT NULL REFERENCES users(id) ON DELETE CASCADE` |
| `role_id` | `UUID` | `NOT NULL REFERENCES roles(id) ON DELETE RESTRICT` |
| `assigned_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` |
- **Constraints & Indexes**: `UNIQUE (user_id, role_id)`, `INDEX idx_user_roles_user_id ON user_roles(user_id)`.

#### 4. `refresh_tokens` *(Technically Justified Supporting Table)*
| Column | Data Type | Constraints / Notes |
| :--- | :--- | :--- |
| `id` | `UUID` | `PRIMARY KEY DEFAULT gen_random_uuid()` |
| `user_id` | `UUID` | `NOT NULL REFERENCES users(id) ON DELETE CASCADE` |
| `token_hash` | `VARCHAR(128)` | `NOT NULL UNIQUE` (SHA-256 of opaque refresh token) |
| `family_id` | `UUID` | `NOT NULL` (detects token reuse across rotation chain) |
| `expires_at` | `TIMESTAMPTZ` | `NOT NULL` |
| `revoked_at` | `TIMESTAMPTZ` | Nullable |
| `replaced_by_token_id` | `UUID` | Nullable `REFERENCES refresh_tokens(id)` |
| `user_agent` | `VARCHAR(500)` | Nullable |
| `ip_address` | `VARCHAR(45)` | Nullable |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` |
- **Indexes**: `INDEX idx_refresh_tokens_user_id ON refresh_tokens(user_id)`, `INDEX idx_refresh_tokens_family_id ON refresh_tokens(family_id)`.

#### 5. `student_profiles`
| Column | Data Type | Constraints / Notes |
| :--- | :--- | :--- |
| `id` | `UUID` | `PRIMARY KEY DEFAULT gen_random_uuid()` |
| `user_id` | `UUID` | `NOT NULL UNIQUE REFERENCES users(id) ON DELETE CASCADE` |
| `college_name` | `VARCHAR(200)` | Nullable |
| `degree` | `VARCHAR(100)` | Nullable (e.g., B.Tech CSE) |
| `graduation_year` | `INTEGER` | Nullable `CHECK (graduation_year BETWEEN 2000 AND 2100)` |
| `target_role` | `VARCHAR(150)` | Nullable |
| `experience_level` | `VARCHAR(50)` | `NOT NULL DEFAULT 'FRESHER'` (`FRESHER`, `INTERN`, `EXPERIENCED`) |
| `daily_study_minutes_target` | `INTEGER` | `NOT NULL DEFAULT 120 CHECK (daily_study_minutes_target BETWEEN 15 AND 720)` |
| `timezone` | `VARCHAR(64)` | `NOT NULL DEFAULT 'Asia/Kolkata'` |
| `github_url` | `VARCHAR(255)` | Nullable |
| `linkedin_url` | `VARCHAR(255)` | Nullable |
| `bio` | `TEXT` | Nullable |
| `onboarding_completed` | `BOOLEAN` | `NOT NULL DEFAULT FALSE` |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` |

---

### 3.2 Domain & Two-Level Syllabus Tables

#### 6. `syllabus_versions`
| Column | Data Type | Constraints / Notes |
| :--- | :--- | :--- |
| `id` | `UUID` | `PRIMARY KEY DEFAULT gen_random_uuid()` |
| `version_code` | `VARCHAR(50)` | `NOT NULL UNIQUE` (e.g., `v1.0.0`, `2026.1`) |
| `title` | `VARCHAR(150)` | `NOT NULL` |
| `description` | `TEXT` | Nullable |
| `status` | `VARCHAR(20)` | `NOT NULL` (`DRAFT`, `PUBLISHED`, `ARCHIVED`) |
| `published_at` | `TIMESTAMPTZ` | Nullable |
| `published_by` | `UUID` | Nullable `REFERENCES users(id) ON DELETE SET NULL` |
| `snapshot_json` | `JSONB` | Nullable (immutable published syllabus snapshot for audit/rollback) |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` |
- **Indexes**: `INDEX idx_syllabus_versions_status ON syllabus_versions(status)`.

#### 7. `domains`
| Column | Data Type | Constraints / Notes |
| :--- | :--- | :--- |
| `id` | `UUID` | `PRIMARY KEY DEFAULT gen_random_uuid()` |
| `slug` | `VARCHAR(80)` | `NOT NULL UNIQUE` (e.g., `common-foundation`, `java-backend`) |
| `name` | `VARCHAR(120)` | `NOT NULL UNIQUE` |
| `description` | `TEXT` | `NOT NULL` |
| `is_mandatory` | `BOOLEAN` | `NOT NULL DEFAULT FALSE` (`TRUE` for `Common Foundation`) |
| `default_readiness_weight` | `NUMERIC(5,2)` | `NOT NULL DEFAULT 1.00 CHECK (default_readiness_weight > 0)` |
| `display_order` | `INTEGER` | `NOT NULL DEFAULT 0` |
| `is_active` | `BOOLEAN` | `NOT NULL DEFAULT TRUE` |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` |

#### 8. `topics` *(Level 1 of Syllabus — Canonical, Never Duplicated)*
| Column | Data Type | Constraints / Notes |
| :--- | :--- | :--- |
| `id` | `UUID` | `PRIMARY KEY DEFAULT gen_random_uuid()` |
| `slug` | `VARCHAR(120)` | `NOT NULL UNIQUE` |
| `title` | `VARCHAR(180)` | `NOT NULL` |
| `description` | `TEXT` | Nullable |
| `weight` | `NUMERIC(8,2)` | `NOT NULL CHECK (weight > 0)` |
| `estimated_hours` | `NUMERIC(6,2)` | `NOT NULL DEFAULT 2.00 CHECK (estimated_hours > 0)` |
| `difficulty` | `VARCHAR(20)` | `NOT NULL DEFAULT 'INTERMEDIATE'` (`BEGINNER`, `INTERMEDIATE`, `ADVANCED`) |
| `is_active` | `BOOLEAN` | `NOT NULL DEFAULT TRUE` |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` |
- **Indexes**: `INDEX idx_topics_active ON topics(is_active)`.

#### 9. `domain_topics` *(Technically Justified Join Table — Prevents Shared Topic Duplication)*
| Column | Data Type | Constraints / Notes |
| :--- | :--- | :--- |
| `id` | `UUID` | `PRIMARY KEY DEFAULT gen_random_uuid()` |
| `domain_id` | `UUID` | `NOT NULL REFERENCES domains(id) ON DELETE CASCADE` |
| `topic_id` | `UUID` | `NOT NULL REFERENCES topics(id) ON DELETE CASCADE` |
| `syllabus_version_id` | `UUID` | `NOT NULL REFERENCES syllabus_versions(id) ON DELETE RESTRICT` |
| `display_order` | `INTEGER` | `NOT NULL DEFAULT 0` |
| `is_core` | `BOOLEAN` | `NOT NULL DEFAULT TRUE` |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` |
- **Constraints & Indexes**: `UNIQUE (domain_id, topic_id, syllabus_version_id)`, `INDEX idx_domain_topics_domain_order ON domain_topics(domain_id, syllabus_version_id, display_order)`, `INDEX idx_domain_topics_topic ON domain_topics(topic_id)`.

#### 10. `subtopics` *(Level 2 of Syllabus — Strict Leaf Node)*
| Column | Data Type | Constraints / Notes |
| :--- | :--- | :--- |
| `id` | `UUID` | `PRIMARY KEY DEFAULT gen_random_uuid()` |
| `topic_id` | `UUID` | `NOT NULL REFERENCES topics(id) ON DELETE CASCADE` |
| `title` | `VARCHAR(200)` | `NOT NULL` |
| `description` | `TEXT` | Nullable |
| `display_order` | `INTEGER` | `NOT NULL DEFAULT 0` |
| `estimated_minutes` | `INTEGER` | `NOT NULL DEFAULT 30 CHECK (estimated_minutes > 0)` |
| `is_active` | `BOOLEAN` | `NOT NULL DEFAULT TRUE` |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` |
- **Constraints & Indexes**: `UNIQUE (topic_id, title)`, `INDEX idx_subtopics_topic_order ON subtopics(topic_id, display_order)`.

#### 11. `topic_prerequisites` *(DAG Edges Between Main Topics)*
| Column | Data Type | Constraints / Notes |
| :--- | :--- | :--- |
| `id` | `UUID` | `PRIMARY KEY DEFAULT gen_random_uuid()` |
| `topic_id` | `UUID` | `NOT NULL REFERENCES topics(id) ON DELETE CASCADE` |
| `prerequisite_topic_id` | `UUID` | `NOT NULL REFERENCES topics(id) ON DELETE CASCADE` |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` |
- **Constraints & Indexes**: `UNIQUE (topic_id, prerequisite_topic_id)`, `CHECK (topic_id <> prerequisite_topic_id)`, `INDEX idx_prereq_topic ON topic_prerequisites(topic_id)`, `INDEX idx_prereq_req ON topic_prerequisites(prerequisite_topic_id)`.

#### 12. `learning_resources`
| Column | Data Type | Constraints / Notes |
| :--- | :--- | :--- |
| `id` | `UUID` | `PRIMARY KEY DEFAULT gen_random_uuid()` |
| `topic_id` | `UUID` | `NOT NULL REFERENCES topics(id) ON DELETE CASCADE` |
| `subtopic_id` | `UUID` | Nullable `REFERENCES subtopics(id) ON DELETE CASCADE` |
| `title` | `VARCHAR(200)` | `NOT NULL` |
| `resource_type` | `VARCHAR(30)` | `NOT NULL` (`ARTICLE`, `VIDEO`, `DOCUMENTATION`, `PRACTICE`, `NOTES`) |
| `url` | `VARCHAR(1000)` | `NOT NULL` |
| `difficulty` | `VARCHAR(20)` | `NOT NULL DEFAULT 'INTERMEDIATE'` |
| `display_order` | `INTEGER` | `NOT NULL DEFAULT 0` |
| `is_active` | `BOOLEAN` | `NOT NULL DEFAULT TRUE` |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` |
- **Indexes**: `INDEX idx_resources_topic ON learning_resources(topic_id)`, `INDEX idx_resources_subtopic ON learning_resources(subtopic_id)`.

---

### 3.3 Student Enrollment & Progress Tables

#### 13. `user_domains`
| Column | Data Type | Constraints / Notes |
| :--- | :--- | :--- |
| `id` | `UUID` | `PRIMARY KEY DEFAULT gen_random_uuid()` |
| `user_id` | `UUID` | `NOT NULL REFERENCES users(id) ON DELETE CASCADE` |
| `domain_id` | `UUID` | `NOT NULL REFERENCES domains(id) ON DELETE RESTRICT` |
| `priority_weight` | `NUMERIC(5,2)` | `NOT NULL DEFAULT 1.00 CHECK (priority_weight > 0)` |
| `enrolled_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` |
- **Constraints & Indexes**: `UNIQUE (user_id, domain_id)`, `INDEX idx_user_domains_user ON user_domains(user_id)`.

#### 14. `user_topic_progress`
| Column | Data Type | Constraints / Notes |
| :--- | :--- | :--- |
| `id` | `UUID` | `PRIMARY KEY DEFAULT gen_random_uuid()` |
| `user_id` | `UUID` | `NOT NULL REFERENCES users(id) ON DELETE CASCADE` |
| `topic_id` | `UUID` | `NOT NULL REFERENCES topics(id) ON DELETE CASCADE` |
| `status` | `VARCHAR(20)` | `NOT NULL` (`NOT_STARTED`, `IN_PROGRESS`, `COMPLETED`) |
| `completion_source` | `VARCHAR(30)` | Nullable (`AUTO_SUBTOPICS`, `MANUAL_TOPIC`) |
| `completed_at` | `TIMESTAMPTZ` | Nullable |
| `notes` | `TEXT` | Nullable (student revision notes for Completed Vault) |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` |
- **Constraints & Indexes**: `UNIQUE (user_id, topic_id)`, `INDEX idx_utp_user_status ON user_topic_progress(user_id, status)`.

#### 15. `user_subtopic_progress`
| Column | Data Type | Constraints / Notes |
| :--- | :--- | :--- |
| `id` | `UUID` | `PRIMARY KEY DEFAULT gen_random_uuid()` |
| `user_id` | `UUID` | `NOT NULL REFERENCES users(id) ON DELETE CASCADE` |
| `subtopic_id` | `UUID` | `NOT NULL REFERENCES subtopics(id) ON DELETE CASCADE` |
| `is_completed` | `BOOLEAN` | `NOT NULL DEFAULT FALSE` |
| `completed_at` | `TIMESTAMPTZ` | Nullable |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` |
- **Constraints & Indexes**: `UNIQUE (user_id, subtopic_id)`, `INDEX idx_usp_user_completed ON user_subtopic_progress(user_id, is_completed)`.

---

### 3.4 Daily Productivity & Streaks Tables

#### 16. `daily_goals`
| Column | Data Type | Constraints / Notes |
| :--- | :--- | :--- |
| `id` | `UUID` | `PRIMARY KEY DEFAULT gen_random_uuid()` |
| `user_id` | `UUID` | `NOT NULL REFERENCES users(id) ON DELETE CASCADE` |
| `goal_date` | `DATE` | `NOT NULL` (in user's configured timezone) |
| `slot_number` | `INTEGER` | Nullable (`1`, `2`, `3` for the 3 primary daily goals; `NULL` for extra custom goals) |
| `goal_type` | `VARCHAR(20)` | `NOT NULL` (`CORE_DAILY`, `CUSTOM`) |
| `title` | `VARCHAR(255)` | `NOT NULL` |
| `linked_topic_id` | `UUID` | Nullable `REFERENCES topics(id) ON DELETE SET NULL` |
| `target_minutes` | `INTEGER` | Nullable `CHECK (target_minutes > 0)` |
| `is_completed` | `BOOLEAN` | `NOT NULL DEFAULT FALSE` |
| `completed_at` | `TIMESTAMPTZ` | Nullable |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` |
- **Constraints & Indexes**: Partial unique index `CREATE UNIQUE INDEX uq_daily_goals_slot ON daily_goals(user_id, goal_date, slot_number) WHERE slot_number IS NOT NULL`, `INDEX idx_daily_goals_user_date ON daily_goals(user_id, goal_date)`.

#### 17. `study_sessions`
| Column | Data Type | Constraints / Notes |
| :--- | :--- | :--- |
| `id` | `UUID` | `PRIMARY KEY DEFAULT gen_random_uuid()` |
| `user_id` | `UUID` | `NOT NULL REFERENCES users(id) ON DELETE CASCADE` |
| `topic_id` | `UUID` | Nullable `REFERENCES topics(id) ON DELETE SET NULL` |
| `subtopic_id` | `UUID` | Nullable `REFERENCES subtopics(id) ON DELETE SET NULL` |
| `session_date` | `DATE` | `NOT NULL` |
| `duration_minutes` | `INTEGER` | `NOT NULL CHECK (duration_minutes BETWEEN 1 AND 720)` |
| `source` | `VARCHAR(20)` | `NOT NULL` (`TIMER`, `MANUAL`, `AI_PRACTICE`) |
| `notes` | `TEXT` | Nullable |
| `started_at` | `TIMESTAMPTZ` | `NOT NULL` |
| `ended_at` | `TIMESTAMPTZ` | `NOT NULL` |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` |
- **Indexes**: `INDEX idx_study_sessions_user_date ON study_sessions(user_id, session_date DESC)`.

#### 18. `streak_history`
| Column | Data Type | Constraints / Notes |
| :--- | :--- | :--- |
| `id` | `UUID` | `PRIMARY KEY DEFAULT gen_random_uuid()` |
| `user_id` | `UUID` | `NOT NULL REFERENCES users(id) ON DELETE CASCADE` |
| `activity_date` | `DATE` | `NOT NULL` |
| `goals_completed_count` | `INTEGER` | `NOT NULL DEFAULT 0` |
| `study_minutes` | `INTEGER` | `NOT NULL DEFAULT 0` |
| `subtopics_completed_count` | `INTEGER` | `NOT NULL DEFAULT 0` |
| `streak_qualified` | `BOOLEAN` | `NOT NULL DEFAULT FALSE` |
| `current_streak_length` | `INTEGER` | `NOT NULL DEFAULT 0` |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` |
- **Constraints & Indexes**: `UNIQUE (user_id, activity_date)`, `INDEX idx_streak_history_user_date ON streak_history(user_id, activity_date DESC)`.

---

### 3.5 AI & RAG Tables

#### 19. `ai_configs` *(Technically Justified Admin Configuration Table)*
| Column | Data Type | Constraints / Notes |
| :--- | :--- | :--- |
| `id` | `UUID` | `PRIMARY KEY DEFAULT gen_random_uuid()` |
| `feature_key` | `VARCHAR(50)` | `NOT NULL UNIQUE` (`STUDY_ASSISTANT`, `MOCK_INTERVIEW`, `ANSWER_EVALUATION`, `RESUME_ANALYZER`, `JD_MATCHER`, `QUESTION_GENERATOR`, `AI_MENTOR`, `EMBEDDING`) |
| `model_name` | `VARCHAR(100)` | `NOT NULL` (e.g., `gemini-2.5-flash`, `gemini-2.5-pro`) |
| `temperature` | `NUMERIC(3,2)` | `NOT NULL DEFAULT 0.30 CHECK (temperature BETWEEN 0.00 AND 2.00)` |
| `max_output_tokens` | `INTEGER` | `NOT NULL DEFAULT 2048 CHECK (max_output_tokens BETWEEN 128 AND 16384)` |
| `daily_user_limit` | `INTEGER` | `NOT NULL DEFAULT 50 CHECK (daily_user_limit > 0)` |
| `system_prompt_override` | `TEXT` | Nullable |
| `is_enabled` | `BOOLEAN` | `NOT NULL DEFAULT TRUE` |
| `updated_by` | `UUID` | Nullable `REFERENCES users(id) ON DELETE SET NULL` |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` |

#### 20. `ai_sessions`
| Column | Data Type | Constraints / Notes |
| :--- | :--- | :--- |
| `id` | `UUID` | `PRIMARY KEY DEFAULT gen_random_uuid()` |
| `user_id` | `UUID` | `NOT NULL REFERENCES users(id) ON DELETE CASCADE` |
| `session_type` | `VARCHAR(40)` | `NOT NULL` (`STUDY_ASSISTANT`, `MOCK_INTERVIEW`, `QUESTION_GENERATOR`, `AI_MENTOR`) |
| `domain_id` | `UUID` | Nullable `REFERENCES domains(id) ON DELETE SET NULL` |
| `topic_id` | `UUID` | Nullable `REFERENCES topics(id) ON DELETE SET NULL` |
| `title` | `VARCHAR(200)` | `NOT NULL` |
| `status` | `VARCHAR(20)` | `NOT NULL DEFAULT 'ACTIVE'` (`ACTIVE`, `COMPLETED`, `ARCHIVED`) |
| `metadata_json` | `JSONB` | Nullable (e.g., interview difficulty, target role, question count) |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` |
- **Indexes**: `INDEX idx_ai_sessions_user_type ON ai_sessions(user_id, session_type, created_at DESC)`.

#### 21. `ai_messages`
| Column | Data Type | Constraints / Notes |
| :--- | :--- | :--- |
| `id` | `UUID` | `PRIMARY KEY DEFAULT gen_random_uuid()` |
| `session_id` | `UUID` | `NOT NULL REFERENCES ai_sessions(id) ON DELETE CASCADE` |
| `role` | `VARCHAR(20)` | `NOT NULL` (`USER`, `ASSISTANT`, `SYSTEM`) |
| `content` | `TEXT` | `NOT NULL` |
| `structured_payload` | `JSONB` | Nullable (validated structured JSON response) |
| `citations_json` | `JSONB` | Nullable (RAG source citations) |
| `sequence_number` | `INTEGER` | `NOT NULL` |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` |
- **Constraints & Indexes**: `UNIQUE (session_id, sequence_number)`, `INDEX idx_ai_messages_session ON ai_messages(session_id, sequence_number)`.

#### 22. `ai_evaluations`
| Column | Data Type | Constraints / Notes |
| :--- | :--- | :--- |
| `id` | `UUID` | `PRIMARY KEY DEFAULT gen_random_uuid()` |
| `user_id` | `UUID` | `NOT NULL REFERENCES users(id) ON DELETE CASCADE` |
| `session_id` | `UUID` | Nullable `REFERENCES ai_sessions(id) ON DELETE SET NULL` |
| `topic_id` | `UUID` | Nullable `REFERENCES topics(id) ON DELETE SET NULL` |
| `evaluation_type` | `VARCHAR(30)` | `NOT NULL` (`MOCK_INTERVIEW_ANSWER`, `PRACTICE_ANSWER`, `OVERALL_INTERVIEW`) |
| `question_text` | `TEXT` | `NOT NULL` |
| `user_answer` | `TEXT` | `NOT NULL` |
| `overall_score` | `NUMERIC(5,2)` | `NOT NULL CHECK (overall_score BETWEEN 0 AND 100)` |
| `rubric_scores_json` | `JSONB` | `NOT NULL` (accuracy, completeness, clarity, depth) |
| `feedback_json` | `JSONB` | `NOT NULL` (strengths, gaps, idealAnswerOutline, followUpQuestion) |
| `model_used` | `VARCHAR(100)` | `NOT NULL` |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` |
- **Indexes**: `INDEX idx_ai_eval_user_created ON ai_evaluations(user_id, created_at DESC)`, `INDEX idx_ai_eval_session ON ai_evaluations(session_id)`.

#### 23. `ai_usage_logs`
| Column | Data Type | Constraints / Notes |
| :--- | :--- | :--- |
| `id` | `UUID` | `PRIMARY KEY DEFAULT gen_random_uuid()` |
| `user_id` | `UUID` | `NOT NULL REFERENCES users(id) ON DELETE CASCADE` |
| `feature_key` | `VARCHAR(50)` | `NOT NULL` |
| `model_name` | `VARCHAR(100)` | `NOT NULL` |
| `prompt_tokens` | `INTEGER` | `NOT NULL DEFAULT 0` |
| `completion_tokens` | `INTEGER` | `NOT NULL DEFAULT 0` |
| `total_tokens` | `INTEGER` | `NOT NULL DEFAULT 0` |
| `latency_ms` | `INTEGER` | `NOT NULL` |
| `status` | `VARCHAR(20)` | `NOT NULL` (`SUCCESS`, `FAILED`, `RATE_LIMITED`, `VALIDATION_ERROR`) |
| `error_code` | `VARCHAR(60)` | Nullable |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` |
- **Indexes**: `INDEX idx_ai_usage_user_date ON ai_usage_logs(user_id, created_at DESC)`, `INDEX idx_ai_usage_feature_date ON ai_usage_logs(feature_key, created_at DESC)`.

#### 24. `rag_documents` & 25. `rag_chunks` *(Technically Justified Future RAG Tables using `pgvector`)*
- `rag_documents`: `id (UUID PK)`, `title`, `source_type` (`SYLLABUS_NOTE`, `RESOURCE_PDF`, `ADMIN_GUIDE`), `domain_id (FK nullable)`, `topic_id (FK nullable)`, `subtopic_id (FK nullable)`, `checksum_sha256`, `ingestion_status` (`PENDING`, `INDEXED`, `FAILED`), `created_at`, `updated_at`.
- `rag_chunks`: `id (UUID PK)`, `document_id (FK rag_documents ON DELETE CASCADE)`, `chunk_index (INT)`, `content (TEXT)`, `token_count (INT)`, `embedding (VECTOR(768))`, `metadata_json (JSONB)`, `created_at`, `updated_at`.
- **Indexes**: `CREATE INDEX idx_rag_chunks_embedding ON rag_chunks USING hnsw (embedding vector_cosine_ops);`, `UNIQUE (document_id, chunk_index)`.

---

### 3.6 Resume & Job Application Tables

#### 26. `resumes`
| Column | Data Type | Constraints / Notes |
| :--- | :--- | :--- |
| `id` | `UUID` | `PRIMARY KEY DEFAULT gen_random_uuid()` |
| `user_id` | `UUID` | `NOT NULL REFERENCES users(id) ON DELETE CASCADE` |
| `original_filename` | `VARCHAR(255)` | `NOT NULL` |
| `storage_key` | `VARCHAR(500)` | `NOT NULL UNIQUE` (UUID-based safe server path) |
| `content_type` | `VARCHAR(100)` | `NOT NULL` (`application/pdf`, `application/vnd.openxmlformats-officedocument.wordprocessingml.document`) |
| `file_size_bytes` | `BIGINT` | `NOT NULL CHECK (file_size_bytes > 0)` |
| `sha256_hash` | `VARCHAR(64)` | `NOT NULL` |
| `extracted_text` | `TEXT` | `NOT NULL` |
| `is_primary` | `BOOLEAN` | `NOT NULL DEFAULT FALSE` |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` |
- **Indexes**: `INDEX idx_resumes_user ON resumes(user_id, created_at DESC)`.

#### 27. `resume_analyses`
| Column | Data Type | Constraints / Notes |
| :--- | :--- | :--- |
| `id` | `UUID` | `PRIMARY KEY DEFAULT gen_random_uuid()` |
| `user_id` | `UUID` | `NOT NULL REFERENCES users(id) ON DELETE CASCADE` |
| `resume_id` | `UUID` | `NOT NULL REFERENCES resumes(id) ON DELETE CASCADE` |
| `analysis_type` | `VARCHAR(30)` | `NOT NULL` (`GENERAL_REVIEW`, `JD_MATCH`) |
| `target_role` | `VARCHAR(150)` | Nullable |
| `job_description_text` | `TEXT` | Nullable (present when `analysis_type = 'JD_MATCH'`) |
| `overall_score` | `INTEGER` | `NOT NULL CHECK (overall_score BETWEEN 0 AND 100)` |
| `match_percentage` | `INTEGER` | Nullable `CHECK (match_percentage BETWEEN 0 AND 100)` |
| `structured_result_json` | `JSONB` | `NOT NULL` (atsScore, strengths, weaknesses, missingSkills, bulletImprovements, recommendedTopics) |
| `model_used` | `VARCHAR(100)` | `NOT NULL` |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` |
- **Indexes**: `INDEX idx_resume_analyses_user_resume ON resume_analyses(user_id, resume_id, created_at DESC)`.

#### 28. `applications`
| Column | Data Type | Constraints / Notes |
| :--- | :--- | :--- |
| `id` | `UUID` | `PRIMARY KEY DEFAULT gen_random_uuid()` |
| `user_id` | `UUID` | `NOT NULL REFERENCES users(id) ON DELETE CASCADE` |
| `company_name` | `VARCHAR(180)` | `NOT NULL` |
| `role_title` | `VARCHAR(180)` | `NOT NULL` |
| `location` | `VARCHAR(150)` | Nullable |
| `job_url` | `VARCHAR(1000)` | Nullable |
| `stage` | `VARCHAR(30)` | `NOT NULL` (`WISHLIST`, `APPLIED`, `ONLINE_ASSESSMENT`, `INTERVIEW`, `OFFER`, `REJECTED`) |
| `resume_id` | `UUID` | Nullable `REFERENCES resumes(id) ON DELETE SET NULL` |
| `applied_date` | `DATE` | Nullable |
| `next_action_date` | `DATE` | Nullable |
| `compensation_text` | `VARCHAR(120)` | Nullable |
| `notes` | `TEXT` | Nullable |
| `display_order` | `INTEGER` | `NOT NULL DEFAULT 0` |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` |
- **Indexes**: `INDEX idx_applications_user_stage ON applications(user_id, stage, display_order)`.

#### 29. `application_events`
| Column | Data Type | Constraints / Notes |
| :--- | :--- | :--- |
| `id` | `UUID` | `PRIMARY KEY DEFAULT gen_random_uuid()` |
| `application_id` | `UUID` | `NOT NULL REFERENCES applications(id) ON DELETE CASCADE` |
| `from_stage` | `VARCHAR(30)` | Nullable |
| `to_stage` | `VARCHAR(30)` | `NOT NULL` |
| `event_note` | `TEXT` | Nullable |
| `occurred_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` |
- **Indexes**: `INDEX idx_app_events_app_time ON application_events(application_id, occurred_at DESC)`.

---

### 3.7 Notification & Audit Tables

#### 30. `notifications`
| Column | Data Type | Constraints / Notes |
| :--- | :--- | :--- |
| `id` | `UUID` | `PRIMARY KEY DEFAULT gen_random_uuid()` |
| `user_id` | `UUID` | `NOT NULL REFERENCES users(id) ON DELETE CASCADE` |
| `notification_type` | `VARCHAR(40)` | `NOT NULL` (`STREAK_RISK`, `TOPIC_UNLOCKED`, `MILESTONE`, `INTERVIEW_REMINDER`, `SYLLABUS_UPDATE`) |
| `title` | `VARCHAR(180)` | `NOT NULL` |
| `message` | `TEXT` | `NOT NULL` |
| `action_url` | `VARCHAR(500)` | Nullable |
| `is_read` | `BOOLEAN` | `NOT NULL DEFAULT FALSE` |
| `read_at` | `TIMESTAMPTZ` | Nullable |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` |
- **Indexes**: `INDEX idx_notifications_user_unread ON notifications(user_id, is_read, created_at DESC)`.

#### 31. `notification_preferences`
| Column | Data Type | Constraints / Notes |
| :--- | :--- | :--- |
| `id` | `UUID` | `PRIMARY KEY DEFAULT gen_random_uuid()` |
| `user_id` | `UUID` | `NOT NULL UNIQUE REFERENCES users(id) ON DELETE CASCADE` |
| `in_app_enabled` | `BOOLEAN` | `NOT NULL DEFAULT TRUE` |
| `streak_reminders_enabled` | `BOOLEAN` | `NOT NULL DEFAULT TRUE` |
| `milestone_alerts_enabled` | `BOOLEAN` | `NOT NULL DEFAULT TRUE` |
| `application_reminders_enabled` | `BOOLEAN` | `NOT NULL DEFAULT TRUE` |
| `syllabus_updates_enabled` | `BOOLEAN` | `NOT NULL DEFAULT TRUE` |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` |

#### 32. `audit_logs`
| Column | Data Type | Constraints / Notes |
| :--- | :--- | :--- |
| `id` | `UUID` | `PRIMARY KEY DEFAULT gen_random_uuid()` |
| `actor_user_id` | `UUID` | Nullable `REFERENCES users(id) ON DELETE SET NULL` |
| `actor_email` | `VARCHAR(255)` | `NOT NULL` |
| `action` | `VARCHAR(80)` | `NOT NULL` (e.g., `CREATE_TOPIC`, `PUBLISH_SYLLABUS`, `DISABLE_USER`, `UPDATE_AI_CONFIG`) |
| `entity_type` | `VARCHAR(60)` | `NOT NULL` |
| `entity_id` | `UUID` | Nullable |
| `before_state` | `JSONB` | Nullable |
| `after_state` | `JSONB` | Nullable |
| `ip_address` | `VARCHAR(45)` | Nullable |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` |
- **Indexes**: `INDEX idx_audit_logs_actor ON audit_logs(actor_user_id, created_at DESC)`, `INDEX idx_audit_logs_entity ON audit_logs(entity_type, entity_id)`.

---

## 4. Verification Against Master Table List
All 27 mandatory tables (`users`, `roles`, `user_roles`, `student_profiles`, `domains`, `topics`, `subtopics`, `topic_prerequisites`, `user_domains`, `user_topic_progress`, `user_subtopic_progress`, `daily_goals`, `study_sessions`, `streak_history`, `ai_sessions`, `ai_messages`, `ai_evaluations`, `ai_usage_logs`, `resumes`, `resume_analyses`, `applications`, `application_events`, `notifications`, `notification_preferences`, `syllabus_versions`, `learning_resources`, `audit_logs`) are present, plus 5 technically justified supporting tables (`refresh_tokens`, `domain_topics`, `ai_configs`, `rag_documents`, `rag_chunks`).
