package com.placementcopilot.roadmap.dto;

import com.placementcopilot.domain.dto.LearningResourceDto;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record RoadmapQueueItemDto(
        UUID topicId,
        String slug,
        String title,
        String description,
        BigDecimal weight,
        BigDecimal estimatedHours,
        String difficulty,
        int displayOrder,
        boolean core,
        String eligibilityStatus,
        String progressStatus,
        boolean currentFocus,
        int completedSubtopics,
        int totalSubtopics,
        List<PrerequisiteStatusDto> blockingPrerequisites,
        List<PrerequisiteStatusDto> allPrerequisites,
        String lockExplanation,
        List<String> sharedDomainNames,
        List<RoadmapSubtopicDto> subtopics,
        List<LearningResourceDto> resources,
        String notes,
        Instant completedAt,
        String completionSource
) {
}
