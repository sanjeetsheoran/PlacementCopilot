package com.placementcopilot.progress.dto;

import java.math.BigDecimal;
import java.util.UUID;

public record TrackReadinessDto(
        UUID domainId,
        String domainName,
        String domainSlug,
        boolean mandatory,
        BigDecimal priorityWeight,
        BigDecimal readinessPercent,
        BigDecimal completedWeight,
        BigDecimal totalWeight,
        int completedTopics,
        int totalTopics
) {
}
