package com.placementcopilot.roadmap.dto;

import java.util.UUID;

public record DomainBadgeDto(
        UUID domainId,
        String name,
        String slug,
        boolean mandatory
) {
}
