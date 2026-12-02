package com.placementcopilot.admin.dto;

import java.time.Instant;
import java.util.UUID;

public record AuditLogDto(
        UUID id,
        UUID actorUserId,
        String actorEmail,
        String action,
        String entityType,
        UUID entityId,
        String beforeState,
        String afterState,
        String ipAddress,
        Instant createdAt
) {
}
