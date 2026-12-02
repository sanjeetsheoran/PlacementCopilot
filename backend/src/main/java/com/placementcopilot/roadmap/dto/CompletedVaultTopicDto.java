package com.placementcopilot.roadmap.dto;

import com.placementcopilot.domain.dto.LearningResourceDto;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record CompletedVaultTopicDto(
        UUID topicId,
        String slug,
        String title,
        String description,
        BigDecimal weight,
        String difficulty,
        String completionSource,
        Instant completedAt,
        String notes,
        List<DomainBadgeDto> domains,
        List<RoadmapSubtopicDto> subtopics,
        List<LearningResourceDto> resources
) {
}
