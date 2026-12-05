-- =====================================================================
-- PlacementCopilot - Flyway Migration V5
-- Phase 3 (Roadmap Phase 5): Daily Productivity, Goals, Study Sessions & Streaks
-- =====================================================================

CREATE TABLE daily_goals (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL,
    goal_date DATE NOT NULL,
    slot_type VARCHAR(20) NOT NULL,
    slot_number INTEGER NULL,
    title VARCHAR(255) NOT NULL,
    domain_id UUID NULL,
    topic_id UUID NULL,
    target_minutes INTEGER NULL,
    is_completed BOOLEAN NOT NULL DEFAULT FALSE,
    completed_at TIMESTAMP WITH TIME ZONE NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_daily_goals_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_daily_goals_domain FOREIGN KEY (domain_id) REFERENCES domains (id) ON DELETE SET NULL,
    CONSTRAINT fk_daily_goals_topic FOREIGN KEY (topic_id) REFERENCES topics (id) ON DELETE SET NULL,
    CONSTRAINT uq_daily_goals_user_date_slot UNIQUE (user_id, goal_date, slot_number),
    CONSTRAINT ck_daily_goals_slot_type CHECK (slot_type IN ('CORE', 'CUSTOM')),
    CONSTRAINT ck_daily_goals_slot_number CHECK (
        (slot_type = 'CORE' AND slot_number BETWEEN 1 AND 3)
        OR (slot_type = 'CUSTOM' AND slot_number IS NULL)
    ),
    CONSTRAINT ck_daily_goals_target_minutes CHECK (target_minutes IS NULL OR target_minutes > 0)
);

CREATE INDEX idx_daily_goals_user_date ON daily_goals (user_id, goal_date, slot_type, slot_number);

CREATE TABLE study_sessions (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL,
    domain_id UUID NULL,
    topic_id UUID NULL,
    subtopic_id UUID NULL,
    session_date DATE NOT NULL,
    mode VARCHAR(20) NOT NULL,
    status VARCHAR(20) NOT NULL,
    started_at TIMESTAMP WITH TIME ZONE NOT NULL,
    ended_at TIMESTAMP WITH TIME ZONE NULL,
    duration_minutes INTEGER NOT NULL DEFAULT 0,
    notes TEXT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_study_sessions_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_study_sessions_domain FOREIGN KEY (domain_id) REFERENCES domains (id) ON DELETE SET NULL,
    CONSTRAINT fk_study_sessions_topic FOREIGN KEY (topic_id) REFERENCES topics (id) ON DELETE SET NULL,
    CONSTRAINT fk_study_sessions_subtopic FOREIGN KEY (subtopic_id) REFERENCES subtopics (id) ON DELETE SET NULL,
    CONSTRAINT ck_study_sessions_mode CHECK (mode IN ('TIMER', 'MANUAL')),
    CONSTRAINT ck_study_sessions_status CHECK (status IN ('ACTIVE', 'COMPLETED')),
    CONSTRAINT ck_study_sessions_duration CHECK (duration_minutes >= 0 AND duration_minutes <= 1440),
    CONSTRAINT ck_study_sessions_completed_bounds CHECK (
        status = 'ACTIVE' OR (ended_at IS NOT NULL AND duration_minutes BETWEEN 1 AND 1440)
    )
);

CREATE INDEX idx_study_sessions_user_date ON study_sessions (user_id, session_date DESC, started_at DESC);
CREATE INDEX idx_study_sessions_user_status ON study_sessions (user_id, status);

CREATE TABLE streak_history (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL,
    activity_date DATE NOT NULL,
    minutes_studied INTEGER NOT NULL DEFAULT 0,
    goals_completed INTEGER NOT NULL DEFAULT 0,
    streak_count INTEGER NOT NULL DEFAULT 0,
    streak_qualified BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_streak_history_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT uq_streak_history_user_date UNIQUE (user_id, activity_date),
    CONSTRAINT ck_streak_history_minutes CHECK (minutes_studied >= 0),
    CONSTRAINT ck_streak_history_goals CHECK (goals_completed >= 0),
    CONSTRAINT ck_streak_history_count CHECK (streak_count >= 0)
);

CREATE INDEX idx_streak_history_user_date ON streak_history (user_id, activity_date DESC);
