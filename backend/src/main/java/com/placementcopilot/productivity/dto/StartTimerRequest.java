package com.placementcopilot.productivity.dto;

import jakarta.validation.constraints.Size;
import java.util.UUID;

public record StartTimerRequest(
        UUID domainId,
        UUID topicId,
        UUID subtopicId,

        @Size(max = 4000, message = "Notes must not exceed 4000 characters")
        String notes
) {
}
