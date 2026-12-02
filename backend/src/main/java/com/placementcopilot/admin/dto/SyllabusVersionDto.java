package com.placementcopilot.admin.dto;

import java.time.Instant;
import java.util.UUID;

public record SyllabusVersionDto(
        UUID id,
        String versionCode,
        String title,
        String description,
        String status,
        Instant publishedAt,
        UUID publishedBy,
        long mappedTopicCount,
        Instant createdAt
) {
}
