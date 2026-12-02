package com.placementcopilot.domain.dto;

import java.util.UUID;

public record LearningResourceDto(
        UUID id,
        UUID subtopicId,
        String title,
        String resourceType,
        String url,
        String difficulty,
        int displayOrder
) {
}
