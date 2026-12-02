package com.placementcopilot.domain.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record EnrolledDomainDto(
        UUID domainId,
        String slug,
        String name,
        String description,
        boolean mandatory,
        BigDecimal priorityWeight,
        BigDecimal readinessPercent,
        Instant enrolledAt
) {
}
