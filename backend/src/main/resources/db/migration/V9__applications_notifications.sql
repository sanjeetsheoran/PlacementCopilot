-- =====================================================================
-- PlacementCopilot - Flyway Migration V9
-- Phase 7 (Roadmap Phase 9): Job Applications, Events, Notifications
-- =====================================================================

CREATE TABLE job_applications (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL,
    company_name VARCHAR(180) NOT NULL,
    role_title VARCHAR(180) NOT NULL,
    stage VARCHAR(30) NOT NULL,
    domain_id UUID NULL,
    resume_id UUID NULL,
    job_url VARCHAR(1000) NULL,
    location VARCHAR(150) NULL,
    ctc_or_stipend VARCHAR(120) NULL,
    applied_date DATE NULL,
    next_action_date DATE NULL,
    notes TEXT NULL,
    display_order INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_job_apps_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_job_apps_domain FOREIGN KEY (domain_id) REFERENCES domains (id) ON DELETE SET NULL,
    CONSTRAINT fk_job_apps_resume FOREIGN KEY (resume_id) REFERENCES resumes (id) ON DELETE SET NULL,
    CONSTRAINT ck_job_apps_stage CHECK (
        stage IN ('WISHLIST', 'APPLIED', 'ONLINE_ASSESSMENT', 'INTERVIEW', 'OFFER', 'REJECTED')
    )
);

CREATE INDEX idx_job_apps_user_stage ON job_applications (user_id, stage, display_order);
CREATE INDEX idx_job_apps_user_created ON job_applications (user_id, created_at DESC);

CREATE TABLE application_events (
    id UUID PRIMARY KEY,
    application_id UUID NOT NULL,
    from_stage VARCHAR(30) NULL,
    to_stage VARCHAR(30) NOT NULL,
    note TEXT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_app_events_application FOREIGN KEY (application_id) REFERENCES job_applications (id) ON DELETE CASCADE,
    CONSTRAINT ck_app_events_to_stage CHECK (
        to_stage IN ('WISHLIST', 'APPLIED', 'ONLINE_ASSESSMENT', 'INTERVIEW', 'OFFER', 'REJECTED')
    )
);

CREATE INDEX idx_app_events_app_created ON application_events (application_id, created_at ASC);

CREATE TABLE notifications (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL,
    type VARCHAR(40) NOT NULL,
    title VARCHAR(180) NOT NULL,
    message TEXT NOT NULL,
    action_url VARCHAR(500) NULL,
    is_read BOOLEAN NOT NULL DEFAULT FALSE,
    read_at TIMESTAMP WITH TIME ZONE NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_notifications_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT ck_notifications_type CHECK (
        type IN ('STREAK_RISK', 'TOPIC_UNLOCKED', 'MILESTONE', 'INTERVIEW_REMINDER', 'SYLLABUS_UPDATE', 'APPLICATION_MILESTONE')
    )
);

CREATE INDEX idx_notifications_user_unread ON notifications (user_id, is_read, created_at DESC);

CREATE TABLE notification_preferences (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL,
    in_app_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    streak_reminders_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    milestone_alerts_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    application_reminders_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    syllabus_updates_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_notif_prefs_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT uq_notif_prefs_user UNIQUE (user_id)
);
