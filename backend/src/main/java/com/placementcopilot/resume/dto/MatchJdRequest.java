package com.placementcopilot.resume.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record MatchJdRequest(
        @Size(max = 150, message = "targetRole must not exceed 150 characters")
        String targetRole,
        @Size(max = 150, message = "companyName must not exceed 150 characters")
        String companyName,
        @NotBlank(message = "jobDescriptionText is required")
        @Size(min = 50, max = 15000, message = "jobDescriptionText must be between 50 and 15000 characters")
        String jobDescriptionText
) {
}
