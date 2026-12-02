package com.placementcopilot.domain.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record SyllabusTopicDto(
        UUID id,
        String slug,
        String title,
        String description,
        BigDecimal weight,
        BigDecimal estimatedHours,
        String difficulty,
        int displayOrder,
        boolean core,
        List<UUID> prerequisiteTopicIds,
        List<SyllabusSubtopicDto> subtopics,
        List<LearningResourceDto> resources
) {
}
