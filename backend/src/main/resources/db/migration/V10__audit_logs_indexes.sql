-- =====================================================================
-- PlacementCopilot - Flyway Migration V10
-- Phase 8 (Roadmap Phase 10): Audit Log & Admin Platform Indexes
-- =====================================================================

CREATE INDEX IF NOT EXISTS idx_audit_logs_created_at
    ON audit_logs (created_at DESC);

CREATE INDEX IF NOT EXISTS idx_audit_logs_entity_created
    ON audit_logs (entity_type, entity_id, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_users_active_created
    ON users (is_active, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_ai_usage_logs_feature_status_created
    ON ai_usage_logs (feature_key, status, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_job_apps_stage_created
    ON job_applications (stage, created_at DESC);
