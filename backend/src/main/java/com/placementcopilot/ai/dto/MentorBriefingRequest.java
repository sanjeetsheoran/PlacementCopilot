package com.placementcopilot.ai.dto;

import jakarta.validation.constraints.Size;

public record MentorBriefingRequest(
        @Size(max = 300, message = "focusArea must not exceed 300 characters")
        String focusArea
) {
}
