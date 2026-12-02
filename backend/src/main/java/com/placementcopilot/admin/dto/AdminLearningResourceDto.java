package com.placementcopilot.admin.dto;

import java.util.UUID;

public record AdminLearningResourceDto(
        UUID id,
        UUID topicId,
        UUID subtopicId,
        String title,
        String resourceType,
        String url,
        String difficulty,
        int displayOrder,
        boolean active
) {
}
