-- =====================================================================
-- PlacementCopilot - Flyway Migration V6
-- Phase 4 (Roadmap Phase 6): Gemini AI Core, Sessions, Evaluations & Usage
-- =====================================================================

CREATE TABLE ai_configs (
    id UUID PRIMARY KEY,
    feature_key VARCHAR(50) NOT NULL UNIQUE,
    model_name VARCHAR(100) NOT NULL,
    fallback_model_name VARCHAR(100) NULL,
    temperature NUMERIC(3,2) NOT NULL DEFAULT 0.30,
    max_output_tokens INTEGER NOT NULL DEFAULT 2048,
    daily_user_limit INTEGER NOT NULL DEFAULT 50,
    system_prompt_override TEXT NULL,
    is_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    updated_by UUID NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_ai_configs_updated_by FOREIGN KEY (updated_by) REFERENCES users (id) ON DELETE SET NULL,
    CONSTRAINT ck_ai_configs_temperature CHECK (temperature >= 0.00 AND temperature <= 2.00),
    CONSTRAINT ck_ai_configs_max_tokens CHECK (max_output_tokens >= 128 AND max_output_tokens <= 16384),
    CONSTRAINT ck_ai_configs_daily_limit CHECK (daily_user_limit > 0)
);

CREATE TABLE ai_sessions (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL,
    session_type VARCHAR(40) NOT NULL,
    domain_id UUID NULL,
    topic_id UUID NULL,
    title VARCHAR(200) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    metadata_json TEXT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_ai_sessions_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_ai_sessions_domain FOREIGN KEY (domain_id) REFERENCES domains (id) ON DELETE SET NULL,
    CONSTRAINT fk_ai_sessions_topic FOREIGN KEY (topic_id) REFERENCES topics (id) ON DELETE SET NULL,
    CONSTRAINT ck_ai_sessions_type CHECK (session_type IN ('STUDY_ASSISTANT', 'MOCK_INTERVIEW', 'QUESTION_GENERATOR', 'AI_MENTOR')),
    CONSTRAINT ck_ai_sessions_status CHECK (status IN ('ACTIVE', 'COMPLETED', 'ARCHIVED'))
);

CREATE INDEX idx_ai_sessions_user_type ON ai_sessions (user_id, session_type, created_at DESC);

CREATE TABLE ai_messages (
    id UUID PRIMARY KEY,
    session_id UUID NOT NULL,
    role VARCHAR(20) NOT NULL,
    content TEXT NOT NULL,
    structured_payload TEXT NULL,
    citations_json TEXT NULL,
    sequence_number INTEGER NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_ai_messages_session FOREIGN KEY (session_id) REFERENCES ai_sessions (id) ON DELETE CASCADE,
    CONSTRAINT uq_ai_messages_session_seq UNIQUE (session_id, sequence_number),
    CONSTRAINT ck_ai_messages_role CHECK (role IN ('USER', 'ASSISTANT', 'SYSTEM')),
    CONSTRAINT ck_ai_messages_seq CHECK (sequence_number >= 1)
);

CREATE INDEX idx_ai_messages_session ON ai_messages (session_id, sequence_number);

CREATE TABLE ai_evaluations (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL,
    session_id UUID NULL,
    topic_id UUID NULL,
    evaluation_type VARCHAR(30) NOT NULL,
    question_text TEXT NOT NULL,
    user_answer TEXT NOT NULL,
    overall_score NUMERIC(5,2) NOT NULL,
    rubric_scores_json TEXT NOT NULL,
    feedback_json TEXT NOT NULL,
    model_used VARCHAR(100) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_ai_eval_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_ai_eval_session FOREIGN KEY (session_id) REFERENCES ai_sessions (id) ON DELETE SET NULL,
    CONSTRAINT fk_ai_eval_topic FOREIGN KEY (topic_id) REFERENCES topics (id) ON DELETE SET NULL,
    CONSTRAINT ck_ai_eval_type CHECK (evaluation_type IN ('MOCK_INTERVIEW_ANSWER', 'PRACTICE_ANSWER', 'OVERALL_INTERVIEW')),
    CONSTRAINT ck_ai_eval_score CHECK (overall_score >= 0 AND overall_score <= 100)
);

CREATE INDEX idx_ai_eval_user_created ON ai_evaluations (user_id, created_at DESC);
CREATE INDEX idx_ai_eval_session ON ai_evaluations (session_id);

CREATE TABLE ai_usage_logs (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL,
    feature_key VARCHAR(50) NOT NULL,
    model_name VARCHAR(100) NOT NULL,
    prompt_tokens INTEGER NOT NULL DEFAULT 0,
    completion_tokens INTEGER NOT NULL DEFAULT 0,
    total_tokens INTEGER NOT NULL DEFAULT 0,
    latency_ms INTEGER NOT NULL,
    status VARCHAR(20) NOT NULL,
    error_code VARCHAR(60) NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_ai_usage_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT ck_ai_usage_status CHECK (status IN ('SUCCESS', 'FAILED', 'RATE_LIMITED', 'VALIDATION_ERROR')),
    CONSTRAINT ck_ai_usage_latency CHECK (latency_ms >= 0)
);

CREATE INDEX idx_ai_usage_user_date ON ai_usage_logs (user_id, created_at DESC);
CREATE INDEX idx_ai_usage_feature_date ON ai_usage_logs (feature_key, created_at DESC);

-- Seed default Gemini AI feature configurations
INSERT INTO ai_configs (id, feature_key, model_name, fallback_model_name, temperature, max_output_tokens, daily_user_limit, is_enabled)
VALUES
    ('60000000-0000-0000-0000-000000000001', 'STUDY_ASSISTANT',    'gemini-2.5-flash', 'gemini-2.5-flash-lite', 0.30, 2048, 50, TRUE),
    ('60000000-0000-0000-0000-000000000002', 'MOCK_INTERVIEW',     'gemini-2.5-pro',   'gemini-2.5-flash',      0.35, 2048, 30, TRUE),
    ('60000000-0000-0000-0000-000000000003', 'ANSWER_EVALUATION',  'gemini-2.5-flash', 'gemini-2.5-flash-lite', 0.20, 2048, 50, TRUE),
    ('60000000-0000-0000-0000-000000000004', 'QUESTION_GENERATOR', 'gemini-2.5-flash', 'gemini-2.5-flash-lite', 0.40, 4096, 40, TRUE),
    ('60000000-0000-0000-0000-000000000005', 'AI_MENTOR',          'gemini-2.5-pro',   'gemini-2.5-flash',      0.30, 3072, 20, TRUE),
    ('60000000-0000-0000-0000-000000000006', 'RESUME_ANALYZER',    'gemini-2.5-pro',   'gemini-2.5-flash',      0.20, 4096, 20, TRUE),
    ('60000000-0000-0000-0000-000000000007', 'JD_MATCHER',         'gemini-2.5-pro',   'gemini-2.5-flash',      0.20, 4096, 20, TRUE),
    ('60000000-0000-0000-0000-000000000008', 'EMBEDDING',          'text-embedding-004', NULL,                  0.00, 1024, 500, TRUE);
