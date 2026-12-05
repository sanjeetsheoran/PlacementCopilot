package com.placementcopilot.ai.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SendStudyMessageRequest(
        @NotBlank(message = "Message is required")
        @Size(min = 1, max = 4000, message = "Message must be between 1 and 4000 characters")
        String message,
        Boolean includeRagContext
) {
}
