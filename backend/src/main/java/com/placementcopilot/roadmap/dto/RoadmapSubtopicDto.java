package com.placementcopilot.roadmap.dto;

import java.time.Instant;
import java.util.UUID;

public record RoadmapSubtopicDto(
        UUID id,
        String title,
        String description,
        int displayOrder,
        int estimatedMinutes,
        boolean isCompleted,
        Instant completedAt
) {
}
