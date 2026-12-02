-- =====================================================================
-- PlacementCopilot - Flyway Migration V2
-- Phase 2: Domains, Canonical Two-Level Syllabus, Prerequisites, Progress
-- =====================================================================

CREATE TABLE syllabus_versions (
    id UUID PRIMARY KEY,
    version_code VARCHAR(50) NOT NULL,
    title VARCHAR(150) NOT NULL,
    description TEXT NULL,
    status VARCHAR(20) NOT NULL,
    published_at TIMESTAMP WITH TIME ZONE NULL,
    published_by UUID NULL,
    snapshot_json TEXT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_syllabus_versions_code UNIQUE (version_code),
    CONSTRAINT fk_syllabus_versions_published_by FOREIGN KEY (published_by) REFERENCES users (id) ON DELETE SET NULL,
    CONSTRAINT ck_syllabus_versions_status CHECK (status IN ('DRAFT', 'PUBLISHED', 'ARCHIVED'))
);

CREATE INDEX idx_syllabus_versions_status ON syllabus_versions (status);

CREATE TABLE domains (
    id UUID PRIMARY KEY,
    slug VARCHAR(80) NOT NULL,
    name VARCHAR(120) NOT NULL,
    description TEXT NOT NULL,
    is_mandatory BOOLEAN NOT NULL DEFAULT FALSE,
    default_readiness_weight NUMERIC(5,2) NOT NULL DEFAULT 1.00,
    display_order INTEGER NOT NULL DEFAULT 0,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_domains_slug UNIQUE (slug),
    CONSTRAINT uq_domains_name UNIQUE (name),
    CONSTRAINT ck_domains_default_weight CHECK (default_readiness_weight > 0),
    CONSTRAINT ck_domains_display_order CHECK (display_order >= 0)
);

CREATE INDEX idx_domains_active_order ON domains (is_active, display_order);

CREATE TABLE topics (
    id UUID PRIMARY KEY,
    slug VARCHAR(120) NOT NULL,
    title VARCHAR(180) NOT NULL,
    description TEXT NULL,
    weight NUMERIC(8,2) NOT NULL,
    estimated_hours NUMERIC(6,2) NOT NULL DEFAULT 2.00,
    difficulty VARCHAR(20) NOT NULL DEFAULT 'INTERMEDIATE',
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_topics_slug UNIQUE (slug),
    CONSTRAINT ck_topics_weight CHECK (weight > 0),
    CONSTRAINT ck_topics_estimated_hours CHECK (estimated_hours > 0),
    CONSTRAINT ck_topics_difficulty CHECK (difficulty IN ('BEGINNER', 'INTERMEDIATE', 'ADVANCED'))
);

CREATE INDEX idx_topics_active ON topics (is_active);

CREATE TABLE domain_topics (
    id UUID PRIMARY KEY,
    domain_id UUID NOT NULL,
    topic_id UUID NOT NULL,
    syllabus_version_id UUID NOT NULL,
    display_order INTEGER NOT NULL DEFAULT 0,
    is_core BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_domain_topics_domain FOREIGN KEY (domain_id) REFERENCES domains (id) ON DELETE CASCADE,
    CONSTRAINT fk_domain_topics_topic FOREIGN KEY (topic_id) REFERENCES topics (id) ON DELETE CASCADE,
    CONSTRAINT fk_domain_topics_version FOREIGN KEY (syllabus_version_id) REFERENCES syllabus_versions (id) ON DELETE RESTRICT,
    CONSTRAINT uq_domain_topics_domain_topic_ver UNIQUE (domain_id, topic_id, syllabus_version_id),
    CONSTRAINT ck_domain_topics_order CHECK (display_order >= 0)
);

CREATE INDEX idx_domain_topics_domain_ver_order ON domain_topics (domain_id, syllabus_version_id, display_order);
CREATE INDEX idx_domain_topics_topic ON domain_topics (topic_id);

CREATE TABLE subtopics (
    id UUID PRIMARY KEY,
    topic_id UUID NOT NULL,
    title VARCHAR(200) NOT NULL,
    description TEXT NULL,
    display_order INTEGER NOT NULL DEFAULT 0,
    estimated_minutes INTEGER NOT NULL DEFAULT 30,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_subtopics_topic FOREIGN KEY (topic_id) REFERENCES topics (id) ON DELETE CASCADE,
    CONSTRAINT uq_subtopics_topic_title UNIQUE (topic_id, title),
    CONSTRAINT ck_subtopics_est_minutes CHECK (estimated_minutes > 0),
    CONSTRAINT ck_subtopics_order CHECK (display_order >= 0)
);

CREATE INDEX idx_subtopics_topic_order ON subtopics (topic_id, display_order);

CREATE TABLE topic_prerequisites (
    id UUID PRIMARY KEY,
    topic_id UUID NOT NULL,
    prerequisite_topic_id UUID NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_topic_prereq_topic FOREIGN KEY (topic_id) REFERENCES topics (id) ON DELETE CASCADE,
    CONSTRAINT fk_topic_prereq_required FOREIGN KEY (prerequisite_topic_id) REFERENCES topics (id) ON DELETE CASCADE,
    CONSTRAINT uq_topic_prereq_edge UNIQUE (topic_id, prerequisite_topic_id),
    CONSTRAINT ck_topic_prereq_not_self CHECK (topic_id <> prerequisite_topic_id)
);

CREATE INDEX idx_prereq_topic ON topic_prerequisites (topic_id);
CREATE INDEX idx_prereq_required ON topic_prerequisites (prerequisite_topic_id);

CREATE TABLE learning_resources (
    id UUID PRIMARY KEY,
    topic_id UUID NOT NULL,
    subtopic_id UUID NULL,
    title VARCHAR(200) NOT NULL,
    resource_type VARCHAR(30) NOT NULL,
    url VARCHAR(1000) NOT NULL,
    difficulty VARCHAR(20) NOT NULL DEFAULT 'INTERMEDIATE',
    display_order INTEGER NOT NULL DEFAULT 0,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_resources_topic FOREIGN KEY (topic_id) REFERENCES topics (id) ON DELETE CASCADE,
    CONSTRAINT fk_resources_subtopic FOREIGN KEY (subtopic_id) REFERENCES subtopics (id) ON DELETE CASCADE,
    CONSTRAINT ck_resources_type CHECK (resource_type IN ('ARTICLE', 'VIDEO', 'DOCUMENTATION', 'PRACTICE', 'NOTES')),
    CONSTRAINT ck_resources_difficulty CHECK (difficulty IN ('BEGINNER', 'INTERMEDIATE', 'ADVANCED'))
);

CREATE INDEX idx_resources_topic ON learning_resources (topic_id);
CREATE INDEX idx_resources_subtopic ON learning_resources (subtopic_id);

CREATE TABLE user_domains (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL,
    domain_id UUID NOT NULL,
    priority_weight NUMERIC(5,2) NOT NULL DEFAULT 1.00,
    enrolled_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_user_domains_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_user_domains_domain FOREIGN KEY (domain_id) REFERENCES domains (id) ON DELETE RESTRICT,
    CONSTRAINT uq_user_domains_user_domain UNIQUE (user_id, domain_id),
    CONSTRAINT ck_user_domains_priority_weight CHECK (priority_weight > 0)
);

CREATE INDEX idx_user_domains_user ON user_domains (user_id);

CREATE TABLE user_topic_progress (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL,
    topic_id UUID NOT NULL,
    status VARCHAR(20) NOT NULL,
    completion_source VARCHAR(30) NULL,
    completed_at TIMESTAMP WITH TIME ZONE NULL,
    notes TEXT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_utp_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_utp_topic FOREIGN KEY (topic_id) REFERENCES topics (id) ON DELETE CASCADE,
    CONSTRAINT uq_utp_user_topic UNIQUE (user_id, topic_id),
    CONSTRAINT ck_utp_status CHECK (status IN ('NOT_STARTED', 'IN_PROGRESS', 'COMPLETED')),
    CONSTRAINT ck_utp_source CHECK (completion_source IS NULL OR completion_source IN ('AUTO_SUBTOPICS', 'MANUAL_TOPIC'))
);

CREATE INDEX idx_utp_user_status ON user_topic_progress (user_id, status);

CREATE TABLE user_subtopic_progress (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL,
    subtopic_id UUID NOT NULL,
    is_completed BOOLEAN NOT NULL DEFAULT FALSE,
    completed_at TIMESTAMP WITH TIME ZONE NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_usp_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_usp_subtopic FOREIGN KEY (subtopic_id) REFERENCES subtopics (id) ON DELETE CASCADE,
    CONSTRAINT uq_usp_user_subtopic UNIQUE (user_id, subtopic_id)
);

CREATE INDEX idx_usp_user_completed ON user_subtopic_progress (user_id, is_completed);
