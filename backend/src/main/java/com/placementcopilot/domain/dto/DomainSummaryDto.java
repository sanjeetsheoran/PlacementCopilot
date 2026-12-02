package com.placementcopilot.domain.dto;

import java.math.BigDecimal;
import java.util.UUID;

public record DomainSummaryDto(
        UUID id,
        String slug,
        String name,
        String description,
        boolean mandatory,
        BigDecimal defaultReadinessWeight,
        int displayOrder,
        long topicCount,
        BigDecimal totalWeight
) {
}
