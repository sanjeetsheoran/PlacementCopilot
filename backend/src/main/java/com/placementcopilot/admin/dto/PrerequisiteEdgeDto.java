package com.placementcopilot.admin.dto;

import java.util.UUID;

public record PrerequisiteEdgeDto(
        UUID id,
        UUID topicId,
        String topicTitle,
        String topicSlug,
        UUID prerequisiteTopicId,
        String prerequisiteTopicTitle,
        String prerequisiteTopicSlug
) {
}
