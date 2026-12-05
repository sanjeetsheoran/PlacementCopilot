package com.placementcopilot.ai.dto;

import jakarta.validation.constraints.Size;

public record UpdateTopicBlueprintNotesRequest(
        @Size(max = 10000, message = "notes must not exceed 10000 characters")
        String notes
) {
}
