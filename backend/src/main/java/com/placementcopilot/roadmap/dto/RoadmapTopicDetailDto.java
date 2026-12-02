package com.placementcopilot.roadmap.dto;

import com.placementcopilot.domain.dto.LearningResourceDto;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record RoadmapTopicDetailDto(
        UUID topicId,
        String slug,
        String title,
        String description,
        BigDecimal weight,
        BigDecimal estimatedHours,
        String difficulty,
        String eligibilityStatus,
        String progressStatus,
        boolean currentFocus,
        int completedSubtopics,
        int totalSubtopics,
        List<PrerequisiteStatusDto> blockingPrerequisites,
        List<PrerequisiteStatusDto> allPrerequisites,
        String lockExplanation,
        List<DomainBadgeDto> enrolledDomainsContainingTopic,
        List<RoadmapSubtopicDto> subtopics,
        List<LearningResourceDto> resources,
        String notes,
        Instant completedAt,
        String completionSource
) {
}
