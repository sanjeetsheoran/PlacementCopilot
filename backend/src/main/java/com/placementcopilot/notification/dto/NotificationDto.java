package com.placementcopilot.notification.dto;

import java.time.Instant;
import java.util.UUID;

public record NotificationDto(
        UUID id,
        String type,
        String title,
        String message,
        String actionUrl,
        boolean read,
        Instant readAt,
        Instant createdAt
) {
}
