package com.placementcopilot.roadmap.dto;

import java.util.UUID;

public record PrerequisiteStatusDto(
        UUID topicId,
        String slug,
        String title,
        boolean completed
) {
}
