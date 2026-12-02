package com.placementcopilot.roadmap.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record RecommendedTopicDto(
        UUID topicId,
        String slug,
        String title,
        BigDecimal weight,
        BigDecimal estimatedHours,
        String difficulty,
        String progressStatus,
        boolean currentFocus,
        int completedSubtopics,
        int totalSubtopics,
        UUID primaryDomainId,
        String primaryDomainName,
        List<String> sharedDomainNames
) {
}
