package com.placementcopilot.notification.dto;

import jakarta.validation.constraints.NotNull;

public record UpdateNotificationPreferencesRequest(
        @NotNull Boolean inAppEnabled,
        @NotNull Boolean streakRemindersEnabled,
        @NotNull Boolean milestoneAlertsEnabled,
        @NotNull Boolean applicationRemindersEnabled,
        @NotNull Boolean syllabusUpdatesEnabled
) {
}
