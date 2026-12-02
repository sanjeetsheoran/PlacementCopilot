package com.placementcopilot.admin.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record AdminDomainDto(
        UUID id,
        String slug,
        String name,
        String description,
        boolean mandatory,
        BigDecimal defaultReadinessWeight,
        int displayOrder,
        boolean active,
        Instant createdAt,
        Instant updatedAt
) {
}
