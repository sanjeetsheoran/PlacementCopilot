package com.placementcopilot.admin.dto;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record CreatePrerequisiteRequest(
        @NotNull(message = "topicId is required")
        UUID topicId,

        @NotNull(message = "prerequisiteTopicId is required")
        UUID prerequisiteTopicId
) {
}
