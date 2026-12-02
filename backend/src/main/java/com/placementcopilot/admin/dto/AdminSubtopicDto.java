package com.placementcopilot.admin.dto;

import java.util.UUID;

public record AdminSubtopicDto(
        UUID id,
        UUID topicId,
        String title,
        String description,
        int displayOrder,
        int estimatedMinutes,
        boolean active
) {
}
