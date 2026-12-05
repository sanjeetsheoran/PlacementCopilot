package com.placementcopilot.notification.dto;

public record NotificationPreferencesDto(
        boolean inAppEnabled,
        boolean streakRemindersEnabled,
        boolean milestoneAlertsEnabled,
        boolean applicationRemindersEnabled,
        boolean syllabusUpdatesEnabled
) {
}
