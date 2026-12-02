package com.placementcopilot.progress.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ToggleTopicProgressRequest(
        @NotNull(message = "completed flag is required")
        Boolean completed,

        @Size(max = 10000, message = "Notes must not exceed 10,000 characters")
        String notes
) {
}
