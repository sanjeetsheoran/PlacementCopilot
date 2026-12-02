package com.placementcopilot.admin.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record AdminTopicDto(
        UUID id,
        String slug,
        String title,
        String description,
        BigDecimal weight,
        BigDecimal estimatedHours,
        String difficulty,
        boolean active,
        List<AdminSubtopicDto> subtopics,
        List<UUID> prerequisiteTopicIds,
        List<DomainTopicMappingDto> domainMappings
) {
}
