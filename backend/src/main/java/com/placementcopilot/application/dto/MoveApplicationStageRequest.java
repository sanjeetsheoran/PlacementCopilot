package com.placementcopilot.application.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record MoveApplicationStageRequest(
        @NotBlank(message = "stage is required")
        @Pattern(
                regexp = "WISHLIST|APPLIED|ONLINE_ASSESSMENT|INTERVIEW|OFFER|REJECTED",
                message = "Invalid application stage"
        )
        String stage,
        Integer displayOrder,
        @Size(max = 1000, message = "note must not exceed 1000 characters")
        String note
) {
}
