package com.placementcopilot.notification.entity;

import com.placementcopilot.common.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(name = "notification_preferences")
public class NotificationPreference extends BaseEntity {

    @Column(name = "user_id", nullable = false, unique = true)
    private UUID userId;

    @Column(name = "in_app_enabled", nullable = false)
    private boolean inAppEnabled = true;

    @Column(name = "streak_reminders_enabled", nullable = false)
    private boolean streakRemindersEnabled = true;

    @Column(name = "milestone_alerts_enabled", nullable = false)
    private boolean milestoneAlertsEnabled = true;

    @Column(name = "application_reminders_enabled", nullable = false)
    private boolean applicationRemindersEnabled = true;

    @Column(name = "syllabus_updates_enabled", nullable = false)
    private boolean syllabusUpdatesEnabled = true;

    public UUID getUserId() {
        return userId;
    }

    public void setUserId(UUID userId) {
        this.userId = userId;
    }

    public boolean isInAppEnabled() {
        return inAppEnabled;
    }

    public void setInAppEnabled(boolean inAppEnabled) {
        this.inAppEnabled = inAppEnabled;
    }

    public boolean isStreakRemindersEnabled() {
        return streakRemindersEnabled;
    }

    public void setStreakRemindersEnabled(boolean streakRemindersEnabled) {
        this.streakRemindersEnabled = streakRemindersEnabled;
    }

    public boolean isMilestoneAlertsEnabled() {
        return milestoneAlertsEnabled;
    }

    public void setMilestoneAlertsEnabled(boolean milestoneAlertsEnabled) {
        this.milestoneAlertsEnabled = milestoneAlertsEnabled;
    }

    public boolean isApplicationRemindersEnabled() {
        return applicationRemindersEnabled;
    }

    public void setApplicationRemindersEnabled(boolean applicationRemindersEnabled) {
        this.applicationRemindersEnabled = applicationRemindersEnabled;
    }

    public boolean isSyllabusUpdatesEnabled() {
        return syllabusUpdatesEnabled;
    }

    public void setSyllabusUpdatesEnabled(boolean syllabusUpdatesEnabled) {
        this.syllabusUpdatesEnabled = syllabusUpdatesEnabled;
    }
}
