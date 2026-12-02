package com.placementcopilot.progress.dto;

import jakarta.validation.constraints.NotNull;

public record ToggleSubtopicProgressRequest(
        @NotNull(message = "completed flag is required")
        Boolean completed
) {
}
