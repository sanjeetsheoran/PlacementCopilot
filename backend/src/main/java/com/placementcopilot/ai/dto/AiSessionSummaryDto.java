package com.placementcopilot.ai.dto;

import java.time.Instant;
import java.util.UUID;

public record AiSessionSummaryDto(
        UUID id,
        String sessionType,
        UUID domainId,
        String domainName,
        UUID topicId,
        String topicTitle,
        String title,
        String status,
        Instant createdAt,
        Instant updatedAt
) {
}
