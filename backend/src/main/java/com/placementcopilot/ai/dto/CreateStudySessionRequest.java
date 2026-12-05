package com.placementcopilot.ai.dto;

import jakarta.validation.constraints.Size;
import java.util.UUID;

public record CreateStudySessionRequest(
        UUID domainId,
        UUID topicId,
        @Size(max = 200, message = "Title must not exceed 200 characters")
        String title
) {
}
