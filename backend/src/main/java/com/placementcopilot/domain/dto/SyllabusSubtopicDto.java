package com.placementcopilot.domain.dto;

import java.util.UUID;

public record SyllabusSubtopicDto(
        UUID id,
        String title,
        String description,
        int displayOrder,
        int estimatedMinutes
) {
}
