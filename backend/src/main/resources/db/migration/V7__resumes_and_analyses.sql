-- =====================================================================
-- PlacementCopilot - Flyway Migration V7
-- Phase 5 (Roadmap Phase 7): Resumes, Text Extraction, ATS & JD Analyses
-- =====================================================================

CREATE TABLE resumes (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL,
    original_filename VARCHAR(255) NOT NULL,
    storage_key VARCHAR(500) NOT NULL UNIQUE,
    content_type VARCHAR(100) NOT NULL,
    file_size_bytes BIGINT NOT NULL,
    sha256_hash VARCHAR(64) NOT NULL,
    extracted_text TEXT NOT NULL,
    is_primary BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_resumes_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT ck_resumes_size CHECK (file_size_bytes > 0)
);

CREATE INDEX idx_resumes_user ON resumes (user_id, created_at DESC);

CREATE TABLE resume_analyses (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL,
    resume_id UUID NOT NULL,
    analysis_type VARCHAR(30) NOT NULL,
    target_role VARCHAR(150) NULL,
    company_name VARCHAR(150) NULL,
    job_description_text TEXT NULL,
    overall_score INTEGER NOT NULL,
    match_percentage INTEGER NULL,
    structured_result_json TEXT NOT NULL,
    model_used VARCHAR(100) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_resume_analyses_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_resume_analyses_resume FOREIGN KEY (resume_id) REFERENCES resumes (id) ON DELETE CASCADE,
    CONSTRAINT ck_resume_analyses_type CHECK (analysis_type IN ('GENERAL_REVIEW', 'JD_MATCH')),
    CONSTRAINT ck_resume_analyses_score CHECK (overall_score >= 0 AND overall_score <= 100),
    CONSTRAINT ck_resume_analyses_match CHECK (match_percentage IS NULL OR (match_percentage >= 0 AND match_percentage <= 100))
);

CREATE INDEX idx_resume_analyses_user_resume ON resume_analyses (user_id, resume_id, created_at DESC);
