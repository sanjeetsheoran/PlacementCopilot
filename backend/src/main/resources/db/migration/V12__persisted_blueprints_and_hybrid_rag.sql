-- =====================================================================
-- PlacementCopilot - Flyway Migration V12
-- Persisted Per-User Topic Study Blueprints & Revision Notes +
-- PostgreSQL Hybrid Search (tsvector + GIN) for knowledge_chunks
-- Preserves V1-V11 untouched.
-- =====================================================================

-- 1. Persisted Per-User Topic Study Blueprints & Personal Revision Notes
CREATE TABLE user_topic_blueprints (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL,
    topic_id UUID NOT NULL,
    blueprint_json JSONB NOT NULL,
    user_notes TEXT NULL,
    generated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_user_topic_blueprints_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_user_topic_blueprints_topic FOREIGN KEY (topic_id) REFERENCES topics (id) ON DELETE CASCADE,
    CONSTRAINT uq_user_topic_blueprints_user_topic UNIQUE (user_id, topic_id)
);

CREATE INDEX idx_user_topic_blueprints_user ON user_topic_blueprints (user_id, updated_at DESC);

-- 2. PostgreSQL Full-Text Search Column & GIN Index for Hybrid RAG Retrieval
ALTER TABLE knowledge_chunks
    ADD COLUMN IF NOT EXISTS search_tsv tsvector
        GENERATED ALWAYS AS (to_tsvector('english', coalesce(content, ''))) STORED;

CREATE INDEX IF NOT EXISTS idx_knowledge_chunks_search_tsv
    ON knowledge_chunks USING GIN (search_tsv);
